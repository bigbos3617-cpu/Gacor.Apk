package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.GitHubValidators
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

fun openSafeHttpsUrl(context: Context, rawUrl: String) {
    val safeUrl = GitHubValidators.sanitizeHttpsUrl(rawUrl)
    if (safeUrl.isEmpty()) {
        Toast.makeText(context, "URL tidak valid.", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Tidak dapat membuka tautan di browser.", Toast.LENGTH_SHORT).show()
    }
}

private val INDONESIAN_LOCALE: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()

private fun parseIsoDate(iso: String): java.util.Date? {
    if (iso.isBlank()) return null
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX"
    )
    for (pattern in patterns) {
        try {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = sdf.parse(iso)
            if (parsed != null) return parsed
        } catch (_: Exception) {
            // try next format
        }
    }
    return null
}

fun formatDateId(iso: String): String {
    val date = parseIsoDate(iso) ?: return iso.ifBlank { "—" }
    return try {
        SimpleDateFormat("dd MMM yyyy", INDONESIAN_LOCALE).format(date)
    } catch (_: Exception) {
        iso
    }
}

fun formatDateTimeId(iso: String): String {
    val date = parseIsoDate(iso) ?: return iso.ifBlank { "—" }
    return try {
        SimpleDateFormat("dd MMM yyyy, HH:mm", INDONESIAN_LOCALE).format(date)
    } catch (_: Exception) {
        iso
    }
}
