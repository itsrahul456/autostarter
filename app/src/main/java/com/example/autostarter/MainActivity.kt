package com.example.autostarter

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

class MainActivity : Activity() {

    data class AppItem(val label: String, val pkg: String)

    private lateinit var status: TextView
    private lateinit var permBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        status = TextView(this).apply {
            textSize = 16f
            setPadding(32, 32, 32, 16)
        }
        permBtn = Button(this).apply {
            text = "Overlay permission do"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .map { AppItem(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }

        val list = ListView(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_list_item_1,
                apps.map { "${it.label}\n${it.pkg}" }
            )
            setOnItemClickListener { _, _, position, _ ->
                prefs.edit().putString("target", apps[position].pkg).apply()
                startForegroundService(Intent(this@MainActivity, WatcherService::class.java))
                refresh()
            }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(status)
            addView(permBtn)
            addView(list)
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val target = getSharedPreferences("cfg", MODE_PRIVATE).getString("target", null)
        status.text = if (target == null) {
            "Target app: abhi koi nahi chuni.\nNeeche list se app chuno."
        } else {
            "Target app: $target\n(Data clear hote hi ye auto start hogi)"
        }
        permBtn.visibility = if (Settings.canDrawOverlays(this)) View.GONE else View.VISIBLE
    }
}
