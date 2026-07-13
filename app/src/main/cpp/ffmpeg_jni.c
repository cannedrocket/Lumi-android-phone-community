
#include <jni.h>
#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#include <time.h>

#include <libavformat/avformat.h>
#include <libavcodec/avcodec.h>
#include <libavutil/avutil.h>
#include <libavutil/imgutils.h>
#include <libavutil/opt.h>
#include <libavutil/time.h>
#include <libavutil/channel_layout.h>
#include <libavutil/samplefmt.h>
#include <libavutil/pixdesc.h>
#include <libswresample/swresample.h>
#include <libswscale/swscale.h>
#include <libavfilter/avfilter.h>
#include <libavfilter/buffersink.h>
#include <libavfilter/buffersrc.h>

#define LOG_TAG "FFmpegJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)

// =============================================================================
// =============================================================================

typedef struct {
    AVFormatContext *fmt_ctx;
    int video_stream_idx;
    int audio_stream_idx;

    AVCodecContext *video_codec_ctx;
    AVRational video_time_base;

    AVCodecContext *audio_codec_ctx;
    AVRational audio_time_base;

    SwrContext *swr_ctx;
    int out_sample_rate;
    int out_channels;

    struct SwsContext *sws_ctx;
    int sws_dst_width;
    int sws_dst_height;

    ANativeWindow *native_window;
    pthread_mutex_t window_mutex;

    volatile double audio_pts_sec;
    volatile int64_t audio_clock_ns;

    volatile int64_t rendered_frames;
    volatile int64_t dropped_frames;

    AVFilterGraph *filter_graph;
    AVFilterContext *buffersrc_ctx;
    AVFilterContext *buffersink_ctx;
    int deinterlace_enabled;

    volatile int should_stop;
    int is_ts_stream;
    pthread_mutex_t mutex;

    int subtitle_stream_idx;
    AVCodecContext *subtitle_codec_ctx;
    AVRational subtitle_time_base;
    int sub_width;
    int sub_height;

    volatile int pending_audio_stream_idx;
    volatile int pending_subtitle_stream_idx;

    int pkt_count;
    int video_pkt_count;
    int audio_pkt_count;
    int video_frame_count;
    int audio_frame_count;
} PlayerContext;

// =============================================================================
// =============================================================================

#define SYNC_THRESHOLD_SEC   0.04
#define DROP_THRESHOLD_SEC  -0.20
#define MAX_WAIT_MS          200
#define DISCONTINUITY_SEC    5.0

static int64_t get_nanotime(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (int64_t)ts.tv_sec * 1000000000LL + ts.tv_nsec;
}

static int sync_video_frame(PlayerContext *ctx, double pts_sec) {
    int64_t ref_ns = ctx->audio_clock_ns;
    if (ref_ns == 0) return 1;

    double audio_pos = ctx->audio_pts_sec + (get_nanotime() - ref_ns) / 1e9;
    double diff = pts_sec - audio_pos;

    if (diff > DISCONTINUITY_SEC || diff < -DISCONTINUITY_SEC) return 1;

    if (diff > SYNC_THRESHOLD_SEC) {
        long wait_ms = (long)(diff * 1000);
        if (wait_ms > MAX_WAIT_MS) wait_ms = MAX_WAIT_MS;
        struct timespec req = { .tv_sec = 0, .tv_nsec = wait_ms * 1000000L };
        nanosleep(&req, NULL);
        return 1;
    }

    if (diff < DROP_THRESHOLD_SEC) {
        return 0;
    }

    return 1;
}

static void render_to_window(PlayerContext *ctx, uint8_t *rgba_data, int width, int height) {
    pthread_mutex_lock(&ctx->window_mutex);
    ANativeWindow *window = ctx->native_window;
    if (!window) {
        pthread_mutex_unlock(&ctx->window_mutex);
        return;
    }

    ANativeWindow_setBuffersGeometry(window, width, height, WINDOW_FORMAT_RGBA_8888);

    ANativeWindow_Buffer buf;
    if (ANativeWindow_lock(window, &buf, NULL) == 0) {
        uint8_t *dst = (uint8_t *)buf.bits;
        int dst_stride = buf.stride * 4;   // RGBA = 4 bytes per pixel
        int src_stride = width * 4;
        int copy_stride = src_stride < dst_stride ? src_stride : dst_stride;

        for (int y = 0; y < height; y++) {
            memcpy(dst + y * dst_stride, rgba_data + y * src_stride, copy_stride);
        }
        ANativeWindow_unlockAndPost(window);
    }
    pthread_mutex_unlock(&ctx->window_mutex);
}

// =============================================================================
// =============================================================================

static const char *ff_err2str(int errnum) {
    static __thread char buf[AV_ERROR_MAX_STRING_SIZE];
    av_strerror(errnum, buf, sizeof(buf));
    return buf;
}

static int interrupt_callback(void *opaque) {
    PlayerContext *ctx = (PlayerContext *)opaque;
    return (ctx && ctx->should_stop) ? 1 : 0;
}

static int init_deinterlace_filter(PlayerContext *ctx) {
    if (!ctx->video_codec_ctx) return -1;

    const AVFilter *buffersrc  = avfilter_get_by_name("buffer");
    const AVFilter *buffersink = avfilter_get_by_name("buffersink");
    if (!buffersrc || !buffersink) {
        LOGW("yadif filter is unavailable");
        return -1;
    }

    ctx->filter_graph = avfilter_graph_alloc();
    if (!ctx->filter_graph) return -1;

    AVCodecContext *dec = ctx->video_codec_ctx;
    char args[512];
    snprintf(args, sizeof(args),
        "video_size=%dx%d:pix_fmt=%d:time_base=%d/%d:pixel_aspect=%d/%d",
        dec->width, dec->height, dec->pix_fmt,
        ctx->video_time_base.num, ctx->video_time_base.den,
        dec->sample_aspect_ratio.num ? dec->sample_aspect_ratio.num : 1,
        dec->sample_aspect_ratio.den ? dec->sample_aspect_ratio.den : 1);

    int ret = avfilter_graph_create_filter(&ctx->buffersrc_ctx, buffersrc, "in",
                                           args, NULL, ctx->filter_graph);
    if (ret < 0) {
        LOGE("Failed to create buffer source: %s", ff_err2str(ret));
        goto fail;
    }

    ret = avfilter_graph_create_filter(&ctx->buffersink_ctx, buffersink, "out",
                                       NULL, NULL, ctx->filter_graph);
    if (ret < 0) {
        LOGE("Failed to create buffer sink: %s", ff_err2str(ret));
        goto fail;
    }

    const AVFilter *yadif = avfilter_get_by_name("yadif");
    if (!yadif) {
        LOGW("yadif filter was not found");
        goto fail;
    }

    AVFilterContext *yadif_ctx;
    ret = avfilter_graph_create_filter(&yadif_ctx, yadif, "yadif",
                                       "mode=0:parity=-1:deint=0",
                                       NULL, ctx->filter_graph);
    if (ret < 0) {
        LOGE("Failed to create yadif filter: %s", ff_err2str(ret));
        goto fail;
    }

    ret = avfilter_link(ctx->buffersrc_ctx, 0, yadif_ctx, 0);
    if (ret < 0) goto fail;
    ret = avfilter_link(yadif_ctx, 0, ctx->buffersink_ctx, 0);
    if (ret < 0) goto fail;

    ret = avfilter_graph_config(ctx->filter_graph, NULL);
    if (ret < 0) {
        LOGE("Failed to configure filter graph: %s", ff_err2str(ret));
        goto fail;
    }

    ctx->deinterlace_enabled = 1;
    LOGI("yadif deinterlace filter enabled (%dx%d)", dec->width, dec->height);
    return 0;

fail:
    if (ctx->filter_graph) {
        avfilter_graph_free(&ctx->filter_graph);
        ctx->filter_graph = NULL;
    }
    ctx->buffersrc_ctx = NULL;
    ctx->buffersink_ctx = NULL;
    ctx->deinterlace_enabled = 0;
    return -1;
}

static int init_audio_resampler(PlayerContext *ctx) {
    if (!ctx->audio_codec_ctx) return -1;

    AVCodecContext *dec = ctx->audio_codec_ctx;

    AVChannelLayout out_ch_layout = AV_CHANNEL_LAYOUT_STEREO;
    int out_sample_rate = 48000;

    int ret = swr_alloc_set_opts2(&ctx->swr_ctx,
        &out_ch_layout, AV_SAMPLE_FMT_FLT, out_sample_rate,
        &dec->ch_layout, dec->sample_fmt, dec->sample_rate,
        0, NULL);
    if (ret < 0) {
        LOGE("swr_alloc_set_opts2 failed: %s", ff_err2str(ret));
        return ret;
    }

    ret = swr_init(ctx->swr_ctx);
    if (ret < 0) {
        LOGE("swr_init failed: %s", ff_err2str(ret));
        swr_free(&ctx->swr_ctx);
        return ret;
    }

    ctx->out_sample_rate = out_sample_rate;
    ctx->out_channels = 2;

    LOGI("Audio resample: %dHz ch=%d fmt=%s → %dHz stereo float32",
         dec->sample_rate, dec->ch_layout.nb_channels,
         av_get_sample_fmt_name(dec->sample_fmt),
         out_sample_rate);

    return 0;
}

// =============================================================================
// =============================================================================

static int open_subtitle_decoder(PlayerContext *ctx, int stream_idx) {
    if (ctx->subtitle_codec_ctx) {
        avcodec_free_context(&ctx->subtitle_codec_ctx);
    }
    ctx->subtitle_stream_idx = -1;
    if (stream_idx < 0 || !ctx->fmt_ctx || stream_idx >= (int)ctx->fmt_ctx->nb_streams) return 0;
    AVStream *st = ctx->fmt_ctx->streams[stream_idx];
    if (st->codecpar->codec_type != AVMEDIA_TYPE_SUBTITLE) return -1;
    const AVCodec *codec = avcodec_find_decoder(st->codecpar->codec_id);
    if (!codec) {
        LOGW("Subtitle decoder not found: %s", avcodec_get_name(st->codecpar->codec_id));
        return -1;
    }
    AVCodecContext *cctx = avcodec_alloc_context3(codec);
    if (!cctx) return -1;
    avcodec_parameters_to_context(cctx, st->codecpar);
    if (avcodec_open2(cctx, codec, NULL) < 0) {
        avcodec_free_context(&cctx);
        return -1;
    }
    ctx->subtitle_codec_ctx = cctx;
    ctx->subtitle_stream_idx = stream_idx;
    ctx->subtitle_time_base = st->time_base;
    ctx->sub_width = cctx->width > 0 ? cctx->width : 720;
    ctx->sub_height = cctx->height > 0 ? cctx->height : 576;
    LOGI("Subtitle decoder opened: %s stream=%d src=%dx%d", codec->name, stream_idx, ctx->sub_width, ctx->sub_height);
    return 0;
}

static int reopen_audio_decoder(PlayerContext *ctx, int stream_idx) {
    if (ctx->audio_codec_ctx) avcodec_free_context(&ctx->audio_codec_ctx);
    if (ctx->swr_ctx) swr_free(&ctx->swr_ctx);
    ctx->audio_stream_idx = -1;
    if (stream_idx < 0 || !ctx->fmt_ctx || stream_idx >= (int)ctx->fmt_ctx->nb_streams) return -1;
    AVStream *st = ctx->fmt_ctx->streams[stream_idx];
    if (st->codecpar->codec_type != AVMEDIA_TYPE_AUDIO) return -1;
    const AVCodec *codec = avcodec_find_decoder(st->codecpar->codec_id);
    if (!codec) return -1;
    AVCodecContext *cctx = avcodec_alloc_context3(codec);
    if (!cctx) return -1;
    avcodec_parameters_to_context(cctx, st->codecpar);
    cctx->thread_count = 2;
    if (avcodec_open2(cctx, codec, NULL) < 0) {
        avcodec_free_context(&cctx);
        return -1;
    }
    ctx->audio_codec_ctx = cctx;
    ctx->audio_stream_idx = stream_idx;
    ctx->audio_time_base = st->time_base;
    init_audio_resampler(ctx);
    LOGI("Audio decoder switched to stream %d (%s)", stream_idx, codec->name);
    return 0;
}

static uint8_t *subtitle_rect_to_rgba(const AVSubtitleRect *rect, int *out_w, int *out_h) {
    if (!rect || rect->w <= 0 || rect->h <= 0) return NULL;
    int w = rect->w;
    int h = rect->h;
    int stride = rect->linesize[0];
    if (stride < w) return NULL;
    uint8_t *indexed = rect->data[0];
    uint8_t *palette = rect->data[1];
    if (!indexed || !palette) return NULL;
    uint8_t *rgba = (uint8_t *)av_malloc(w * h * 4);
    if (!rgba) return NULL;
    for (int y = 0; y < h; y++) {
        for (int x = 0; x < w; x++) {
            int idx = indexed[y * stride + x];
            int p = idx * 4;
            uint8_t b = palette[p + 0];
            uint8_t g = palette[p + 1];
            uint8_t r = palette[p + 2];
            uint8_t a = palette[p + 3];
            int o = (y * w + x) * 4;
            rgba[o + 0] = r;
            rgba[o + 1] = g;
            rgba[o + 2] = b;
            rgba[o + 3] = a;
        }
    }
    *out_w = w;
    *out_h = h;
    return rgba;
}

static char *strip_ass_dialog(const char *raw) {
    if (!raw) return NULL;
    int commas = 0;
    const char *p = raw;
    while (*p && commas < 9) {
        if (*p == ',') commas++;
        p++;
    }
    if (!*p) p = raw;
    size_t len = strlen(p);
    char *buf = (char *)malloc(len + 1);
    if (!buf) return NULL;
    size_t o = 0;
    int in_brace = 0;
    for (size_t i = 0; i < len; i++) {
        char c = p[i];
        if (c == '{') { in_brace = 1; continue; }
        if (c == '}') { in_brace = 0; continue; }
        if (in_brace) continue;
        if (c == '\\' && i + 1 < len && (p[i+1] == 'N' || p[i+1] == 'n')) {
            buf[o++] = '\n';
            i++;
            continue;
        }
        buf[o++] = c;
    }
    while (o > 0 && (buf[o-1] == '\n' || buf[o-1] == ' ' || buf[o-1] == '\r' || buf[o-1] == '\t')) o--;
    buf[o] = '\0';
    return buf;
}

// =============================================================================
// =============================================================================


JNIEXPORT jlong JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeCreate(JNIEnv *env, jobject thiz) {
    PlayerContext *ctx = calloc(1, sizeof(PlayerContext));
    if (!ctx) return 0;

    ctx->video_stream_idx = -1;
    ctx->audio_stream_idx = -1;
    ctx->subtitle_stream_idx = -1;
    ctx->pending_audio_stream_idx = -1;
    ctx->pending_subtitle_stream_idx = -2;
    pthread_mutex_init(&ctx->mutex, NULL);
    pthread_mutex_init(&ctx->window_mutex, NULL);

    avformat_network_init();

    LOGI("PlayerContext created");
    return (jlong)(intptr_t)ctx;
}

JNIEXPORT jint JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeOpen(
    JNIEnv *env, jobject thiz, jlong handle,
    jstring url, jboolean isTsStream, jstring headers
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx) return -1;

    const char *url_str = (*env)->GetStringUTFChars(env, url, NULL);
    if (!url_str) return -1;

    LOGI("Opening stream: %s (TS=%d)", url_str, isTsStream);

    ctx->is_ts_stream = isTsStream;
    ctx->should_stop = 0;

    ctx->fmt_ctx = avformat_alloc_context();
    if (!ctx->fmt_ctx) {
        (*env)->ReleaseStringUTFChars(env, url, url_str);
        return -1;
    }

    ctx->fmt_ctx->interrupt_callback.callback = interrupt_callback;
    ctx->fmt_ctx->interrupt_callback.opaque = ctx;

    if (isTsStream) {
        ctx->fmt_ctx->max_analyze_duration = 500000;   // 500ms
        ctx->fmt_ctx->probesize = 512 * 1024;          // 512KB
    }

    AVDictionary *opts = NULL;
    if (headers) {
        const char *headers_str = (*env)->GetStringUTFChars(env, headers, NULL);
        if (headers_str && strlen(headers_str) > 0) {
            av_dict_set(&opts, "headers", headers_str, 0);
        }
        if (headers_str) (*env)->ReleaseStringUTFChars(env, headers, headers_str);
    }

    if (isTsStream) {
        av_dict_set(&opts, "fflags", "nobuffer+fastseek+genpts+discardcorrupt", 0);
        av_dict_set(&opts, "analyzeduration", "500000", 0);
        av_dict_set(&opts, "probesize", "524288", 0);
        av_dict_set(&opts, "scan_all_pmts", "1", 0);
        av_dict_set(&opts, "max_delay", "0", 0);
        av_dict_set(&opts, "reconnect", "1", 0);
        av_dict_set(&opts, "reconnect_streamed", "1", 0);
        av_dict_set(&opts, "reconnect_delay_max", "5", 0);
    }
    av_dict_set(&opts, "timeout", "10000000", 0);  // 10s

    int ret = avformat_open_input(&ctx->fmt_ctx, url_str, NULL, &opts);
    av_dict_free(&opts);
    (*env)->ReleaseStringUTFChars(env, url, url_str);

    if (ret < 0) {
        LOGE("avformat_open_input failed: %s", ff_err2str(ret));
        return ret;
    }

    if (ctx->should_stop) {
        LOGI("nativeOpen: interrupt callback fired; aborting open");
        return AVERROR_EXIT;
    }

    ret = avformat_find_stream_info(ctx->fmt_ctx, NULL);
    if (ret < 0) {
        LOGW("avformat_find_stream_info failed (this can be normal for live TS): %s", ff_err2str(ret));
    }

    if (ctx->should_stop) {
        LOGI("nativeOpen: interrupted after stream probing; aborting open");
        return AVERROR_EXIT;
    }

    ctx->video_stream_idx = av_find_best_stream(ctx->fmt_ctx, AVMEDIA_TYPE_VIDEO, -1, -1, NULL, 0);
    ctx->audio_stream_idx = av_find_best_stream(ctx->fmt_ctx, AVMEDIA_TYPE_AUDIO, -1, -1, NULL, 0);

    LOGI("Stream detection: video=%d audio=%d (%d streams total)",
         ctx->video_stream_idx, ctx->audio_stream_idx, ctx->fmt_ctx->nb_streams);

    if (ctx->video_stream_idx >= 0) {
        AVStream *vstream = ctx->fmt_ctx->streams[ctx->video_stream_idx];
        ctx->video_time_base = vstream->time_base;

        const AVCodec *vcodec = avcodec_find_decoder(vstream->codecpar->codec_id);
        if (!vcodec) {
            LOGE("Video decoder not found: %s", avcodec_get_name(vstream->codecpar->codec_id));
        } else {
            ctx->video_codec_ctx = avcodec_alloc_context3(vcodec);
            avcodec_parameters_to_context(ctx->video_codec_ctx, vstream->codecpar);

            ctx->video_codec_ctx->flags |= AV_CODEC_FLAG_LOW_DELAY;
            ctx->video_codec_ctx->flags2 |= AV_CODEC_FLAG2_FAST;

            ctx->video_codec_ctx->thread_count = 4;
            ctx->video_codec_ctx->thread_type = FF_THREAD_FRAME | FF_THREAD_SLICE;

            ret = avcodec_open2(ctx->video_codec_ctx, vcodec, NULL);
            if (ret < 0) {
                LOGE("Failed to open video decoder: %s", ff_err2str(ret));
                avcodec_free_context(&ctx->video_codec_ctx);
            } else {
                LOGI("Video decoder: %s %dx%d", vcodec->name,
                     ctx->video_codec_ctx->width, ctx->video_codec_ctx->height);

                if (ctx->video_codec_ctx->field_order != AV_FIELD_PROGRESSIVE &&
                    ctx->video_codec_ctx->field_order != AV_FIELD_UNKNOWN) {
                    LOGI("Interlaced scan detected (field_order=%d); enabling yadif deinterlace",
                         ctx->video_codec_ctx->field_order);
                    init_deinterlace_filter(ctx);
                } else if (isTsStream && ctx->video_codec_ctx->height == 1080) {
                    LOGI("TS source is 1080 high; enabling yadif defensively");
                    init_deinterlace_filter(ctx);
                }
            }
        }
    }

    if (ctx->audio_stream_idx >= 0) {
        AVStream *astream = ctx->fmt_ctx->streams[ctx->audio_stream_idx];
        ctx->audio_time_base = astream->time_base;

        const AVCodec *acodec = avcodec_find_decoder(astream->codecpar->codec_id);
        if (!acodec) {
            LOGE("Audio decoder not found: %s", avcodec_get_name(astream->codecpar->codec_id));
        } else {
            ctx->audio_codec_ctx = avcodec_alloc_context3(acodec);
            avcodec_parameters_to_context(ctx->audio_codec_ctx, astream->codecpar);

            ctx->audio_codec_ctx->thread_count = 2;

            ret = avcodec_open2(ctx->audio_codec_ctx, acodec, NULL);
            if (ret < 0) {
                LOGE("Failed to open audio decoder: %s", ff_err2str(ret));
                avcodec_free_context(&ctx->audio_codec_ctx);
            } else {
                LOGI("Audio decoder: %s %dHz %dch",
                     acodec->name,
                     ctx->audio_codec_ctx->sample_rate,
                     ctx->audio_codec_ctx->ch_layout.nb_channels);

                init_audio_resampler(ctx);
            }
        }
    }

    return 0;
}

JNIEXPORT jint JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeReadFrame(
    JNIEnv *env, jobject thiz, jlong handle,
    jobject videoCallback, jobject audioCallback,
    jobject subtitleCallback
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx || !ctx->fmt_ctx) return -1;

    int pa = ctx->pending_audio_stream_idx;
    if (pa >= 0) {
        ctx->pending_audio_stream_idx = -1;
        pthread_mutex_lock(&ctx->mutex);
        reopen_audio_decoder(ctx, pa);
        pthread_mutex_unlock(&ctx->mutex);
    }
    int ps = ctx->pending_subtitle_stream_idx;
    if (ps != -2) {
        ctx->pending_subtitle_stream_idx = -2;
        pthread_mutex_lock(&ctx->mutex);
        open_subtitle_decoder(ctx, ps);
        pthread_mutex_unlock(&ctx->mutex);
    }

    while (!ctx->should_stop) {
        AVPacket *pkt = av_packet_alloc();
        if (!pkt) return -1;

        int ret = av_read_frame(ctx->fmt_ctx, pkt);
        if (ret < 0) {
            av_packet_free(&pkt);
            if (ret == AVERROR_EOF) return 0;
            LOGE("av_read_frame error: %s", ff_err2str(ret));
            return ret;
        }

        ctx->pkt_count++;
        int frame_type = 0;

    if (pkt->stream_index == ctx->video_stream_idx && ctx->video_codec_ctx) {
        ctx->video_pkt_count++;
        ret = avcodec_send_packet(ctx->video_codec_ctx, pkt);
        if (ret < 0 && ret != AVERROR(EAGAIN)) {
            LOGW("avcodec_send_packet(video) failed: %s (pkt#%d)", ff_err2str(ret), ctx->video_pkt_count);
        }
        if (ret >= 0 || ret == AVERROR(EAGAIN)) {
            AVFrame *frame = av_frame_alloc();
            ret = avcodec_receive_frame(ctx->video_codec_ctx, frame);
            if (ret == AVERROR(EAGAIN)) {
                if (ctx->video_pkt_count <= 5) {
                    LOGD("Video decoder EAGAIN (pkt#%d, needs more data)", ctx->video_pkt_count);
                }
            } else if (ret < 0) {
                LOGW("avcodec_receive_frame(video) failed: %s (pkt#%d)", ff_err2str(ret), ctx->video_pkt_count);
            }
            while (ret >= 0) {
                ctx->video_frame_count++;
                if (ctx->video_frame_count <= 3) {
                    LOGI("Video frame #%d: %dx%d fmt=%s pts=%lld",
                         ctx->video_frame_count, frame->width, frame->height,
                         av_get_pix_fmt_name(frame->format),
                         (long long)frame->best_effort_timestamp);
                }
                AVFrame *output_frame = frame;
                AVFrame *filt_frame = NULL;

                if (ctx->deinterlace_enabled && ctx->buffersrc_ctx && ctx->buffersink_ctx) {
                    ret = av_buffersrc_add_frame(ctx->buffersrc_ctx, frame);
                    if (ret >= 0) {
                        filt_frame = av_frame_alloc();
                        ret = av_buffersink_get_frame(ctx->buffersink_ctx, filt_frame);
                        if (ret >= 0) {
                            output_frame = filt_frame;
                        } else {
                            av_frame_free(&filt_frame);
                            filt_frame = NULL;
                            ret = avcodec_receive_frame(ctx->video_codec_ctx, frame);
                            continue;
                        }
                    }
                }

                {
                    int64_t pts = output_frame->best_effort_timestamp;
                    double pts_sec = av_q2d(ctx->video_time_base) * (double)pts;

                    int w = output_frame->width;
                    int h = output_frame->height;

                    if (ctx->video_frame_count <= 3) {
                        LOGI("Video frame SWS: %dx%d fmt=%d → RGBA",
                             w, h, output_frame->format);
                    }

                    if (w <= 0 || h <= 0) {
                        LOGW("Invalid video frame size: %dx%d, skipping", w, h);
                        if (filt_frame) av_frame_free(&filt_frame);
                        ret = avcodec_receive_frame(ctx->video_codec_ctx, frame);
                        continue;
                    }

                    if (!sync_video_frame(ctx, pts_sec)) {
                        ctx->dropped_frames++;
                        if (filt_frame) av_frame_free(&filt_frame);
                        ret = avcodec_receive_frame(ctx->video_codec_ctx, frame);
                        continue;
                    }

                    if (!ctx->sws_ctx || ctx->sws_dst_width != w || ctx->sws_dst_height != h) {
                        if (ctx->sws_ctx) sws_freeContext(ctx->sws_ctx);
                        LOGI("Creating SwsContext: %dx%d fmt=%d → RGBA", w, h, output_frame->format);
                        ctx->sws_ctx = sws_getContext(
                            w, h, output_frame->format,
                            w, h, AV_PIX_FMT_RGBA,
                            SWS_BILINEAR, NULL, NULL, NULL);
                        ctx->sws_dst_width = w;
                        ctx->sws_dst_height = h;
                        if (!ctx->sws_ctx) {
                            LOGE("sws_getContext failed: %dx%d fmt=%d", w, h, output_frame->format);
                        }
                    }

                    if (ctx->sws_ctx) {
                        // RGBA: 4 bytes per pixel
                        int total = w * h * 4;
                        uint8_t *dst_data[1] = {NULL};
                        int dst_linesize[1] = { w * 4 };
                        dst_data[0] = av_malloc(total);

                        sws_scale(ctx->sws_ctx,
                            (const uint8_t *const *)output_frame->data,
                            output_frame->linesize,
                            0, h,
                            dst_data, dst_linesize);

                        render_to_window(ctx, dst_data[0], w, h);

                        av_free(dst_data[0]);
                        ctx->rendered_frames++;
                        frame_type = 1;
                    } else if (ctx->video_frame_count <= 3) {
                        LOGW("sws_ctx is NULL; cannot convert video frame #%d", ctx->video_frame_count);
                    }
                }

                if (filt_frame) av_frame_free(&filt_frame);

                ret = avcodec_receive_frame(ctx->video_codec_ctx, frame);
            }
            av_frame_free(&frame);
        }
    }
    else if (pkt->stream_index == ctx->audio_stream_idx && ctx->audio_codec_ctx) {
        ret = avcodec_send_packet(ctx->audio_codec_ctx, pkt);
        if (ret >= 0 || ret == AVERROR(EAGAIN)) {
            AVFrame *frame = av_frame_alloc();
            while (avcodec_receive_frame(ctx->audio_codec_ctx, frame) >= 0) {
                int64_t pts = frame->best_effort_timestamp;
                double pts_sec = av_q2d(ctx->audio_time_base) * (double)pts;

                if (ctx->swr_ctx) {
                    int out_samples = swr_get_out_samples(ctx->swr_ctx, frame->nb_samples);
                    if (out_samples <= 0) out_samples = frame->nb_samples * 2;

                    int buf_size = out_samples * ctx->out_channels * sizeof(float);
                    uint8_t *out_buf = av_malloc(buf_size);
                    uint8_t *out_ptr[1] = { out_buf };

                    int converted = swr_convert(ctx->swr_ctx,
                        out_ptr, out_samples,
                        (const uint8_t **)frame->extended_data, frame->nb_samples);

                    if (converted > 0 && audioCallback) {
                        int float_count = converted * ctx->out_channels;
                        jclass cls = (*env)->GetObjectClass(env, audioCallback);
                        jmethodID mid = (*env)->GetMethodID(env, cls, "onAudioFrame", "([FIDJ)V");
                        if (mid) {
                            jfloatArray arr = (*env)->NewFloatArray(env, float_count);
                            (*env)->SetFloatArrayRegion(env, arr, 0, float_count, (jfloat *)out_buf);
                            (*env)->CallVoidMethod(env, audioCallback, mid,
                                arr, converted, pts_sec, (jlong)(pts));
                            (*env)->DeleteLocalRef(env, arr);
                        }
                        (*env)->DeleteLocalRef(env, cls);

                        ctx->audio_pts_sec = pts_sec;
                        ctx->audio_clock_ns = get_nanotime();
                    }

                    av_free(out_buf);
                    frame_type = 2;
                }
            }
            av_frame_free(&frame);
        }
    }
    else if (subtitleCallback && ctx->subtitle_codec_ctx && pkt->stream_index == ctx->subtitle_stream_idx) {
        AVSubtitle sub;
        memset(&sub, 0, sizeof(sub));
        int got_sub = 0;
        int sret = avcodec_decode_subtitle2(ctx->subtitle_codec_ctx, &sub, &got_sub, pkt);
        if (sret >= 0 && got_sub) {
            int64_t pts_raw = (pkt->pts != AV_NOPTS_VALUE) ? pkt->pts : 0;
            double start_sec = av_q2d(ctx->subtitle_time_base) * (double)pts_raw
                + (double)sub.start_display_time / 1000.0;
            double dur = (sub.end_display_time > sub.start_display_time)
                ? (double)(sub.end_display_time - sub.start_display_time) / 1000.0
                : 5.0;
            double end_sec = start_sec + dur;

            jclass cls = (*env)->GetObjectClass(env, subtitleCallback);
            jmethodID midText = (*env)->GetMethodID(env, cls, "onSubtitleText", "(Ljava/lang/String;DD)V");
            jmethodID midBitmap = (*env)->GetMethodID(env, cls, "onSubtitleBitmap", "([BIIFFFFDD)V");

            for (unsigned int i = 0; i < sub.num_rects; i++) {
                AVSubtitleRect *rect = sub.rects[i];
                if (!rect) continue;
                if (rect->type == SUBTITLE_BITMAP && midBitmap) {
                    int rw = 0, rh = 0;
                    uint8_t *rgba = subtitle_rect_to_rgba(rect, &rw, &rh);
                    if (rgba) {
                        float nx = ctx->sub_width > 0 ? (float)rect->x / (float)ctx->sub_width : 0.0f;
                        float ny = ctx->sub_height > 0 ? (float)rect->y / (float)ctx->sub_height : 0.0f;
                        float nw = ctx->sub_width > 0 ? (float)rect->w / (float)ctx->sub_width : 0.0f;
                        float nh = ctx->sub_height > 0 ? (float)rect->h / (float)ctx->sub_height : 0.0f;
                        jbyteArray arr = (*env)->NewByteArray(env, rw * rh * 4);
                        (*env)->SetByteArrayRegion(env, arr, 0, rw * rh * 4, (jbyte *)rgba);
                        (*env)->CallVoidMethod(env, subtitleCallback, midBitmap,
                            arr, rw, rh, nx, ny, nw, nh, start_sec, end_sec);
                        (*env)->DeleteLocalRef(env, arr);
                        av_free(rgba);
                    }
                } else if (rect->type == SUBTITLE_TEXT && midText && rect->text) {
                    jstring js = (*env)->NewStringUTF(env, rect->text);
                    (*env)->CallVoidMethod(env, subtitleCallback, midText, js, start_sec, end_sec);
                    (*env)->DeleteLocalRef(env, js);
                } else if (rect->type == SUBTITLE_ASS && midText && rect->ass) {
                    char *clean = strip_ass_dialog(rect->ass);
                    if (clean && clean[0]) {
                        jstring js = (*env)->NewStringUTF(env, clean);
                        (*env)->CallVoidMethod(env, subtitleCallback, midText, js, start_sec, end_sec);
                        (*env)->DeleteLocalRef(env, js);
                    }
                    if (clean) free(clean);
                }
            }
            (*env)->DeleteLocalRef(env, cls);
            avsubtitle_free(&sub);
        }
    }

        av_packet_free(&pkt);

        if (frame_type > 0) return frame_type;
    }

    return -1;
}

JNIEXPORT jint JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetVideoWidth(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx || !ctx->video_codec_ctx) return 0;
    return ctx->video_codec_ctx->width;
}

JNIEXPORT jint JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetVideoHeight(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx || !ctx->video_codec_ctx) return 0;
    return ctx->video_codec_ctx->height;
}

JNIEXPORT jfloat JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetVideoDisplayAspectRatio(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx || !ctx->video_codec_ctx) return 0.0f;

    const int width = ctx->video_codec_ctx->width;
    const int height = ctx->video_codec_ctx->height;
    if (width <= 0 || height <= 0) return 0.0f;

    AVRational sar = ctx->video_codec_ctx->sample_aspect_ratio;
    if (ctx->fmt_ctx && ctx->video_stream_idx >= 0 &&
        ctx->video_stream_idx < (int)ctx->fmt_ctx->nb_streams) {
        sar = av_guess_sample_aspect_ratio(
            ctx->fmt_ctx,
            ctx->fmt_ctx->streams[ctx->video_stream_idx],
            NULL
        );
    }
    if (sar.num <= 0 || sar.den <= 0) {
        sar = (AVRational){1, 1};
    }

    double aspect = ((double)width / (double)height) * ((double)sar.num / (double)sar.den);
    if (aspect <= 0.2 || aspect >= 5.0) {
        aspect = (double)width / (double)height;
    }
    return (jfloat)aspect;
}

JNIEXPORT jint JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetSampleRate(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    return ctx ? ctx->out_sample_rate : 0;
}

JNIEXPORT jint JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetChannels(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    return ctx ? ctx->out_channels : 0;
}

JNIEXPORT jstring JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetVideoCodecName(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx || !ctx->video_codec_ctx || !ctx->video_codec_ctx->codec) {
        return (*env)->NewStringUTF(env, "none");
    }
    return (*env)->NewStringUTF(env, ctx->video_codec_ctx->codec->name);
}

JNIEXPORT jstring JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetAudioCodecName(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx || !ctx->audio_codec_ctx || !ctx->audio_codec_ctx->codec) {
        return (*env)->NewStringUTF(env, "none");
    }
    return (*env)->NewStringUTF(env, ctx->audio_codec_ctx->codec->name);
}

JNIEXPORT jboolean JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeIsDeinterlaceEnabled(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    return ctx ? ctx->deinterlace_enabled : 0;
}

JNIEXPORT void JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeFlush(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx) return;

    pthread_mutex_lock(&ctx->mutex);
    if (ctx->video_codec_ctx) avcodec_flush_buffers(ctx->video_codec_ctx);
    if (ctx->audio_codec_ctx) avcodec_flush_buffers(ctx->audio_codec_ctx);
    pthread_mutex_unlock(&ctx->mutex);

    LOGI("Decoder buffers flushed");
}

JNIEXPORT void JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeStop(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (ctx) ctx->should_stop = 1;
}

JNIEXPORT void JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeSetSurface(
    JNIEnv *env, jobject thiz, jlong handle, jobject surface
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx) return;

    pthread_mutex_lock(&ctx->window_mutex);

    if (ctx->native_window) {
        ANativeWindow_release(ctx->native_window);
        ctx->native_window = NULL;
    }

    if (surface) {
        ctx->native_window = ANativeWindow_fromSurface(env, surface);
        LOGI("ANativeWindow set: %p", ctx->native_window);
    } else {
        LOGI("ANativeWindow cleared");
    }

    pthread_mutex_unlock(&ctx->window_mutex);
}

JNIEXPORT jlong JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetRenderedFrames(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    return ctx ? (jlong)ctx->rendered_frames : 0;
}

JNIEXPORT jlong JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetDroppedFrames(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    return ctx ? (jlong)ctx->dropped_frames : 0;
}

// =============================================================================
// =============================================================================

JNIEXPORT jobjectArray JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeListAudioStreams(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    jclass strCls = (*env)->FindClass(env, "java/lang/String");
    if (!ctx || !ctx->fmt_ctx) return (*env)->NewObjectArray(env, 0, strCls, NULL);

    int n = 0;
    for (unsigned int i = 0; i < ctx->fmt_ctx->nb_streams; i++) {
        if (ctx->fmt_ctx->streams[i]->codecpar->codec_type == AVMEDIA_TYPE_AUDIO) n++;
    }
    jobjectArray arr = (*env)->NewObjectArray(env, n, strCls, NULL);
    int j = 0;
    char buf[256];
    for (unsigned int i = 0; i < ctx->fmt_ctx->nb_streams; i++) {
        AVStream *st = ctx->fmt_ctx->streams[i];
        if (st->codecpar->codec_type != AVMEDIA_TYPE_AUDIO) continue;
        AVDictionaryEntry *lang = av_dict_get(st->metadata, "language", NULL, 0);
        AVDictionaryEntry *title = av_dict_get(st->metadata, "title", NULL, 0);
        const char *cname = avcodec_get_name(st->codecpar->codec_id);
        snprintf(buf, sizeof(buf), "%d|%s|%s|%d|%s",
                 i,
                 lang ? lang->value : "",
                 cname ? cname : "",
                 st->codecpar->ch_layout.nb_channels,
                 title ? title->value : "");
        jstring js = (*env)->NewStringUTF(env, buf);
        (*env)->SetObjectArrayElement(env, arr, j++, js);
        (*env)->DeleteLocalRef(env, js);
    }
    return arr;
}

JNIEXPORT jobjectArray JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeListSubtitleStreams(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    jclass strCls = (*env)->FindClass(env, "java/lang/String");
    if (!ctx || !ctx->fmt_ctx) return (*env)->NewObjectArray(env, 0, strCls, NULL);

    int n = 0;
    for (unsigned int i = 0; i < ctx->fmt_ctx->nb_streams; i++) {
        if (ctx->fmt_ctx->streams[i]->codecpar->codec_type == AVMEDIA_TYPE_SUBTITLE) n++;
    }
    jobjectArray arr = (*env)->NewObjectArray(env, n, strCls, NULL);
    int j = 0;
    char buf[256];
    for (unsigned int i = 0; i < ctx->fmt_ctx->nb_streams; i++) {
        AVStream *st = ctx->fmt_ctx->streams[i];
        if (st->codecpar->codec_type != AVMEDIA_TYPE_SUBTITLE) continue;
        AVDictionaryEntry *lang = av_dict_get(st->metadata, "language", NULL, 0);
        AVDictionaryEntry *title = av_dict_get(st->metadata, "title", NULL, 0);
        const char *cname = avcodec_get_name(st->codecpar->codec_id);
        snprintf(buf, sizeof(buf), "%d|%s|%s|%s",
                 i,
                 lang ? lang->value : "",
                 cname ? cname : "",
                 title ? title->value : "");
        jstring js = (*env)->NewStringUTF(env, buf);
        (*env)->SetObjectArrayElement(env, arr, j++, js);
        (*env)->DeleteLocalRef(env, js);
    }
    return arr;
}

JNIEXPORT jint JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetCurrentAudioStreamIndex(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    return ctx ? ctx->audio_stream_idx : -1;
}

JNIEXPORT jint JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeGetCurrentSubtitleStreamIndex(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    return ctx ? ctx->subtitle_stream_idx : -1;
}

JNIEXPORT void JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeSelectAudioStream(
    JNIEnv *env, jobject thiz, jlong handle, jint streamIdx
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx) return;
    ctx->pending_audio_stream_idx = streamIdx;
}

JNIEXPORT void JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeSelectSubtitleStream(
    JNIEnv *env, jobject thiz, jlong handle, jint streamIdx
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx) return;
    ctx->pending_subtitle_stream_idx = streamIdx;
}

JNIEXPORT void JNICALL
Java_com_lumi_app_player_ffmpeg_FFmpegNative_nativeClose(
    JNIEnv *env, jobject thiz, jlong handle
) {
    PlayerContext *ctx = (PlayerContext *)(intptr_t)handle;
    if (!ctx) return;

    ctx->should_stop = 1;

    pthread_mutex_lock(&ctx->window_mutex);
    if (ctx->native_window) {
        ANativeWindow_release(ctx->native_window);
        ctx->native_window = NULL;
    }
    pthread_mutex_unlock(&ctx->window_mutex);

    pthread_mutex_lock(&ctx->mutex);

    if (ctx->filter_graph) {
        avfilter_graph_free(&ctx->filter_graph);
        ctx->filter_graph = NULL;
        ctx->buffersrc_ctx = NULL;
        ctx->buffersink_ctx = NULL;
    }

    if (ctx->swr_ctx) {
        swr_free(&ctx->swr_ctx);
    }

    if (ctx->sws_ctx) {
        sws_freeContext(ctx->sws_ctx);
        ctx->sws_ctx = NULL;
    }

    if (ctx->video_codec_ctx) {
        avcodec_free_context(&ctx->video_codec_ctx);
    }
    if (ctx->audio_codec_ctx) {
        avcodec_free_context(&ctx->audio_codec_ctx);
    }
    if (ctx->subtitle_codec_ctx) {
        avcodec_free_context(&ctx->subtitle_codec_ctx);
    }

    if (ctx->fmt_ctx) {
        avformat_close_input(&ctx->fmt_ctx);
    }

    pthread_mutex_unlock(&ctx->mutex);
    pthread_mutex_destroy(&ctx->mutex);
    pthread_mutex_destroy(&ctx->window_mutex);

    free(ctx);
    LOGI("PlayerContext released");
}
