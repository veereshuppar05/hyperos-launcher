package com.veeresh.hyperlauncher

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var grid: GridLayout
    private lateinit var search: EditText
    private val columns = 5
    private val prefs by lazy { getSharedPreferences("hyperlauncher", MODE_PRIVATE) }
    private val ink = Color.rgb(28, 30, 36)
    private val muted = Color.rgb(104, 108, 119)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(245, 246, 249)
        window.navigationBarColor = Color.rgb(245, 246, 249)
        window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        buildUi()
        refreshGrid()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun pinned(): MutableSet<String> =
        prefs.getStringSet("pinned", emptySet())?.toMutableSet() ?: mutableSetOf()

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setBackgroundColor(Color.rgb(245, 246, 249))
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(4), dp(2), dp(8))
        }
        val date = TextView(this).apply {
            text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
            textSize = 14f
            setTextColor(muted)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val clock = TextView(this).apply {
            text = SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())
            textSize = 48f
            setTextColor(ink)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            includeFontPadding = false
        }
        top.addView(date)
        top.addView(clock, LinearLayout.LayoutParams(-1, dp(58)))
        root.addView(top)

        search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(Color.rgb(130, 134, 145))
            setTextColor(ink)
            textSize = 15f
            setSingleLine(true)
            setPadding(dp(18), 0, dp(18), 0)
            background = rounded(Color.WHITE, 28)
            elevation = dp(2).toFloat()
            compoundDrawablePadding = dp(10)
        }
        val searchLp = LinearLayout.LayoutParams(-1, dp(50))
        searchLp.topMargin = dp(10)
        searchLp.bottomMargin = dp(14)
        root.addView(search, searchLp)

        val section = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = TextView(this).apply {
            text = "All apps"
            textSize = 18f
            setTextColor(ink)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val count = TextView(this).apply {
            text = "On your home screen"
            textSize = 11f
            setTextColor(muted)
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
        }
        section.addView(label, LinearLayout.LayoutParams(0, dp(32), 1f))
        section.addView(count)
        root.addView(section)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        grid = GridLayout(this).apply {
            columnCount = columns
            useDefaultMargins = false
            alignmentMode = GridLayout.ALIGN_BOUNDS
            setPadding(0, dp(8), 0, dp(16))
        }
        scroll.addView(grid)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(Color.WHITE, 28)
            elevation = dp(3).toFloat()
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val dockText = TextView(this).apply {
            text = "Long-press an app to pin, manage or uninstall"
            textSize = 11f
            setTextColor(muted)
            gravity = Gravity.CENTER
        }
        dock.addView(dockText, LinearLayout.LayoutParams(-1, dp(36)))
        root.addView(dock, LinearLayout.LayoutParams(-1, dp(50)))
        setContentView(root)

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                refreshGrid()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun refreshGrid() {
        if (!::grid.isInitialized) return
        grid.removeAllViews()
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val all = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase(Locale.getDefault()) }

        val query = search.text?.toString().orEmpty().trim()
        val selected = if (query.isEmpty()) all else all.filter {
            it.loadLabel(pm).toString().contains(query, true)
        }
        val cellWidth = (resources.displayMetrics.widthPixels - dp(36)) / columns

        if (selected.isEmpty()) {
            val empty = TextView(this).apply {
                text = if (query.isEmpty()) "No launchable apps found" else "No apps match “$query”"
                setTextColor(muted)
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(30), dp(16), dp(30))
            }
            grid.addView(empty, GridLayout.LayoutParams().apply {
                width = resources.displayMetrics.widthPixels - dp(36)
                height = dp(130)
            })
            return
        }

        selected.forEach { info ->
            val pkg = info.activityInfo.packageName
            val nameText = info.loadLabel(pm).toString()
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                setPadding(dp(2), dp(7), dp(2), dp(5))
                isClickable = true
                isFocusable = true
                setOnClickListener { launch(pkg) }
                setOnLongClickListener { showAppMenu(pkg, nameText); true }
            }
            val iconFrame = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.WHITE, 17)
                elevation = dp(1).toFloat()
            }
            val icon = android.widget.ImageView(this).apply {
                setImageDrawable(info.loadIcon(pm))
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                setPadding(dp(5), dp(5), dp(5), dp(5))
            }
            iconFrame.addView(icon, LinearLayout.LayoutParams(dp(54), dp(54)))
            tile.addView(iconFrame, LinearLayout.LayoutParams(dp(60), dp(60)))

            val name = TextView(this).apply {
                text = nameText
                textSize = 10.5f
                setTextColor(ink)
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(5), 0, 0)
            }
            tile.addView(name, LinearLayout.LayoutParams(-1, dp(34)))
            grid.addView(tile, GridLayout.LayoutParams().apply {
                width = cellWidth
                height = dp(105)
                setMargins(0, 0, 0, dp(1))
            })
        }
    }

    private fun launch(pkg: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent != null) startActivity(launchIntent)
        else Toast.makeText(this, "App cannot be opened", Toast.LENGTH_SHORT).show()
    }

    private fun showAppMenu(pkg: String, label: String) {
        val isPinned = pkg in pinned()
        val actions = if (isPinned)
            arrayOf("Open", "Remove from favourites", "App info", "Uninstall")
        else
            arrayOf("Open", "Add to favourites", "App info", "Uninstall")
        android.app.AlertDialog.Builder(this)
            .setTitle(label)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> launch(pkg)
                    1 -> {
                        val set = pinned()
                        if (isPinned) set.remove(pkg) else set.add(pkg)
                        prefs.edit().putStringSet("pinned", set).apply()
                        Toast.makeText(this, if (isPinned) "Removed from favourites" else "Added to favourites", Toast.LENGTH_SHORT).show()
                    }
                    2 -> startActivity(Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$pkg")
                    ))
                    3 -> startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))
                }
            }.show()
    }
}
