package com.linkdrop.app.feature.share

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.linkdrop.app.MainActivity

class ShareReceiverActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            else -> null
        }

        if (!sharedText.isNullOrBlank()) {
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                action = ACTION_HANDLE_SHARED_LINK
                putExtra(EXTRA_SHARED_TEXT, sharedText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(launchIntent)
        }
        finish()
    }

    companion object {
        const val ACTION_HANDLE_SHARED_LINK = "com.linkdrop.app.ACTION_HANDLE_SHARED_LINK"
        const val EXTRA_SHARED_TEXT = "extra_shared_text"
    }
}
