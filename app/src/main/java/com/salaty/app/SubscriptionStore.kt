package com.salaty.app

import android.content.Context

object SubscriptionStore {
    private const val PREF = "salaty_prefs"
    private const val PREMIUM = "premium_enabled"

    fun isPremium(context: Context): Boolean =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getBoolean(PREMIUM, false)

    // Development switch only. Real purchases must be connected to Google Play Billing.
    fun setPremiumForDevelopment(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putBoolean(PREMIUM, enabled).apply()
    }
}
