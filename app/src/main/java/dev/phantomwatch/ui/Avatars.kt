package dev.phantomwatch.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

internal fun avatarNames(context: Context): List<String> =
    context.assets.list("avatars").orEmpty()
        .filter { it.endsWith(".png") && it != "anonymous.png" }
        .map { it.removeSuffix(".png") }
        .sorted()

internal fun avatarBitmap(context: Context, name: String): ImageBitmap? = runCatching {
    context.assets.open("avatars/$name.png").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
}.getOrNull()

internal fun avatarFor(uid: String, names: List<String>): String? =
    names.takeIf { it.isNotEmpty() }?.get(java.lang.Math.floorMod(uid.hashCode(), names.size))
