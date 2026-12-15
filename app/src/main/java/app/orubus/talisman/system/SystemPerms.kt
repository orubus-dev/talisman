package app.orubus.talisman.system

import android.content.ComponentName
import android.content.Context
import app.orubus.talisman.shell.IShellService
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider

/**
 * System-level permissions bridge. Path: user starts Shizuku via wireless
 * debugging (developer options), Talisman binds its shell user service and
 * grants itself the special permissions that normally need ADB.
 */
object SystemPerms {

    private const val SERVICE_CLASS = "app.orubus.talisman.shell.ShellService"

    fun shizukuAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Throwable) {
        false
    }

    fun hasPermission(): Boolean = try {
        Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }

    fun requestPermission(onResult: (Boolean) -> Unit) {
        try {
            if (Shizuku.isPreR() && Shizuku.checkSelfPermission() ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                onResult(true); return
            }
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                onResult(false); return
            }
            Shizuku.requestPermission(REQUEST_CODE)
        } catch (_: Throwable) {
            onResult(false)
        }
    }

    /** Grants the special permissions that harden Talisman's survival. */
    fun grantAll(context: Context, onLine: (String) -> Unit, onDone: (Boolean) -> Unit) {
        if (!shizukuAvailable()) { onDone(false); return }
        val pkg = context.packageName
        val cmds = listOf(
            "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS",
            "pm grant $pkg android.permission.PACKAGE_USAGE_STATS",
            "appops set $pkg android:get_usage_stats allow",
            "appops set $pkg SYSTEM_ALERT_WINDOW allow"
        )

        val args = Shizuku.UserServiceArgs(ComponentName(context, SERVICE_CLASS))
            .daemonize(false)
            .version(1)

        try {
            Shizuku.bindUserService(args, object : Shizuku.OnUserServiceConnection {
                private var service: IShellService? = null

                override fun onServiceConnected(
                    componentName: ComponentName?,
                    binder: android.os.IBinder?
                ) {
                    service = IShellService.Stub.asInterface(binder)
                    Thread {
                        var ok = true
                        for (cmd in cmds) {
                            val line = try {
                                service?.exec(cmd) ?: "error: no service"
                            } catch (t: Throwable) {
                                ok = false; "error: ${t.message}"
                            }
                            onLine("$cmd -> $line")
                            if (line.startsWith("error")) ok = false
                        }
                        try { service?.exit() } catch (_: Throwable) { }
                        onDone(ok)
                    }.start()
                }

                override fun onServiceDisconnected(componentName: ComponentName?) {
                    service = null
                }
            })
        } catch (t: Throwable) {
            onLine("error: ${t.message}")
            onDone(false)
        }
    }

    private const val REQUEST_CODE = 9001
}
