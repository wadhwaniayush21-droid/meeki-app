package com.example.core

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import java.security.MessageDigest

/**
 * Safely initializes and accesses Firebase so the app never crashes on launch if
 * google-services.json is missing or FirebaseInitProvider did not run (for example
 * in local GitHub clones, offline emulators, or test environments).
 */
object SafeFirebase {

    private const val TAG = "SafeFirebase"

    fun tryInitialize(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        return try {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(appContext) != null
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Firebase unavailable in this build: ${t.message}")
            false
        }
    }

    fun authOrNull(context: Context): FirebaseAuth? {
        return try {
            if (!tryInitialize(context)) return null
            Firebase.auth
        } catch (t: Throwable) {
            Log.w(TAG, "FirebaseAuth unavailable: ${t.message}")
            null
        }
    }

    /** Returns the running APK's colon-separated SHA-1 fingerprint for Firebase OAuth troubleshooting. */
    @Suppress("DEPRECATION")
    fun appSigningSha1(context: Context): String? {
        return try {
            val pm = context.packageManager
            val signatureBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                val sigs = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                sigs.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return null

            val md = MessageDigest.getInstance("SHA-1")
            md.digest(signatureBytes).joinToString(":") { "%02X".format(it) }
        } catch (_: Throwable) {
            null
        }
    }
}
