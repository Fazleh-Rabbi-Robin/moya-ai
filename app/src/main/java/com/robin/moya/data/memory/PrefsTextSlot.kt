package com.robin.moya.data.memory

import android.content.Context
import com.robin.moya.domain.interfaces.TextSlot

class PrefsTextSlot(context: Context, private val key: String) : TextSlot {
    private val prefs = context.applicationContext.getSharedPreferences("moya_memory", Context.MODE_PRIVATE)
    override fun read(): String = prefs.getString(key, "").orEmpty()
    override fun write(value: String) = prefs.edit().putString(key, value).apply()
}
