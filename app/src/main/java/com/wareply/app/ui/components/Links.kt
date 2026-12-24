// Opens web links, and keeps codes and versions left to right in every language.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.core.net.toUri

/** Opens a fixed https link in the browser; never a link taken from messages or rules. */
fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        // No browser installed.
    }
}

/**
 * Keeps a version like 0.1.0-alpha.1 in one left-to-right run inside Hebrew or Arabic text,
 * so its parts are not reordered.
 */
internal fun ltr(text: String): String = "\u2066$text\u2069"
