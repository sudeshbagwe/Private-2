package com.internal.appprivacy

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.ByteArrayOutputStream

class MainActivity : FlutterActivity() {

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "app_privacy/native")
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "getApps" -> result.success(apps())
                    "getIcon" -> result.success(icon(call.arguments as String))
                    "getState" -> {
                        Guard.sync(this)
                        result.success(
                            mapOf(
                                "protected" to Prefs.protectedApps(this).toList(),
                                "blur" to Prefs.blur(this),
                                "paused" to Prefs.paused(this),
                                "usageOk" to Guard.hasUsage(this),
                                "overlayOk" to Guard.hasOverlay(this),
                                "notifOk" to notificationsOk()
                            )
                        )
                    }
                    "setProtected" -> {
                        Prefs.setProtected(this, (call.arguments as List<*>).map { it.toString() }.toSet())
                        Guard.sync(this)
                        result.success(null)
                    }
                    "setBlur" -> {
                        Prefs.setBlur(this, (call.arguments as Number).toInt())
                        result.success(null)
                    }
                    "setPaused" -> {
                        Prefs.setPaused(this, call.arguments as Boolean)
                        Guard.sync(this)
                        result.success(null)
                    }
                    "openUsageAccess" -> {
                        open(Settings.ACTION_USAGE_ACCESS_SETTINGS, withPackage = true)
                        result.success(null)
                    }
                    "openOverlaySettings" -> {
                        open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, withPackage = true)
                        result.success(null)
                    }
                    "requestNotifications" -> {
                        if (Build.VERSION.SDK_INT >= 33) {
                            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
                        }
                        result.success(null)
                    }
                    else -> result.notImplemented()
                }
            }
    }

    private fun open(action: String, withPackage: Boolean) {
        try {
            val i = Intent(action)
            if (withPackage) i.data = Uri.parse("package:$packageName")
            startActivity(i)
        } catch (e: Exception) {
            startActivity(Intent(action))
        }
    }

    private fun notificationsOk(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Apps that have a launcher icon (the ones a person actually opens). */
    private fun apps(): List<Map<String, String>> {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
            .map { mapOf("package" to it.first, "label" to it.second) }
    }

    private fun icon(pkg: String): ByteArray? = try {
        val d = packageManager.getApplicationIcon(pkg)
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, size, size)
        d.draw(Canvas(bmp))
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }
}
