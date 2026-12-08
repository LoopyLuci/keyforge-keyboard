package io.loopyluci.keyforge.voice

import android.content.Context
import android.content.Intent
import io.loopyluci.keyforge.update.UpdateActions
import io.loopyluci.keyforge.update.UpdateInfo
import io.loopyluci.keyforge.update.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bridges the Keyboard to the separate KeyForge Voice app: checks whether it is
 * installed, opens it, or downloads and installs the latest release from the
 * Voice repo so a user can set Voice up straight from the Keyboard.
 */
object VoiceLink {
    const val VOICE_PACKAGE = "io.loopyluci.keyforge.voice"
    const val REPO = "keyforge-voice"

    /** Result key used when Voice sends a finished dictation back to the Keyboard. */
    object KeyForgeVoice {
        const val RESULT_TEXT = "text"
        const val EXTRA_RESULT_RECEIVER = "result_receiver"
    }

    data class Status(val installed: Boolean, val versionName: String?, val versionCode: Int)

    fun status(context: Context): Status {
        val pm = context.packageManager
        val installed = runCatching { pm.getLaunchIntentForPackage(VOICE_PACKAGE) != null }.getOrDefault(false)
        var code = 0
        var name: String? = null
        if (installed) {
            runCatching {
                val pi = pm.getPackageInfo(VOICE_PACKAGE, 0)
                @Suppress("DEPRECATION") code = pi.versionCode
                name = pi.versionName
            }
        }
        return Status(installed, name, code)
    }

    fun open(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(VOICE_PACKAGE) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** Latest Voice release, or null if up to date / offline. Compares against
     *  Voice's own installed version, not the Keyboard's. When Voice is not
     *  installed (versionCode 0) the latest release is returned so the
     *  Keyboard can offer to install it. */
    suspend fun latest(context: Context): UpdateInfo? = withContext(Dispatchers.IO) {
        val st = status(context)
        val info = UpdateManager.latestRelease(REPO) ?: return@withContext null
        if (st.installed && st.versionName != null &&
            UpdateManager.compareVersions(info.versionName, st.versionName) <= 0) null else info
    }

    /** Downloads the latest Voice APK and launches the system installer. */
    suspend fun install(context: Context, onProgress: (Float) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val info = latest(context) ?: return@withContext false
        val file = UpdateManager.download(context, info) { onProgress(it) }
        if (!UpdateActions.canInstall(context)) {
            UpdateActions.openUnknownSources(context)
            false
        } else {
            UpdateActions.install(context, file)
        }
    }
}