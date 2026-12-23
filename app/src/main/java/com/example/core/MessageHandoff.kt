package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.MessageChannel

/**
 * Zero-permission clipboard and intent handoff helper for Zalo & Messenger.
 */
object MessageHandoff {
    const val ZALO_PACKAGE = "com.zing.zalo"
    const val MESSENGER_PACKAGE = "com.facebook.orca"

    fun copyToClipboard(context: Context, text: String, label: String = "Phản hồi AI") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readFromClipboard(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Copies reply text, tries opening Zalo/Messenger directly if installed,
     * otherwise opens the Android share sheet with the reply text.
     * Returns true if the target messaging app was opened directly.
     */
    fun copyAndOpenChannel(
        context: Context,
        channel: MessageChannel,
        replyText: String
    ): Boolean {
        copyToClipboard(context, replyText)
        val pkg = if (channel == MessageChannel.ZALO) ZALO_PACKAGE else MESSENGER_PACKAGE
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return true
        }
        shareText(context, replyText)
        return false
    }

    fun shareText(context: Context, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, "Gửi phản hồi qua...")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
