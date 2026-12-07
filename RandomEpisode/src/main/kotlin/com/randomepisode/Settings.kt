package com.randomepisode

import android.app.AlertDialog
import android.content.Context
import android.util.Log
import android.widget.Toast

/** Plugin settings, opened from the plugin's settings button in CloudStream. */
object Settings {
    private const val TAG = "RandomEpisode"
    private const val PREFS = "RandomEpisode"
    private const val KEY_TV_PLACEMENT = "tv_placement"

    enum class TvPlacement(val label: String) {
        ACTION_ROW("Action row (next to Resume)"),
        EPISODES_PANEL("Episodes panel (under the seasons)"),
    }

    fun tvPlacement(context: Context): TvPlacement {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TV_PLACEMENT, null)
        return TvPlacement.entries.firstOrNull { it.name == stored } ?: TvPlacement.ACTION_ROW
    }

    private fun setTvPlacement(context: Context, placement: TvPlacement) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TV_PLACEMENT, placement.name).apply()
    }

    fun show(context: Context) {
        try {
            val options = TvPlacement.entries
            val current = options.indexOf(tvPlacement(context))
            AlertDialog.Builder(context)
                .setTitle("TV layout: where the Random buttons go")
                .setSingleChoiceItems(options.map { it.label }.toTypedArray(), current) { dialog, which ->
                    setTvPlacement(context, options[which])
                    dialog.dismiss()
                    Toast.makeText(context, "Applies the next time you open a show", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Close", null)
                .show()
        } catch (t: Throwable) {
            Log.e(TAG, "Opening settings failed", t)
        }
    }
}
