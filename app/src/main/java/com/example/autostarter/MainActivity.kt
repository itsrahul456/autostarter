package com.example.autostarter

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    data class AppItem(val label: String, val pkg: String)

    private class Holder(
        val row: LinearLayout,
        val icon: ImageView,
        val name: TextView,
        val pkg: TextView,
        val tick: TextView
    )

    private val primary = Color.parseColor("#4F46E5")
    private val bg = Color.parseColor("#F5F6FA")
    private val ink = Color.parseColor("#111827")
    private val muted = Color.parseColor("#6B7280")
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var allApps: List<AppItem>
    private var shown: List<AppItem> = emptyList()
    private lateinit var appAdapter: AppAdapter
    private lateinit var statusIcon: ImageView
    private lateinit var statusTitle: TextView
    private lateinit var statusSub: TextView
    private lateinit var statusChip: TextView
    private lateinit var permBtn: Button
    private lateinit var stopBtn: Button
    private lateinit var accessBtn: Button
    private lateinit var battBtn: Button
    private lateinit var notifBtn: Button
    private lateinit var blockSwitch: Switch
    private lateinit var blockInfo: TextView
    private var updating = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun smallBtn(label: String, fg: Int, back: Int, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 11f
        setTextColor(fg)
        background = rounded(back, 12)
        setPadding(dp(2), 0, dp(2), 0)
        setOnClickListener { onClick() }
    }

    private fun listenerEnabled(): Boolean {
        val s = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return s?.contains(packageName) == true
    }

    private fun prefs() = getSharedPreferences("cfg", MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(16), dp(20), 0)
        }

        root.addView(TextView(this).apply {
            text = "AutoStarter"
            textSize = 26f
            setTextColor(ink)
            typeface = Typeface.DEFAULT_BOLD
        })

        // Status card
        statusIcon = ImageView(this)
        statusTitle = TextView(this).apply {
            textSize = 16f
            setTextColor(ink)
            typeface = Typeface.DEFAULT_BOLD
        }
        statusSub = TextView(this).apply {
            textSize = 12f
            setTextColor(muted)
        }
        statusChip = TextView(this).apply {
            textSize = 11f
            setPadding(dp(10), dp(3), dp(10), dp(3))
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(statusTitle)
            addView(statusSub)
            addView(statusChip, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(6) })
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(Color.WHITE, 16)
            elevation = dp(2).toFloat()
            addView(statusIcon, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) })
            addView(textCol, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        root.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })

        // Notification block card
        blockSwitch = Switch(this).apply {
            text = "Notification block"
            textSize = 15f
            setTextColor(ink)
            typeface = Typeface.DEFAULT_BOLD
            setOnCheckedChangeListener { _, checked ->
                if (!updating) {
                    prefs().edit().putBoolean("block", checked).apply()
                    refresh()
                }
            }
        }
        blockInfo = TextView(this).apply {
            textSize = 12f
            setTextColor(muted)
        }
        val blockCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = rounded(Color.WHITE, 16)
            elevation = dp(2).toFloat()
            addView(blockSwitch)
            addView(blockInfo)
        }
        root.addView(blockCard, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

        // Overlay permission
        permBtn = Button(this).apply {
            text = "Overlay permission do"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(primary, 12)
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
        root.addView(permBtn, LinearLayout.LayoutParams(MATCH, dp(44)).apply { topMargin = dp(10) })

        // Button row
        stopBtn = smallBtn("⏻ Off", Color.parseColor("#DC2626"), Color.parseColor("#FEE2E2")) { stopWatching() }
        accessBtn = smallBtn("🔔 Access", Color.WHITE, primary) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        battBtn = smallBtn("🔋 Battery", ink, Color.parseColor("#E5E7EB")) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        notifBtn = smallBtn("⚙ Notif", ink, Color.parseColor("#E5E7EB")) {
            val t = prefs().getString("target", null)
            if (t != null) {
                startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, t)
                )
            }
        }
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(stopBtn, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) })
            addView(accessBtn, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) })
            addView(battBtn, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) })
            addView(notifBtn, LinearLayout.LayoutParams(0, dp(42), 1f))
        }
        root.addView(btnRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })

        // Search box
        val search = EditText(this).apply {
            hint = "App dhundo..."
            isSingleLine = true
            textSize = 15f
            setTextColor(ink)
            setHintTextColor(muted)
            setPadding(dp(16), 0, dp(16), 0)
            background = rounded(Color.WHITE, 12, Color.parseColor("#E5E7EB"))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    filter(s?.toString() ?: "")
                }
            })
        }
        root.addView(search, LinearLayout.LayoutParams(MATCH, dp(46)).apply { topMargin = dp(10) })

        // Package detection
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        allApps = packageManager.queryIntentActivities(launcherIntent, 0)
            .map { AppItem(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
        shown = allApps

        appAdapter = AppAdapter()
        val list = ListView(this).apply {
            adapter = appAdapter
            divider = null
            dividerHeight = 0
            clipToPadding = false
            setPadding(0, dp(8), 0, dp(16))
            setOnItemClickListener { _, _, pos, _ -> pick(shown[pos].pkg) }
        }
        root.addView(list, LinearLayout.LayoutParams(MATCH, 0, 1f))

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
        appAdapter.notifyDataSetChanged()
    }

    private fun filter(q: String) {
        val t = q.trim().lowercase()
        shown = if (t.isEmpty()) allApps else allApps.filter {
            it.label.lowercase().contains(t) || it.pkg.lowercase().contains(t)
        }
        appAdapter.notifyDataSetChanged()
    }

    private fun rebindBlocker() {
        try {
            NotificationListenerService.requestRebind(
                ComponentName(this, NotificationBlocker::class.java)
            )
        } catch (e: Exception) {
        }
    }

    private fun pick(pkg: String) {
        prefs().edit()
            .putString("target", pkg)
            .putBoolean("block", true)
            .apply()
        startForegroundService(Intent(this, WatcherService::class.java))
        rebindBlocker()
        refresh()
        appAdapter.notifyDataSetChanged()
    }

    private fun stopWatching() {
        prefs().edit().remove("target").apply()
        stopService(Intent(this, WatcherService::class.java))
        refresh()
        appAdapter.notifyDataSetChanged()
    }

    private fun setChip(text: String, fg: Int, back: Int) {
        statusChip.text = text
        statusChip.setTextColor(fg)
        statusChip.background = rounded(back, 12)
    }

    private fun refresh() {
        val target = prefs().getString("target", null)
        val access = listenerEnabled()
        val blockOn = prefs().getBoolean("block", true)

        var label = target ?: ""
        if (target == null) {
            statusIcon.visibility = View.GONE
            statusTitle.text = "Koi app nahi chuni"
            statusSub.text = "Neeche list se target app chuno"
            setChip("● Inactive", muted, Color.parseColor("#F3F4F6"))
        } else {
            statusIcon.visibility = View.VISIBLE
            try {
                statusIcon.setImageDrawable(packageManager.getApplicationIcon(target))
            } catch (e: Exception) {
                statusIcon.setImageDrawable(null)
            }
            label = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(target, 0)).toString()
            } catch (e: Exception) {
                target
            }
            statusTitle.text = label
            statusSub.text = target
            setChip("● Active", Color.parseColor("#16A34A"), Color.parseColor("#DCFCE7"))
        }

        updating = true
        blockSwitch.isChecked = blockOn
        updating = false
        blockInfo.text = when {
            target == null -> "Pehle neeche se app chuno"
            !access -> "⚠ \"🔔 Access\" dabao aur AutoStarter Blocker on karo, tab block chalega"
            blockOn -> "✓ $label ki notifications block ho rahi hain"
            else -> "Block off hai"
        }

        permBtn.visibility = if (Settings.canDrawOverlays(this)) View.GONE else View.VISIBLE
        stopBtn.visibility = if (target == null) View.GONE else View.VISIBLE
        notifBtn.visibility = if (target == null) View.GONE else View.VISIBLE
        accessBtn.visibility = if (access) View.GONE else View.VISIBLE
    }

    private fun makeHolder(): Holder {
        val icon = ImageView(this)
        val name = TextView(this).apply {
            textSize = 15f
            setTextColor(ink)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        val pkg = TextView(this).apply {
            textSize = 11f
            setTextColor(muted)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        val tick = TextView(this).apply {
            text = "✓"
            textSize = 20f
            setTextColor(primary)
            typeface = Typeface.DEFAULT_BOLD
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(name)
            addView(pkg)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(14) })
            addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(tick)
        }
        val h = Holder(row, icon, name, pkg, tick)
        row.tag = h
        return h
    }

    inner class AppAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val h = (convertView?.tag as? Holder) ?: makeHolder()
            val item = shown[position]
            val target = prefs().getString("target", null)
            val selected = item.pkg == target

            h.name.text = item.label
            h.pkg.text = item.pkg
            h.tick.visibility = if (selected) View.VISIBLE else View.GONE
            h.row.background = rounded(
                if (selected) Color.parseColor("#EEF2FF") else Color.TRANSPARENT, 12
            )
            try {
                h.icon.setImageDrawable(packageManager.getApplicationIcon(item.pkg))
            } catch (e: Exception) {
                h.icon.setImageDrawable(null)
            }
            return h.row
        }
    }
}
