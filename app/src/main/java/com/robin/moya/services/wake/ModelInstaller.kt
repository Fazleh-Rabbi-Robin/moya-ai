package com.robin.moya.services.wake

import android.content.Context
import android.content.res.AssetManager
import java.io.File

/** Copies the bundled offline speech model from the APK into private storage once. */
object ModelInstaller {
    private const val ASSET_DIR = "vosk-model"
    private const val MARKER = ".copied-1"

    fun ensure(context: Context): File {
        val dest = File(context.filesDir, ASSET_DIR)
        if (File(dest, MARKER).exists()) return dest
        val assets = context.assets
        if (assets.list(ASSET_DIR).isNullOrEmpty()) {
            throw IllegalStateException("Wake word model APK-তে নেই")
        }
        dest.deleteRecursively()
        copy(assets, ASSET_DIR, dest)
        File(dest, MARKER).createNewFile()
        return dest
    }

    private fun copy(assets: AssetManager, path: String, target: File) {
        val children = assets.list(path).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            assets.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
        } else {
            target.mkdirs()
            for (name in children) copy(assets, "$path/$name", File(target, name))
        }
    }
}
