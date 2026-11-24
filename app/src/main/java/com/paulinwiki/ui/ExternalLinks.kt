package com.paulinwiki.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

fun isHttpUrl(text: String?): Boolean = text?.trim()?.let { it.startsWith("http://") || it.startsWith("https://") } == true

/** Abre um link (site, álbum do Google Fotos, geo:) no app que o Android escolher. */
fun openExternal(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.trim().toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Nenhum app encontrado para abrir este link", Toast.LENGTH_SHORT).show()
    }
}
