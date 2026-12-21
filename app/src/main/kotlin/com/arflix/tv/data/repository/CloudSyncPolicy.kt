package com.arflix.tv.data.repository

/** Fork policy: cloud traffic runs only from explicit Settings actions. */
internal object CloudSyncPolicy {
    const val MANUAL_ONLY: Boolean = true
}
