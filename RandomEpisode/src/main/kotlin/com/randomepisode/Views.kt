package com.randomepisode

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.View

/**
 * Looks up the app's resources by name. Compile-time R ids from the CloudStream stubs belong to
 * one particular build, so they can't be trusted against whatever version is installed.
 */
internal object AppRes {
    private const val TAG = "RandomEpisode"
    private const val APP_PACKAGE = "com.lagradost.cloudstream3"

    fun id(context: Context, name: String, type: String = "id"): Int {
        val res = context.resources
        var id = res.getIdentifier(name, type, APP_PACKAGE)
        if (id == 0) id = res.getIdentifier(name, type, context.packageName)
        if (id == 0) Log.w(TAG, "App resource $type/$name not found")
        return id
    }

    fun drawable(context: Context, name: String): Drawable? = try {
        val id = id(context, name, "drawable")
        if (id == 0) null else context.getDrawable(id)
    } catch (t: Throwable) {
        Log.w(TAG, "Loading drawable $name failed", t)
        null
    }
}

/** Finds a view by the app's id name inside this view tree. */
@Suppress("UNCHECKED_CAST")
internal fun <T : View> View.findAppView(name: String): T? {
    val id = AppRes.id(context, name)
    return if (id == 0) null else findViewById<View>(id) as? T
}

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
