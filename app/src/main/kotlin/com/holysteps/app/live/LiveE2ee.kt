package com.holysteps.app.live

import com.holysteps.app.data.relay.RelayCrypto

/**
 * Live Rooms end-to-end encryption (shared spec "Live Rooms E2EE", the same on web, Android and iOS).
 *
 * Audio frames are encrypted by LiveKit's built-in E2EE (AES-GCM frame encryption) with one SHARED key for the room,
 * default LiveKit ratchet settings. The key comes from the group's current group key Kg (the same Kg that seals relay
 * group messages, [RelayCrypto.Box.kg]):
 *
 *   k = HKDF-SHA256(ikm = Kg (32 bytes), salt = UTF-8 "hs-live-e2ee-v1", info = UTF-8 roomName, L = 32)
 *
 * and is handed to LiveKit as the string base64url(k) without padding (LiveKit Android `setSharedKey(String)` takes
 * the string's UTF-8 bytes and derives the frame key from them, as the JS and Swift SDKs do). The voice server only
 * forwards frames it cannot decode. A rekey (someone removed) changes Kg, so the next key changes too.
 */
object LiveE2ee {
    const val SALT = "hs-live-e2ee-v1"

    /** Pure (tested against the shared vector): the room's shared key string. */
    fun roomKey(kg: ByteArray, roomName: String): String {
        require(kg.size == 32) { "group key must be 32 bytes" }
        require(roomName.isNotBlank()) { "room name missing" }
        return RelayCrypto.b64u(RelayCrypto.hkdf(kg, SALT.toByteArray(Charsets.UTF_8), roomName.toByteArray(Charsets.UTF_8)))
    }

    /** The group's current Kg on this phone, or null when the phone doesn't hold the group key (then no room opens). */
    fun groupKey(ctx: android.content.Context, gid: String): ByteArray? {
        val g = com.holysteps.app.data.relay.RelayGroups.get(ctx, gid) ?: return null
        return com.holysteps.app.data.relay.RelayGroups.box(ctx, g)?.kg
    }

    /** Only the token can set this participant attribute (server rooms.ts HOST_ATTR); it marks the room's host. */
    const val HOST_ATTR = "hs_role"
    const val HOST_VALUE = "host"

    fun isHostAttr(attributes: Map<String, String>?): Boolean = attributes?.get(HOST_ATTR) == HOST_VALUE
}
