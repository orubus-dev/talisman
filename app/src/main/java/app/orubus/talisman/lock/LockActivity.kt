package app.orubus.talisman.lock

import android.graphics.Bitmap
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import app.orubus.talisman.auth.BiometricGate
import app.orubus.talisman.data.LockLook
import app.orubus.talisman.data.LockedAppsStore
import app.orubus.talisman.ui.GlassBackdrop
import app.orubus.talisman.ui.GlassPanel
import app.orubus.talisman.ui.GlassTheme
import app.orubus.talisman.ui.LockLookEditor
import app.orubus.talisman.ui.LockScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Drawn over the protected app. Background = LIVE blurred screen feed
 * (accessibility capture through the native glass engine) when available,
 * static glass backdrop otherwise. FLAG_SECURE blocks screenshots of the
 * pad. Back exits the app entirely: the guarded app never stays unlocked.
 * Long-press opens the look editor.
 */
class LockActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val pkg = AppLockController.pendingLock.value ?: ""

        setContent {
            GlassTheme {
                var settings by remember { mutableStateOf(app.orubus.talisman.data.LockSettings()) }
                var look by remember { mutableStateOf(LockLook()) }
                var liveFrame by remember { mutableStateOf<Bitmap?>(null) }
                var editing by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    settings = LockedAppsStore.settingsFlow(this@LockActivity).first()
                    look = LockedAppsStore.lookFlow(this@LockActivity).first()
                    LiveBlurProvider.blurRadius = look.blur
                }
                LaunchedEffect(look.blur) {
                    LiveBlurProvider.blurRadius = look.blur
                }
                LiveBlurProvider.frame
                    .onEach { liveFrame = it }
                    .launchIn(lifecycleScope)

                Box(Modifier.fillMaxSize()) {
                    val bmp = liveFrame
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // style scrim over the live glass
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    when (look.style) {
                                        "clear" -> Color.Black.copy(alpha = 0.10f)
                                        "ink" -> Color.Black.copy(alpha = 0.55f)
                                        else -> Color.Black.copy(alpha = 0.25f)
                                    }
                                )
                        )
                    } else {
                        GlassBackdrop()
                    }

                    LockScreen(
                        lockedPkg = pkg,
                        showBiometrics = settings.biometricsEnabled &&
                                BiometricGate.canAuthenticate(this@LockActivity) ==
                                BiometricManager.BIOMETRIC_SUCCESS,
                        shufflePad = settings.shufflePad,
                        intruderEnabled = settings.intruderSelfie,
                        intruderThreshold = settings.intruderThreshold,
                        look = look,
                        onEditLook = { editing = true },
                        onUnlocked = {
                            AppLockController.markUnlocked(pkg)
                            finish()
                        },
                        onCancel = {
                            // "Cancel" = leave: the guarded app stays locked.
                            AppLockController.backPressed(pkg)
                            finish()
                        }
                    )

                    if (editing) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f))
                        )
                        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
                            GlassPanel(
                                corner = 26.dp,
                                strong = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                LockLookEditor(
                                    look = look,
                                    onChange = { next ->
                                        look = next
                                        LiveBlurProvider.blurRadius = next.blur
                                        lifecycleScope.launch {
                                            LockedAppsStore.setLook(this@LockActivity, next)
                                        }
                                    },
                                    onDone = { editing = false }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Back directly exits the app: home screen, guarded app stays locked.
        AppLockController.backPressed(pkg = AppLockController.pendingLock.value ?: "")
        try {
            startActivity(
                android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_HOME)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) { }
        super.onBackPressed()
    }

    override fun onDestroy() {
        LiveBlurProvider.stopStreaming()
        super.onDestroy()
    }
}
