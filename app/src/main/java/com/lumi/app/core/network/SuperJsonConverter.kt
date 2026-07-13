package com.lumi.app.core.network

import android.util.Log
import kotlinx.serialization.json.*

object SuperJsonConverter {

    private const val TAG = "SuperJsonConverter"

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    fun parseTrpcResponse(responseBody: String): JsonElement {
        val json = lenientJson.parseToJsonElement(responseBody)

        return when (json) {
            is JsonArray -> {
                val first = json.firstOrNull() ?: return JsonNull
                extractData(first)
            }
            is JsonObject -> extractData(json)
            else -> json
        }
    }

    private fun extractData(element: JsonElement): JsonElement {
        val obj = element as? JsonObject ?: return element

        val result = obj["result"] as? JsonObject ?: return element
        val data = result["data"] as? JsonObject ?: return result["data"] ?: JsonNull

        val jsonData = data["json"] ?: return data
        val meta = data["meta"] as? JsonObject

        if (meta == null) return jsonData

        val values = meta["values"] as? JsonObject ?: return jsonData

        return transformWithMeta(jsonData, values)
    }

    private fun transformWithMeta(data: JsonElement, values: JsonObject): JsonElement {
        var result = data
        for ((path, typeArray) in values) {
            val types = typeArray as? JsonArray ?: continue
            val typeName = (types.firstOrNull() as? JsonPrimitive)?.content ?: continue

            when (typeName) {
                "undefined" -> {
                    result = setValueAtPath(result, path, JsonNull)
                }
                "Date", "BigInt", "Set", "Map" -> {
                }
                else -> {
                    Log.w(TAG, "Unknown superjson type: $typeName at path: $path")
                }
            }
        }
        return result
    }

    private fun setValueAtPath(root: JsonElement, path: String, value: JsonElement): JsonElement {
        val parts = path.split(".")
        if (parts.isEmpty()) return root

        return setValueRecursive(root, parts, 0, value)
    }

    private fun setValueRecursive(
        current: JsonElement,
        pathParts: List<String>,
        index: Int,
        value: JsonElement
    ): JsonElement {
        if (index >= pathParts.size) return value

        val key = pathParts[index]

        return when (current) {
            is JsonObject -> {
                if (index == pathParts.size - 1) {
                    JsonObject(current.toMutableMap().apply { put(key, value) })
                } else {
                    val child = current[key] ?: return current
                    val newChild = setValueRecursive(child, pathParts, index + 1, value)
                    JsonObject(current.toMutableMap().apply { put(key, newChild) })
                }
            }
            is JsonArray -> {
                val arrayIndex = key.toIntOrNull() ?: return current
                if (arrayIndex >= current.size) return current

                if (index == pathParts.size - 1) {
                    JsonArray(current.toMutableList().apply { set(arrayIndex, value) })
                } else {
                    val child = current[arrayIndex]
                    val newChild = setValueRecursive(child, pathParts, index + 1, value)
                    JsonArray(current.toMutableList().apply { set(arrayIndex, newChild) })
                }
            }
            else -> current
        }
    }

    fun encodeInput(input: JsonElement): JsonObject {
        return buildJsonObject {
            put("json", input)
        }
    }

    fun encodeInputForQuery(input: JsonElement?): String {
        if (input == null) return ""
        val wrapper = buildJsonObject {
            put("json", input)
        }
        return wrapper.toString()
    }
}
