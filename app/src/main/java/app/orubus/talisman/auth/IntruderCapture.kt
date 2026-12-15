package app.orubus.talisman.auth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.security.KeyStore
import java.util.concurrent.Executor
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Silent front-camera capture when someone fails the unlock too many times.
 * JPEGs are encrypted with a Keystore AES-GCM key before hitting disk and
 * are only decrypted in memory for viewing. No preview is ever shown.
 */
object IntruderCapture {

    private const val KEY_ALIAS = "talisman_intruder_key"
    private const val GCM_TAG_BITS = 128

    fun capture(
        owner: LifecycleOwner,
        context: Context,
        lockedPkg: String,
        mainExecutor: Executor,
        onDone: (Boolean) -> Unit
    ) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) { onDone(false); return }

        try {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                try {
                    val provider = future.get()
                    val imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    provider.unbindAll()
                    provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, imageCapture)

                    val dir = File(context.filesDir, "intruders").apply { mkdirs() }
                    val plain = File(dir, "tmp_${System.currentTimeMillis()}.jpg")
                    imageCapture.takePicture(
                        ImageCapture.OutputFileOptions.Builder(plain).build(),
                        mainExecutor,
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(res: ImageCapture.OutputFileResults) {
                                val encName = encryptToKeystoreFile(context, plain)
                                provider.unbindAll()
                                if (encName != null) {
                                    SecretStore.addIntruderRecord(context, encName, lockedPkg)
                                    onDone(true)
                                } else onDone(false)
                            }
                            override fun onError(exc: ImageCaptureException) {
                                provider.unbindAll()
                                plain.delete()
                                onDone(false)
                            }
                        }
                    )
                } catch (_: Exception) { onDone(false) }
            }, mainExecutor)
        } catch (_: Exception) { onDone(false) }
    }

    /** Decrypts an intruder JPEG into memory only. */
    fun decryptToBitmap(context: Context, fileName: String): Bitmap? = try {
        val enc = File(context.filesDir, "intruders/$fileName")
        if (!enc.exists()) null
        else {
            val all = enc.readBytes()
            val iv = all.copyOfRange(0, 12)
            val data = all.copyOfRange(12, all.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, loadKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            BitmapFactory.decodeByteArray(cipher.doFinal(data), 0, data.size)
        }
    } catch (_: Exception) { null }

    private fun encryptToKeystoreFile(context: Context, plain: File): String? = try {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, loadKey())
        val iv = cipher.iv
        val out = plain.readBytes().let { iv + cipher.doFinal(it) }
        val name = "intruder_${System.currentTimeMillis()}.enc"
        File(context.filesDir, "intruders/$name").writeBytes(out)
        plain.delete()
        name
    } catch (_: Exception) { null }

    private fun loadKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }
}
