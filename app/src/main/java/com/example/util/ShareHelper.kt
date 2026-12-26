package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.model.ScheduledPost

object ShareHelper {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }

    fun buildFullCaption(post: ScheduledPost): String = buildString {
        appendLine(post.title)
        if (post.description.isNotBlank()) {
            appendLine()
            appendLine(post.description)
        }
        if (post.tags.isNotEmpty()) {
            appendLine()
            appendLine(post.tags.joinToString(" ") { if (it.startsWith("#")) it else "#${it.replace(" ", "")}" })
        }
    }.trim()

    fun sharePostWithVideo(context: Context, post: ScheduledPost) {
        val caption = buildFullCaption(post)
        copyToClipboard(context, "Caption & Tags", caption)

        val videoUri = post.videoUri.takeIf { it.isNotBlank() }?.let {
            try {
                Uri.parse(it)
            } catch (_: Exception) {
                null
            }
        }

        val intent = if (videoUri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, videoUri)
                putExtra(Intent.EXTRA_SUBJECT, post.title)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, post.title)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(
            Intent.createChooser(intent, "Upload / Share to ${post.platform}")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
