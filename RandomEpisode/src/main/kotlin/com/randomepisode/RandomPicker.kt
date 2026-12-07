package com.randomepisode

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.lagradost.cloudstream3.ui.result.ACTION_PLAY_EPISODE_IN_PLAYER
import com.lagradost.cloudstream3.ui.result.EpisodeClickEvent
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.ui.result.ResultViewModel2
import java.lang.reflect.Field

/**
 * Picks a random episode from the show page's view model and plays it.
 *
 * ResultViewModel2 only exposes the episodes of the page you are looking at (50 at a time), so
 * the full lists come from two private fields, read by reflection. CloudStream release builds are
 * not minified, so these names are stable until the app itself renames them:
 *  - currentEpisodes: Map<EpisodeIndexer(dubStatus, season), List<ResultEpisode>>
 *  - currentIndex:    EpisodeIndexer of the season and dub status being shown
 */
object RandomPicker {
    private const val TAG = "RandomEpisode"

    enum class Scope { SEASON, ALL }

    private val episodesField: Field? by lazy { field("currentEpisodes") }
    private val indexField: Field? by lazy { field("currentIndex") }

    /** Last pick per show page, so two taps in a row never play the same episode. */
    private var lastPickedId: Int? = null

    private fun field(name: String): Field? = try {
        ResultViewModel2::class.java.getDeclaredField(name).apply { isAccessible = true }
    } catch (t: Throwable) {
        Log.e(TAG, "ResultViewModel2.$name not found; CloudStream may have changed", t)
        null
    }

    private fun currentIndex(vm: ResultViewModel2): ResultViewModel2.EpisodeIndexer? =
        indexField?.get(vm) as? ResultViewModel2.EpisodeIndexer

    private fun episodeMap(vm: ResultViewModel2): Map<*, *> =
        episodesField?.get(vm) as? Map<*, *> ?: emptyMap<Any, Any>()

    private fun Any?.asEpisodes(): List<ResultEpisode> =
        (this as? List<*>)?.filterIsInstance<ResultEpisode>() ?: emptyList()

    /**
     * Every episode in every season, for the dub status being shown. The player looks the episode
     * up in a list built from exactly these episodes, so a pick from here always plays.
     */
    fun allEpisodes(vm: ResultViewModel2): List<ResultEpisode> = try {
        val index = currentIndex(vm)
        episodeMap(vm).entries
            .filter { (key, _) ->
                index == null || (key as? ResultViewModel2.EpisodeIndexer)?.dubStatus == index.dubStatus
            }
            .flatMap { it.value.asEpisodes() }
    } catch (t: Throwable) {
        Log.e(TAG, "Reading all episodes failed", t)
        emptyList()
    }

    /** Every episode of the selected season, including ones outside the visible 50-episode page. */
    fun seasonEpisodes(vm: ResultViewModel2): List<ResultEpisode> = try {
        val index = currentIndex(vm)
        if (index == null) emptyList() else episodeMap(vm)[index].asEpisodes()
    } catch (t: Throwable) {
        Log.e(TAG, "Reading season episodes failed", t)
        emptyList()
    }

    fun play(context: Context, vm: ResultViewModel2, scope: Scope) {
        try {
            val pool = when (scope) {
                Scope.SEASON -> seasonEpisodes(vm)
                Scope.ALL -> allEpisodes(vm)
            }
            if (pool.isEmpty()) {
                Toast.makeText(context, "No episodes to pick from", Toast.LENGTH_SHORT).show()
                return
            }
            val choices = if (pool.size > 1) pool.filter { it.id != lastPickedId } else pool
            val pick = choices.random()
            lastPickedId = pick.id
            // Same event the app sends when you tap an episode, so watch progress, resume and
            // sync plugins all behave as normal.
            vm.handleAction(EpisodeClickEvent(null, ACTION_PLAY_EPISODE_IN_PLAYER, pick))
        } catch (t: Throwable) {
            Log.e(TAG, "Playing a random episode failed", t)
            Toast.makeText(context, "Couldn't start a random episode", Toast.LENGTH_SHORT).show()
        }
    }
}
