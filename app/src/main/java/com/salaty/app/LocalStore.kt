package com.salaty.app

import android.content.Context

object LocalStore {
    private const val PREF = "salaty_prefs"
    private const val TASBIH = "tasbih_count"
    private const val FAVORITES = "favorites"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun getTasbih(context: Context): Int = prefs(context).getInt(TASBIH, 0)

    fun setTasbih(context: Context, value: Int) {
        prefs(context).edit().putInt(TASBIH, value).apply()
    }

    fun getFavorites(context: Context): MutableSet<String> =
        prefs(context).getStringSet(FAVORITES, emptySet())?.toMutableSet() ?: mutableSetOf()

    fun toggleFavorite(context: Context, text: String): Boolean {
        val set = getFavorites(context)
        val added = if (set.contains(text)) {
            set.remove(text)
            false
        } else {
            set.add(text)
            true
        }
        prefs(context).edit().putStringSet(FAVORITES, set).apply()
        return added
    }
}
