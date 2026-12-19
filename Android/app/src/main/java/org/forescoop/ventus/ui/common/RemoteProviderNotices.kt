package org.forescoop.ventus.ui.common

import android.content.Context
import androidx.core.content.edit

object RemoteProviderNotices {
    private const val PREFS = "remote_notices"
    private const val KEY_DISMISSED = "dismissed_providers"

    fun dismissed(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_DISMISSED, null).orEmpty().toSet()

    fun dismiss(context: Context, ids: Collection<String>): Set<String> = save(context, dismissed(context) + ids)

    fun prune(context: Context, off: Set<String>): Set<String> {
        val before = dismissed(context)
        val kept = before intersect off
        return if (kept == before) before else save(context, kept)
    }

    private fun save(context: Context, ids: Set<String>): Set<String> {
        prefs(context).edit { putStringSet(KEY_DISMISSED, ids) }
        return ids
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
