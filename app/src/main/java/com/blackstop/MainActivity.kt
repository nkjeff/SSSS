package com.blackstop

import android.app.Activity
import android.content.Intent
import android.content.ComponentName
import android.content.ServiceConnection
import android.os.IBinder
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private data class AppItem(val title: String, val initial: Char, val packages: List<String>)

    private val apps = listOf(
        AppItem("抖音", 'D', listOf("com.ss.android.ugc.aweme")),
        AppItem("快手", 'K', listOf("com.smile.gifmaker", "com.kuaishou.nebula")),
        AppItem("淘宝", 'T', listOf("com.taobao.taobao")),
        AppItem("微信", 'W', listOf("com.tencent.mm")),
        AppItem("京东", 'J', listOf("com.jingdong.app.mall")),
        AppItem("美团", 'M', listOf("com.sankuai.meituan")),
        AppItem("Clash", 'C', listOf("com.github.kr328.clash", "com.github.metacubex.clash.meta", "com.follow.clash")),
        AppItem("ChatGPT", 'C', listOf("com.openai.chatgpt")),
        AppItem("Via", 'V', listOf("mark.via.gp")),
        AppItem("Brave", 'B', listOf("com.brave.browser"))
    )

    private lateinit var appRow: LinearLayout
    private var stopService: IStopService? = null
    private var pendingStopPackage: String? = null
    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(this, StopService::class.java))
            .daemon(false)
            .processNameSuffix("stop")
            .debuggable(true)
            .version(1)
    }
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            stopService = IStopService.Stub.asInterface(service)
            pendingStopPackage?.let { pkg ->
                runCatching { stopService?.stopPackage(pkg) }
                pendingStopPackage = null
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            stopService = null
        }
    }
    private var serviceBound = false
    private val permissionRequestCode = 7301
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == permissionRequestCode && grantResult == PackageManager.PERMISSION_GRANTED) bindStopService()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        Shizuku.addRequestPermissionResultListener(permissionListener)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(8), dp(14), dp(8), dp(10))
        }

        val scroller = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.BLACK)
        }
        appRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scroller.addView(appRow)
        root.addView(scroller, LinearLayout.LayoutParams(-1, dp(74)))

        val keyboard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val keys = "QWERTYUIOPASDFGHJKLZXCVBNM0123456789"
        val rows = listOf(keys.substring(0, 10), keys.substring(10, 19), keys.substring(19, 26), keys.substring(26))
        rows.forEach { rowText ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            rowText.forEach { key ->
                val keyView = TextView(this).apply {
                    text = key.toString()
                    textSize = 17f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    setBackgroundColor(Color.BLACK)
                    setOnClickListener { showAppsFor(key) }
                }
                row.addView(keyView, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                })
            }
            keyboard.addView(row, LinearLayout.LayoutParams(-1, dp(52)))
        }
        root.addView(keyboard, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        showAppsFor(null)
        if (Shizuku.pingBinder()) {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) bindStopService()
            else Shizuku.requestPermission(permissionRequestCode)
        }
    }

    private fun showAppsFor(key: Char?) {
        appRow.removeAllViews()
        apps.filter { key == null || it.initial == key || (key in '0'..'9' && digitInitial(key) == it.initial) }
            .forEach { item ->
                val view = TextView(this).apply {
                    text = item.title
                    textSize = 15f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    setPadding(dp(12), 0, dp(12), 0)
                    setBackgroundColor(Color.BLACK)
                    setOnClickListener { launchApp(item) }
                    setOnTouchListener(makeSwipeListener(item))
                }
                appRow.addView(view, LinearLayout.LayoutParams(-2, dp(62)).apply {
                    setMargins(dp(3), 0, dp(3), 0)
                })
            }
    }

    private fun digitInitial(digit: Char): Char = when (digit) {
        '0' -> 'L' // ling
        '1' -> 'Y' // yi
        '2' -> 'E' // er
        '3', '4' -> 'S' // san, si
        '5' -> 'W' // wu
        '6' -> 'L' // liu
        '7' -> 'Q' // qi
        '8' -> 'B' // ba
        '9' -> 'J' // jiu
        else -> digit
    }

    private fun launchApp(item: AppItem) {
        val installed = installedThirdPartyApps()
        val pkg = item.packages.firstOrNull { installed.contains(it) }
            ?: installed.firstOrNull { packageName ->
                runCatching {
                    val label = packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
                    label.equals(item.title, ignoreCase = true)
                }.getOrDefault(false)
            } ?: return
        packageManager.getLaunchIntentForPackage(pkg)?.let { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
    }

    private fun makeSwipeListener(item: AppItem): View.OnTouchListener {
        var downX = 0f
        var downY = 0f
        var swiped = false
        val threshold = ViewConfiguration.get(this).scaledTouchSlop * 2
        return View.OnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    swiped = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (kotlin.math.abs(dx) > threshold && kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                        swiped = true
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.x - downX
                    if (swiped && kotlin.math.abs(dx) > threshold) stopApp(item)
                    else view.performClick()
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> true
            }
        }
    }

    private fun installedThirdPartyApps(): Set<String> =
        packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { it.packageName }
            .toSet()

    private fun stopApp(item: AppItem) {
        if (!Shizuku.pingBinder()) return
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(permissionRequestCode)
            return
        }
        val installed = installedThirdPartyApps()
        val pkg = item.packages.firstOrNull { installed.contains(it) }
            ?: installed.firstOrNull { packageName ->
                runCatching {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
                        .equals(item.title, ignoreCase = true)
                }.getOrDefault(false)
            } ?: return
        if (stopService == null) {
            pendingStopPackage = pkg
            bindStopService()
            return
        }
        runCatching { stopService?.stopPackage(pkg) }
    }

    private fun bindStopService() {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED || serviceBound) return
        runCatching {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
            serviceBound = true
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        if (serviceBound) runCatching { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true) }
        serviceBound = false
        stopService = null
        super.onDestroy()
    }
}
