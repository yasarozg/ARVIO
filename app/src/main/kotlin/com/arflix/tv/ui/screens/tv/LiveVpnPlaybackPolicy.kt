package com.arflix.tv.ui.screens.tv

import com.arflix.tv.data.model.PlaylistGroupKey
import com.arflix.tv.data.repository.StalkerPortalSupport

/** Shared Live TV policy used by both explicit playback and Home's silent preview. */
internal fun requiresVpnForIptvChannel(
    channelId: String,
    groupName: String,
    vpnRequiredGroups: Collection<String>,
): Boolean = PlaylistGroupKey.build(
    StalkerPortalSupport.playlistIdFromChannelId(channelId),
    groupName,
) in vpnRequiredGroups

internal fun canPlayIptvChannel(
    channelId: String,
    groupName: String,
    vpnRequiredGroups: Collection<String>,
    isVpnActive: Boolean,
): Boolean = !requiresVpnForIptvChannel(channelId, groupName, vpnRequiredGroups) || isVpnActive
