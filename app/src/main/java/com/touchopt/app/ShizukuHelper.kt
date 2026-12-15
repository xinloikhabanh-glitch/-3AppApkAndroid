package com.touchopt.app

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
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
 *
 * IMPORTANT: Shizuku's binder can appear, die and reappear independently of
 * this app's lifecycle — e.g. the user restarts Shizuku, or grants/revokes
 * the permission from the Shizuku Manager app itself while this app sits in
 * the background. A status checked only once in onCreate() goes stale the
 * moment that happens, which is exactly what makes an app wrongly keep
 * showing "no permission" after the user granted it elsewhere. To avoid
 * that, this object also listens for Shizuku's own binder-received /
 * binder-dead events and calls [onStateChanged] whenever they fire, so the
 * UI can re-check and redraw itself reactively instead of only once.
 */
object ShizukuHelper {

    private const val REQUEST_CODE = 1001
    private var userService: IUserService? = null
    private var pendingPermissionCallback: ((granted: Boolean) -> Unit)? = null
    private var initialized = false

    /** Set by the UI; called whenever Shizuku's binder state or our
     *  permission/bind state might have changed, so the caller can
     *  re-run its own status check and redraw. */
    var onStateChanged: (() -> Unit)? = null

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
            onStateChanged?.invoke()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            userService = null
            onStateChanged?.invoke()
        }
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            if (granted) bindUserService()
            pendingPermissionCallback?.invoke(granted)
            pendingPermissionCallback = null
            onStateChanged?.invoke()
        }
    }

    // Fires when Shizuku's binder becomes available — covers both "Shizuku
    // just started" and "we were launched while it was already running"
    // (Sticky delivers immediately in the latter case).
    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        if (hasPermission()) bindUserService()
        onStateChanged?.invoke()
    }

    // Fires when Shizuku stops/crashes — our bound service dies with it,
    // so drop the stale reference and let the UI know.
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        onStateChanged?.invoke()
    }

    /** Call once (e.g. in Application.onCreate or the first Activity's
     *  onCreate) — registers all the listeners above. Safe to call more
     *  than once; it no-ops after the first time. */
    fun init() {
        if (initialized) return
        initialized = true
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
    }

    fun isShizukuAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (e: Throwable) {
        false
    }

    fun hasPermission(): Boolean {
        if (!isShizukuAvailable()) return false
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Throwable) {
            false
        }
    }

    /** True once hasPermission() is true AND the UserService binder is
     *  actually connected — the two can briefly disagree right after a
     *  grant, while bindUserService() is still in flight. */
    fun isReady(): Boolean = hasPermission() && userService != null

    /** Call from onResume()/whenever the screen becomes visible again, in
     *  case permission was granted/revoked from the Shizuku Manager app
     *  while this app was in the background. Re-binds if needed. */
    fun ensureBound() {
        if (hasPermission()) bindUserService()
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
            ?: return "Shizuku chưa bind xong hoặc chưa có quyền — thử bấm \"Cấp quyền Shizuku\" lại."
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
