package dev.phantomwatch.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

internal fun avatarNames(context: Context): List<String> =
    context.assets.list("avatars").orEmpty()
        .filter { it.endsWith(".png") && it != "anonymous.png" }
        .map { it.removeSuffix(".png") }
        .sorted()

// saved once per key, comment sheet decodes every row otherwise
private val avatarCache = ConcurrentHashMap<String, ImageBitmap>()

internal fun avatarBitmap(context: Context, name: String): ImageBitmap? {
    avatarCache[name]?.let { return it }
    val b = runCatching {
        context.assets.open("avatars/$name.png").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
    }.getOrNull() ?: return null
    avatarCache[name] = b
    return b
}

internal fun avatarFor(uid: String, names: List<String>): String? =
    names.takeIf { it.isNotEmpty() }?.get(java.lang.Math.floorMod(uid.hashCode(), names.size))
