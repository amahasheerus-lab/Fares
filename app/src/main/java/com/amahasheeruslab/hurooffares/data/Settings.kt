package com.amahasheeruslab.hurooffares.data

import android.content.Context
import androidx.core.content.edit
import com.amahasheeruslab.hurooffares.engine.ParentPin

data class Prefs(val voice: Float = 1f, val effects: Float = 0.6f, val calmMotion: Boolean = false)

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load() = Prefs(
        voice = sp.getFloat("voice", 1f),
        effects = sp.getFloat("effects", 0.6f),
        calmMotion = sp.getBoolean("calm", false),
    )

    fun save(p: Prefs) = sp.edit {
        putFloat("voice", p.voice)
        putFloat("effects", p.effects)
        putBoolean("calm", p.calmMotion)
    }

    var pin: ParentPin?
        get() = ParentPin.decode(sp.getString("pin", null))
        // حفظ فوري: لا تضيع محاولة خاطئة عند إغلاق التطبيق مباشرة.
        set(value) = sp.edit(commit = true) { if (value == null) remove("pin") else putString("pin", value.encode()) }
}
