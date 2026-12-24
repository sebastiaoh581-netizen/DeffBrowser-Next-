package com.deff.browsera

import android.content.Context
import org.mozilla.geckoview.GeckoRuntime

/**
 * One GeckoRuntime per application process. GeckoView does not support creating
 * another active Gecko instance for each Activity. Activities own their sessions,
 * while this process-scoped runtime is shared by normal and private tabs.
 */
object DeffGeckoRuntime {
    @Volatile
    private var instance: GeckoRuntime? = null

    fun get(context: Context): GeckoRuntime {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: GeckoRuntime.create(context.applicationContext).also {
                instance = it
                it.warmUp()
            }
        }
    }
}
