package com.randomepisode

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import com.lagradost.cloudstream3.CommonActivity
import java.util.WeakHashMap

/**
 * Watches for the show page being created. CloudStream has no plugin hook for its UI, so this
 * listens to fragment lifecycle events on the app's activity, including a new activity after a
 * rotation or theme change, and hands every new fragment view to [Injector].
 */
object PageHooks {
    private const val TAG = "RandomEpisode"
    private val lock = Any()
    private var application: Application? = null
    private val attached = WeakHashMap<FragmentActivity, Boolean>()

    private val fragmentCallbacks = object : FragmentManager.FragmentLifecycleCallbacks() {
        override fun onFragmentViewCreated(fm: FragmentManager, f: Fragment, v: View, savedInstanceState: Bundle?) {
            Injector.onResultView(f, v)
        }
    }

    private val activityCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = attach(activity)
        override fun onActivityDestroyed(activity: Activity) {
            synchronized(lock) { attached.remove(activity) }
        }
        override fun onActivityStarted(activity: Activity) {}
        override fun onActivityResumed(activity: Activity) {}
        override fun onActivityPaused(activity: Activity) {}
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    }

    fun start(context: Context) {
        val app = context.applicationContext as? Application
        synchronized(lock) {
            if (app != null && application == null) {
                app.registerActivityLifecycleCallbacks(activityCallbacks)
                application = app
            }
        }
        // The app's activity already exists when plugins load.
        val current = CommonActivity.activity ?: (context as? Activity)
        if (current != null) {
            attach(current)
            (current as? FragmentActivity)?.let { scan(it.supportFragmentManager) }
        }
    }

    fun stop() {
        synchronized(lock) {
            try {
                application?.unregisterActivityLifecycleCallbacks(activityCallbacks)
            } catch (t: Throwable) {
                Log.e(TAG, "Unregistering activity callbacks failed", t)
            }
            application = null
            for (activity in attached.keys.toList()) {
                try {
                    activity.supportFragmentManager.unregisterFragmentLifecycleCallbacks(fragmentCallbacks)
                } catch (t: Throwable) {
                    Log.e(TAG, "Unregistering fragment callbacks failed", t)
                }
            }
            attached.clear()
        }
    }

    private fun attach(activity: Activity) {
        val fragmentActivity = activity as? FragmentActivity ?: return
        synchronized(lock) {
            if (attached.containsKey(fragmentActivity)) return
            try {
                // recursive = true: the show page lives inside the navigation host fragment.
                fragmentActivity.supportFragmentManager.registerFragmentLifecycleCallbacks(fragmentCallbacks, true)
                attached[fragmentActivity] = true
            } catch (t: Throwable) {
                Log.e(TAG, "Registering fragment callbacks failed", t)
            }
        }
    }

    /** For a plugin reload while a show page is already open. */
    private fun scan(fm: FragmentManager) {
        try {
            for (f in fm.fragments) {
                f.view?.let { Injector.onResultView(f, it) }
                if (f.isAdded) scan(f.childFragmentManager)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Scanning open pages failed", t)
        }
    }
}
