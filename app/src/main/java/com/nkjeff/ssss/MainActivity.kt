package com.nkjeff.ssss

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread
import kotlin.math.abs

class MainActivity : Activity() {
    private data class AppItem(val name: String, val packages: List<String>, val initial: String)

    private val apps = listOf(
        AppItem("抖音", listOf("com.ss.android.ugc.aweme"), "D"),
        AppItem("快手", listOf("com.smile.gifmaker"), "K"),
        AppItem("淘宝", listOf("com.taobao.taobao"), "T"),
        AppItem("微信", listOf("com.tencent.mm"), "W"),
        AppItem("京东", listOf("com.jingdong.app.mall"), "J"),
        AppItem("美团", listOf("com.sankuai.meituan"), "M"),
        AppItem("Clash", listOf("com.github.kr328.clash", "com.github.metacubex.clash", "com.follow.clash"), "C"),
        AppItem("ChatGPT", listOf("com.openai.chatgpt"), "C"),
        AppItem("Via", listOf("mark.via"), "V"),
        AppItem("Brave", listOf("com.brave.browser"), "B")
    )

    private val digitInitial = mapOf(
        "0" to "L", "1" to "Y", "2" to "E", "3" to "S", "4" to "S",
        "5" to "W", "6" to "L", "7" to "Q", "8" to "B", "9" to "J"
    )

    private lateinit var appGrid: GridLayout
    private var selectedKey: String? = null
    private val requestCode = 701

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        buildScreen()
        Shizuku.addRequestPermissionResultListener(permissionListener)
        renderApps()
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(requestCode)
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { code, grantResult ->
        if (code == requestCode && grantResult == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Shizuku 已授权", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        appGrid = GridLayout(this).apply {
            columnCount = 2
            rowCount = 5
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
        }
        root.addView(appGrid, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.05f
        ))

        val keyboard = GridLayout(this).apply {
            columnCount = 6
            rowCount = 6
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
        }
        val keys = ('A'..'Z').map { it.toString() } + (0..9).map { it.toString() }
        keys.forEach { key ->
            val keyView = TextView(this).apply {
                text = key
                textSize = 19f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = rounded(Color.rgb(20, 20, 20), dp(7))
                setOnClickListener {
                    selectedKey = if (selectedKey == key) null else key
                    renderApps()
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                height = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            keyboard.addView(keyView, lp)
        }
        root.addView(keyboard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
    }

    private fun renderApps() {
        appGrid.removeAllViews()
        val visible = if (selectedKey == null) apps else {
            val initial = digitInitial[selectedKey!!] ?: selectedKey
            apps.filter { it.initial == initial }
        }
        visible.forEach { item ->
            val packageName = resolvePackage(item)
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(5), dp(5), dp(5))
                setBackgroundColor(Color.BLACK)
                isClickable = true
                isFocusable = true
            }

            val icon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                if (packageName != null) {
                    try {
                        setImageDrawable(packageManager.getApplicationIcon(packageName))
                    } catch (_: Exception) { }
                }
            }
            val label = TextView(this).apply {
                text = item.name
                textSize = 14f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, dp(3), 0, 0)
            }
            cell.addView(icon)
            cell.addView(label)
            cell.setOnClickListener { launchApp(item) }
            attachSwipe(cell, item)

            val lp = GridLayout.LayoutParams().apply {
                width = 0
                height = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            appGrid.addView(cell, lp)
        }
    }

    private fun resolvePackage(item: AppItem): String? {
        item.packages.firstOrNull { isInstalled(it) }?.let { return it }
        if (item.name == "Clash") {
            return try {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(0).firstOrNull {
                    packageManager.getApplicationLabel(it).toString().contains("clash", true)
                }?.packageName
            } catch (_: Exception) { null }
        }
        return null
    }

    private fun isInstalled(pkg: String): Boolean = try {
        packageManager.getApplicationInfo(pkg, 0)
        true
    } catch (_: Exception) { false }

    private fun launchApp(item: AppItem) {
        val pkg = resolvePackage(item)
        if (pkg == null) {
            Toast.makeText(this, item.name + " 未安装", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) startActivity(intent)
    }

    private fun attachSwipe(view: View, item: AppItem) {
        var downX = 0f
        var downY = 0f
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    false
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (abs(dx) > dp(55) && abs(dx) > abs(dy)) {
                        disableApp(item)
                        true
                    } else false
                }
                else -> false
            }
        }
    }

    private fun disableApp(item: AppItem) {
        val pkg = resolvePackage(item)
        if (pkg == null) {
            Toast.makeText(this, item.name + " 未安装", Toast.LENGTH_SHORT).show()
            return
        }
        if (!Shizuku.pingBinder()) {
            Toast.makeText(this, "请先启动 Shizuku", Toast.LENGTH_SHORT).show()
            return
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(requestCode)
            return
        }
        thread {
            val message = try {
                val process = Shizuku.newProcess(arrayOf("pm", "disable-user", "--user", "0", pkg), null, null)
                val code = process.waitFor()
                if (code == 0) item.name + " 已停用" else item.name + " 停用失败"
            } catch (_: Exception) {
                item.name + " 停用失败"
            }
            runOnUiThread {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
