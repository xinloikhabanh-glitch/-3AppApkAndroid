package com.touchopt.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvOutput: TextView

    private val notificationPermissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(this, "Không có quyền thông báo — app vẫn chạy, chỉ là không báo kết quả qua notification.", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvOutput = findViewById(R.id.tvOutput)

        createNotificationChannel()
        ShizukuHelper.init()
        // Whenever Shizuku's own binder appears/dies, or a permission
        // request result comes back, re-check and redraw — this is what
        // was missing before: without it, the status text only ever
        // reflected whatever was true at onCreate() time, so granting
        // permission from the Shizuku Manager app (or Shizuku restarting)
        // while this screen sat in the background left it showing stale
        // "no permission" text even though the grant had gone through.
        ShizukuHelper.onStateChanged = { runOnUiThread { refreshStatus() } }

        askNotificationPermissionIfNeeded()
        refreshStatus()

        findViewById<Button>(R.id.btnRequestPermission).setOnClickListener {
            ShizukuHelper.requestPermission { granted ->
                runOnUiThread {
                    refreshStatus()
                    val msg = if (granted) "Shizuku đã cấp quyền." else "Bị từ chối hoặc Shizuku chưa chạy."
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }

        findViewById<Button>(R.id.btnOpenShizukuManager).setOnClickListener {
            openShizukuManager()
        }

        findViewById<Button>(R.id.btnQuickOptimize).setOnClickListener {
            runCommand("Tối ưu nhanh (tất cả)", OptimizeCommands.quickOptimizeAll())
        }
        findViewById<Button>(R.id.btnDisableAnim).setOnClickListener {
            runCommand("Tắt animation", OptimizeCommands.disableAnimations())
        }
        findViewById<Button>(R.id.btnRestoreAnim).setOnClickListener {
            runCommand("Khôi phục animation", OptimizeCommands.restoreAnimations())
        }
        findViewById<Button>(R.id.btnResetAll).setOnClickListener {
            runCommand("Khôi phục tất cả về mặc định", OptimizeCommands.resetAllToDefault())
        }
        findViewById<Button>(R.id.btnMaxPointerSpeed).setOnClickListener {
            runCommand("Tăng tốc độ con trỏ", OptimizeCommands.setPointerSpeed(7))
        }
        findViewById<Button>(R.id.btnShortLongPress).setOnClickListener {
            runCommand("Giảm long-press timeout", OptimizeCommands.setLongPressTimeout(200))
        }
        findViewById<Button>(R.id.btnTrimCache).setOnClickListener {
            runCommand("Dọn cache hệ thống", OptimizeCommands.trimAllCaches())
        }
        findViewById<Button>(R.id.btnKillBg).setOnClickListener {
            runCommand("Kill app nền", OptimizeCommands.killBackgroundApps())
        }
        findViewById<Button>(R.id.btnReadState).setOnClickListener {
            runCommand("Trạng thái hiện tại", OptimizeCommands.readCurrentState())
        }
        findViewById<Button>(R.id.btnReadMemory).setOnClickListener {
            runCommand("RAM trống", OptimizeCommands.readMemoryInfo())
        }
        findViewById<Button>(R.id.btnCountBg).setOnClickListener {
            runCommand("Số tiến trình nền", OptimizeCommands.countBackgroundProcesses())
        }
    }

    override fun onResume() {
        super.onResume()
        // The user may have just come back from the Shizuku Manager app
        // after granting/revoking permission there — re-check now rather
        // than waiting for a listener callback that may not fire for
        // every case (e.g. the permission was already granted before this
        // Activity even started listening).
        ShizukuHelper.ensureBound()
        refreshStatus()
    }

    private fun refreshStatus() {
        tvStatus.text = when {
            !ShizukuHelper.isShizukuAvailable() -> "⚠️ Shizuku chưa chạy. Mở app Shizuku, bấm Start, rồi quay lại đây."
            !ShizukuHelper.hasPermission() -> "Shizuku đang chạy — bấm \"Cấp quyền Shizuku\" bên dưới."
            !ShizukuHelper.isReady() -> "Đã có quyền — đang kết nối dịch vụ, chờ 1-2 giây..."
            else -> "✅ Đã có quyền Shizuku. Sẵn sàng tối ưu."
        }
    }

    private fun openShizukuManager() {
        val intent = packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "Chưa cài Shizuku — cài từ Play Store hoặc GitHub (RikkaApps/Shizuku) trước.", Toast.LENGTH_LONG).show()
        }
    }

    /** Runs [command] on a background thread (binder calls shouldn't block UI),
     *  shows the result, and fires a confirmation notification. */
    private fun runCommand(label: String, command: String) {
        if (!ShizukuHelper.hasPermission()) {
            Toast.makeText(this, "Chưa có quyền Shizuku — bấm nút cấp quyền trước.", Toast.LENGTH_SHORT).show()
            return
        }
        tvOutput.text = "Đang chạy: $label ..."
        Thread {
            val result = ShizukuHelper.exec(command)
            runOnUiThread {
                tvOutput.text = "[$label]\n$result"
                notifyResult(label, result)
            }
        }.start()
    }

    private fun askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Kết quả tối ưu",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notifyResult(label: String, result: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return // no permission, skip silently — UI already shows the result
        }
        val short = result.take(120)
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("Đã chạy: $label")
            .setContentText(short)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(NOTIF_ID, notification)
    }

    override fun onDestroy() {
        ShizukuHelper.onStateChanged = null
        ShizukuHelper.unbind(this)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "touch_optimizer_results"
        private const val NOTIF_ID = 2001
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }
}
