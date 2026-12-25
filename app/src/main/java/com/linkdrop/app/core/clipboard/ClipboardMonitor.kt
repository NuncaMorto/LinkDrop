package com.linkdrop.app.core.clipboard

import android.content.ClipboardManager
import android.content.Context
import com.linkdrop.app.data.extractor.LinkParser
import com.linkdrop.app.data.extractor.ParsedLink
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClipboardMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun readRawText(): String? {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        if (!manager.hasPrimaryClip()) return null
        val clip = manager.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun detectSupportedLink(): ParsedLink? {
        val raw = readRawText() ?: return null
        val parsed = LinkParser.parse(raw) ?: return null
        return if (parsed.isKnownSocialHost) parsed else null
    }
}
