package com.nexus.controller.networking

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class InputStatePayload(
    val buttons: Int,
    val lx: Float,
    val ly: Float,
    val rx: Float,
    val ry: Float,
    val lt: Float,
    val rt: Float
)

@Serializable
data class WirePacket(
    val v: Int = 1,
    val type: String,
    val seq: Long,
    val ts: Long,
    val sessionToken: String? = null,
    val payload: JsonElement
)

data class PairingTarget(
    val ip: String,
    val port: Int = 47890,
    val pin: String
) {
    companion object {
        fun parseQrUri(uri: String): PairingTarget? {
            if (!uri.startsWith("nexus://pair?")) return null
            val params = uri.removePrefix("nexus://pair?").split("&").associate {
                val parts = it.split("=", limit = 2)
                parts[0] to (parts.getOrNull(1) ?: "")
            }
            val ip = params["ip"] ?: return null
            val pin = params["pin"] ?: return null
            val port = params["port"]?.toIntOrNull() ?: 47890
            return if (isPrivateLanIp(ip) && pin.length == 6) PairingTarget(ip, port, pin) else null
        }

        fun isPrivateLanIp(ip: String): Boolean {
            val parts = ip.split(".").mapNotNull { it.toIntOrNull() }
            if (parts.size != 4 || parts.any { it !in 0..255 }) return false
            return parts[0] == 10 ||
                (parts[0] == 172 && parts[1] in 16..31) ||
                (parts[0] == 192 && parts[1] == 168) ||
                (parts[0] == 127 && parts[1] == 0 && parts[2] == 0 && parts[3] == 1)
        }
    }
}
