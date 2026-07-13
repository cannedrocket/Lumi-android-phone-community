package com.lumi.app.core.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrpcClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val apiConfig: ApiConfig,
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    suspend fun query(path: String, input: JsonElement? = null): JsonElement {
        return withContext(Dispatchers.IO) {
            val urlBuilder = StringBuilder("${apiConfig.trpcBaseUrl}/$path")

            if (input != null) {
                val encoded = SuperJsonConverter.encodeInputForQuery(input)
                val urlEncoded = URLEncoder.encode(encoded, "UTF-8")
                urlBuilder.append("?input=$urlEncoded")
            }

            val request = Request.Builder()
                .url(urlBuilder.toString())
                .get()
                .build()

            executeRequest(request, path)
        }
    }

    suspend fun mutate(path: String, input: JsonElement? = null): JsonElement {
        return withContext(Dispatchers.IO) {
            val url = "${apiConfig.trpcBaseUrl}/$path"

            val body = if (input != null) {
                SuperJsonConverter.encodeInput(input).toString()
                    .toRequestBody(jsonMediaType)
            } else {
                "{}".toRequestBody(jsonMediaType)
            }

            val request = Request.Builder()
                .url(url)
                .post(body)
                .build()

            executeRequest(request, path)
        }
    }

    private fun executeRequest(request: Request, path: String): JsonElement {
        val response = okHttpClient.newCall(request).execute()
        val responseBody = response.body?.string()
            ?: throw TrpcException(path, "INTERNAL_SERVER_ERROR", "Empty response body")

        if (!response.isSuccessful) {
            try {
                val errorJson = json.parseToJsonElement(responseBody)
                val error = extractTrpcError(errorJson)
                throw TrpcException(
                    path = path,
                    code = error.first,
                    message = error.second,
                    httpStatus = response.code
                )
            } catch (e: TrpcException) {
                throw e
            } catch (e: Exception) {
                throw TrpcException(
                    path = path,
                    code = "HTTP_${response.code}",
                    message = responseBody.take(500),
                    httpStatus = response.code
                )
            }
        }

        return try {
            SuperJsonConverter.parseTrpcResponse(responseBody)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse tRPC response for $path", e)
            throw TrpcException(path, "PARSE_ERROR", "Failed to parse response: ${e.message}")
        }
    }

    private fun extractTrpcError(errorJson: JsonElement): Pair<String, String> {
        // [{ "error": { "message": "...", "code": -32600, "data": { "code": "BAD_REQUEST", "httpStatus": 400, ... } } }]
        val errorObj = when (errorJson) {
            is JsonArray -> (errorJson.firstOrNull() as? JsonObject)?.get("error") as? JsonObject
            is JsonObject -> errorJson["error"] as? JsonObject
            else -> null
        }

        if (errorObj != null) {
            val message = (errorObj["message"] as? JsonPrimitive)?.content ?: "Unknown error"
            val data = errorObj["data"] as? JsonObject
            val code = (data?.get("code") as? JsonPrimitive)?.content ?: "INTERNAL_SERVER_ERROR"
            return code to message
        }

        return "UNKNOWN" to "Unknown tRPC error"
    }

    suspend fun healthCheck(): Boolean {
        return try {
            val result = query("health.check")
            val status = (result as? JsonObject)?.get("status")
            (status as? JsonPrimitive)?.content == "ok"
        } catch (e: Exception) {
            Log.e(TAG, "Health check failed", e)
            false
        }
    }

    companion object {
        private const val TAG = "TrpcClient"
    }
}

class TrpcException(
    val path: String,
    val code: String,
    override val message: String,
    val httpStatus: Int = 0,
) : Exception("tRPC error [$code] at $path: $message") {

    val isUnauthorized: Boolean
        get() = code == "UNAUTHORIZED" || httpStatus == 401

    val isNotFound: Boolean
        get() = code == "NOT_FOUND" || httpStatus == 404

    val isBadRequest: Boolean
        get() = code == "BAD_REQUEST" || httpStatus == 400

    val isForbidden: Boolean
        get() = code == "FORBIDDEN" || httpStatus == 403
}
