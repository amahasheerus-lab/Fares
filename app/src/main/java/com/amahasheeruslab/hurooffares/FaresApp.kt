package com.amahasheeruslab.hurooffares

import android.app.Application
import android.content.Context
import com.amahasheeruslab.hurooffares.audio.LocalSpeaker
import com.amahasheeruslab.hurooffares.audio.Speaker

class FaresApp : Application() {
    companion object {
        /** يُستبدل في اختبارات الواجهة بمتحدث صامت يسجّل الطلبات. */
        var speakerFactory: (Context) -> Speaker = { LocalSpeaker(it) }
    }
}
