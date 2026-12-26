package com.amahasheeruslab.hurooffares

import com.amahasheeruslab.hurooffares.audio.Fx
import com.amahasheeruslab.hurooffares.audio.Speaker

class FakeSpeaker : Speaker {
    val said = ArrayList<List<String>>()
    var hushed = 0
    override fun say(vararg keys: String) {
        said += keys.toList()
    }

    override fun hush() {
        hushed++
    }

    override fun effect(fx: Fx) = Unit
    override fun volumes(voice: Float, effects: Float) = Unit
    override fun release() = Unit
}
