package com.arflix.tv.fork

import com.arflix.tv.data.model.Episode
import com.arflix.tv.data.model.PlaylistGroupKey
import com.arflix.tv.data.model.absoluteEpisodeNumberForVod
import com.arflix.tv.data.repository.sanitizeCloudPayloadForDeviceSync
import com.arflix.tv.data.repository.sync.MdbListRemoteProvider
import com.arflix.tv.data.repository.sync.RemoteSyncManager
import com.arflix.tv.data.repository.sync.SimklRemoteProvider
import com.arflix.tv.data.repository.sync.SyncProvider
import com.arflix.tv.data.repository.sync.SyncProviderStore
import com.arflix.tv.data.repository.sync.TrackingFeature
import com.arflix.tv.data.repository.sync.TraktRemoteProvider
import com.arflix.tv.ui.screens.tv.canPlayIptvChannel
import com.arflix.tv.util.EpisodeAvailability
import com.arflix.tv.util.formatAppDate
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ArvioForkRegressionTest {
    @Test fun `VOD prefers numbered Turkish title over stale absolute number`() {
        val episode = Episode(1, 1, 5, name = "139. Bölüm", absoluteEpisodeNumber = 136)
        assertEquals(139, episode.absoluteEpisodeNumberForVod())
        assertNull(Episode(1, 1, 5, name = "Yeni Başlangıç").absoluteEpisodeNumberForVod())
    }

    @Test fun `VPN category policy blocks both Home and Live playback until connected`() {
        val required = setOf(PlaylistGroupKey.build("provider", "TR-SPOR"))
        assertFalse(canPlayIptvChannel("provider:42", "TR-SPOR", required, isVpnActive = false))
        assertTrue(canPlayIptvChannel("provider:42", "TR-SPOR", required, isVpnActive = true))
        assertTrue(canPlayIptvChannel("provider:42", "News", required, isVpnActive = false))
    }

    @Test fun `cloud payload keeps Trakt sessions and IPTV credentials device-local`() {
        val payload = """{
            "traktTokens":{"profile-a":{"accessToken":"secret"}},
            "iptvM3uUrl":"https://user:pass@example.test/list.m3u",
            "iptvEpgUrl":"https://guide.example.test/guide.xml",
            "iptvByProfile":{"profile-a":{"m3uUrl":"https://user:pass@example.test/list.m3u","epgUrl":"https://guide.example.test/guide.xml","playlists":[{"m3uUrl":"https://user:pass@example.test/second.m3u","epgUrl":"https://guide.example.test/second.xml","epgUrls":["https://guide.example.test/extra.xml"]}]}}
        }"""
        val result = JSONObject(sanitizeCloudPayloadForDeviceSync(payload) { "redacted:${it.substringAfterLast('/')}" })

        assertFalse(result.has("traktTokens"))
        assertEquals("", result.getString("iptvEpgUrl"))
        assertEquals("redacted:list.m3u", result.getString("iptvM3uUrl"))
        val profile = result.getJSONObject("iptvByProfile").getJSONObject("profile-a")
        assertEquals("redacted:list.m3u", profile.getString("m3uUrl"))
        assertEquals("", profile.getString("epgUrl"))
        assertTrue(profile.getBoolean("credentialsExcluded"))
        assertEquals(0, profile.getJSONArray("playlists").getJSONObject(0).getJSONArray("epgUrls").length())
    }

    @Test fun `failed Trakt read is never presented as an empty watchlist`() = runBlocking {
        val store = mockk<SyncProviderStore>()
        val trakt = mockk<TraktRemoteProvider>()
        val mdbList = mockk<MdbListRemoteProvider>()
        val simkl = mockk<SimklRemoteProvider>()
        val manager = RemoteSyncManager(store, trakt, mdbList, simkl)
        coEvery { trakt.isConnected() } returns true
        coEvery { mdbList.isConnected() } returns false
        coEvery { simkl.isConnected() } returns false
        coEvery { store.readProviders(TrackingFeature.WATCHLIST) } returns setOf(SyncProvider.TRAKT)
        coEvery { trakt.getWatchlist() } throws IllegalStateException("offline")

        val result = manager.getWatchlist()

        assertTrue(result?.failed == true)
        assertNull(result?.items)
    }

    @Test fun `Turkish labels and unaired filter preserve fork defaults`() {
        assertEquals("30 Oca 2026", formatAppDate("2026-01-30", "tr-TR"))
        assertEquals(listOf("aired", "unknown"), EpisodeAvailability.filterAiredForDisplay(
            listOf("aired", "future", "unknown"),
            { value -> mapOf("aired" to "2026-09-12", "future" to "2026-09-14", "unknown" to "").getValue(value) },
            LocalDate.of(2026, 9, 13),
        ))
    }
}
