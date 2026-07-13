package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HealthApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {

    suspend fun check(): Boolean = trpcClient.healthCheck()

    suspend fun ping(message: String = "hello"): String {
        val input = buildJsonObject {
            put("message", message)
        }
        val result = trpcClient.query("health.ping", input)
        return (result as? JsonObject)?.get("pong")?.jsonPrimitive?.content ?: ""
    }
}
