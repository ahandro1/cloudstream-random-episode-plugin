package com.randomepisode

import android.content.Context
import android.util.Log
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class RandomEpisodePlugin : Plugin() {

    override fun load(context: Context) {
        try {
            // A plugin reload creates a new instance; drop the old hooks first.
            PageHooks.stop()
            PageHooks.start(context)
        } catch (t: Throwable) {
            Log.e(TAG, "Random Episode failed to load", t)
        }
        openSettings = { ctx -> Settings.show(ctx) }
    }

    override fun beforeUnload() {
        try {
            PageHooks.stop()
        } catch (t: Throwable) {
            Log.e(TAG, "Random Episode failed to unload cleanly", t)
        }
    }

    companion object {
        private const val TAG = "RandomEpisode"
    }
}
