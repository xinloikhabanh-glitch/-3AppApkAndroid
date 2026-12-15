package com.touchopt.app

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import rikka.shizuku.Shizuku

/**
 * Thin wrapper around the Shizuku API: checks whether Shizuku is
 * installed/running, asks the user for permission once, and binds the
 * [UserService] that actually runs shell commands.
 *
 * Shizuku itself must already be running on the device (either via the
 * Shizuku app's "wireless debugging" pairing flow on Android 11+, or via
 * `adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh`
 * on older setups, or Shizuku's native root mode if the device is rooted).
 * This app does not install or start Shizuku — that's the user's one-time
 * setup step, same as it is for Brevent-style apps.
 */
object ShizukuHelper {

    private const val REQUEST_CODE = 1001
    private var userService: IUserService? = null
    private var pendingPermissionCallback: ((granted: Boolean) -> Unit)? = null

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName("com.touchopt.app", UserService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("service")
        .debuggable(false)
        .version(1)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            userService = IUserService.Stub.asInterface(binder)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            userService = null
        }
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE) {
            val granted = grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (granted) bindUserService()
            pendingPermissionCallback?.invoke(granted)
            pendingPermissionCallback = null
        }
    }

    fun init() {
        Shizuku.addRequestPermissionResultListener(permissionListener)
    }

    fun isShizukuAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (e: Throwable) {
        false
    }

    fun hasPermission(): Boolean {
        if (!isShizukuAvailable()) return false
        return Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    /** Requests the Shizuku permission dialog. Result arrives via [onResult]. */
    fun requestPermission(onResult: (granted: Boolean) -> Unit) {
        if (!isShizukuAvailable()) {
            onResult(false)
            return
        }
        if (hasPermission()) {
            bindUserService()
            onResult(true)
            return
        }
        pendingPermissionCallback = onResult
        Shizuku.requestPermission(REQUEST_CODE)
    }

    private fun bindUserService() {
        if (userService != null) return
        Shizuku.bindUserService(userServiceArgs, serviceConnection)
    }

    /** Runs [command] as the Shizuku (adb-shell) user. Returns command output. */
    fun exec(command: String): String {
        val service = userService
            ?: return "Shizuku chưa bind xong, thử lại sau 1 giây."
        return try {
            service.execCommand(command)
        } catch (e: Exception) {
            "LỖI khi gọi UserService: ${e.message}"
        }
    }

    fun unbind(context: Context) {
        try {
            Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
        } catch (_: Throwable) {
        }
    }
}
