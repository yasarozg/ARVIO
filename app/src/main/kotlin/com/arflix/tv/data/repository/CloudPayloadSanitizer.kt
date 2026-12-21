package com.arflix.tv.data.repository

import org.json.JSONArray
import org.json.JSONObject

/**
 * Removes device-local secrets from a cloud payload.  Kept pure so the fork's
 * privacy contract can be tested without constructing CloudSyncRepository.
 */
internal fun sanitizeCloudPayloadForDeviceSync(
    payload: String,
    redactIptvUrl: (String) -> String,
): String {
    val root = JSONObject(payload)
    fun redactProfile(profile: JSONObject) {
        if (profile.has("m3uUrl")) {
            profile.put("m3uUrl", redactIptvUrl(profile.optString("m3uUrl")))
        }
        profile.put("epgUrl", "")
        val playlists = profile.optJSONArray("playlists") ?: return
        for (index in 0 until playlists.length()) {
            val playlist = playlists.optJSONObject(index) ?: continue
            playlist.put("m3uUrl", redactIptvUrl(playlist.optString("m3uUrl")))
            playlist.put("epgUrl", "")
            playlist.put("epgUrls", JSONArray())
        }
        profile.put("credentialsExcluded", true)
        profile.put("epgSourcesExcluded", true)
    }

    root.optJSONObject("iptvByProfile")?.let { profiles ->
        val profileIds = profiles.keys()
        while (profileIds.hasNext()) {
            profiles.optJSONObject(profileIds.next())?.let(::redactProfile)
        }
    }
    if (root.has("iptvM3uUrl")) {
        root.put("iptvM3uUrl", redactIptvUrl(root.optString("iptvM3uUrl")))
    }
    root.put("iptvEpgUrl", "")
    // OAuth sessions are specific to this device and must never be restored by cloud sync.
    root.remove("traktTokens")
    return root.toString()
}
