package com.internal.appprivacy

import android.content.Context

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("pg_prefs", Context.MODE_PRIVATE)

    fun protectedApps(c: Context): Set<String> = sp(c).getStringSet("apps", emptySet()) ?: emptySet()
    fun setProtected(c: Context, apps: Set<String>) =
        sp(c).edit().putStringSet("apps", HashSet(apps)).apply()

    fun blur(c: Context): Int = sp(c).getInt("blur", 40)
    fun setBlur(c: Context, v: Int) = sp(c).edit().putInt("blur", v).apply()

    fun paused(c: Context): Boolean = sp(c).getBoolean("paused", false)
    fun setPaused(c: Context, v: Boolean) = sp(c).edit().putBoolean("paused", v).apply()
}
