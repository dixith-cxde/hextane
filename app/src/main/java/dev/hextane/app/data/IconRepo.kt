package dev.hextane.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File

/**
 * App icons, best first:
 * 1. the installed app's own icon from Android,
 * 2. an icon saved earlier (from the source, or read out of a downloaded APK),
 * 3. nothing yet: [fetchRemote] looks in the repository (fastlane metadata, launcher mipmaps,
 *    F-Droid's icon) once, and remembers a miss for a week.
 */
object IconRepo {
    private val memory = LruCache<String, ImageBitmap>(80)
    private val _version = MutableStateFlow(0)
    /** Bumped when a new icon is saved, so screens load it. */
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun dir(context: Context) = File(context.filesDir, "icons").apply { mkdirs() }
    private fun fileFor(context: Context, id: String) = File(dir(context), "${id.hashCode().toUInt()}.png")
    private fun missFile(context: Context, id: String) = File(dir(context), "${id.hashCode().toUInt()}.miss")

    suspend fun load(context: Context, app: TrackedApp, installed: Boolean): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = if (installed) "pkg:${app.packageName}" else "app:${app.id}"
        memory.get(key)?.let { return@withContext it }
        val bmp = when {
            installed && app.packageName != null -> runCatching {
                context.packageManager.getApplicationIcon(app.packageName).toBitmap(192)
            }.getOrNull()
            else -> null
        } ?: fileFor(context, app.id).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        bmp?.asImageBitmap()?.also { memory.put(key, it) }
    }

    /** Looks for an icon on the app's source if none is saved yet. */
    suspend fun fetchRemote(context: Context, app: TrackedApp) {
        val target = fileFor(context, app.id)
        if (target.exists()) return
        val miss = missFile(context, app.id)
        if (miss.exists() && System.currentTimeMillis() - miss.lastModified() < 7L * 24 * 3600 * 1000) return
        for (url in Sources.iconCandidates(app)) {
            val bytes = Http.bytes(url) ?: continue
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
            if (bmp.width < 32) continue
            save(context, app.id, bmp)
            miss.delete()
            return
        }
        miss.writeText("")
    }

    /** Saves an icon (e.g. read from a downloaded APK) for this app. */
    fun save(context: Context, id: String, bitmap: Bitmap) {
        runCatching {
            val scaled = if (bitmap.width > 256) Bitmap.createScaledBitmap(bitmap, 256, 256 * bitmap.height / bitmap.width, true) else bitmap
            fileFor(context, id).outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            memory.remove("app:$id")
            _version.update { it + 1 }
        }
    }

    fun forget(context: Context, id: String) {
        fileFor(context, id).delete(); missFile(context, id).delete(); memory.remove("app:$id")
    }

    /** The installed icon changed (installed, updated, removed). */
    fun invalidatePackages() {
        memory.snapshot().keys.filter { it.startsWith("pkg:") }.forEach { memory.remove(it) }
        _version.update { it + 1 }
    }

    fun Drawable.toBitmap(size: Int): Bitmap {
        if (this is BitmapDrawable && bitmap != null) return bitmap
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, size, size)
        draw(canvas)
        return bmp
    }
}
