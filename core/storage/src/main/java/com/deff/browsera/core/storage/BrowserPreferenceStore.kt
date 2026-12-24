package com.deff.browsera.core.storage
import android.content.Context
import android.content.SharedPreferences
class BrowserPreferenceStore(context:Context) {
 val preferences:SharedPreferences=context.applicationContext.getSharedPreferences("deff_browser_preferences",Context.MODE_PRIVATE)
}
