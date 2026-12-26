package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri

object SocialAppLauncher {

    fun openYouTubeApp(context: Context, handle: String = ""): Boolean {
        val clean = handle.trim().removePrefix("@")
        val webUrl = if (clean.isNotBlank()) "https://www.youtube.com/@$clean" else "https://www.youtube.com"
        return launchPackageOrUrl(context, listOf("com.google.android.youtube"), webUrl)
    }

    fun openTikTokApp(context: Context, handle: String = ""): Boolean {
        val clean = handle.trim().removePrefix("@")
        val webUrl = if (clean.isNotBlank()) "https://www.tiktok.com/@$clean" else "https://www.tiktok.com"
        return launchPackageOrUrl(
            context,
            listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
            webUrl
        )
    }

    fun openInstagramApp(context: Context, handle: String = ""): Boolean {
        val clean = handle.trim().removePrefix("@")
        val webUrl = if (clean.isNotBlank()) "https://www.instagram.com/$clean/" else "https://www.instagram.com"
        return launchPackageOrUrl(context, listOf("com.instagram.android"), webUrl)
    }

    private fun launchPackageOrUrl(
        context: Context,
        packages: List<String>,
        fallbackUrl: String
    ): Boolean {
        for (pkg in packages) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return try {
                    context.startActivity(launch)
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }
        return try {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
