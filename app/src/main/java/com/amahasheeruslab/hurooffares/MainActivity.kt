package com.amahasheeruslab.hurooffares

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.amahasheeruslab.hurooffares.ui.FaresUi

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.light(clear, clear), SystemBarStyle.light(clear, clear))
        super.onCreate(savedInstanceState)
        setContent { FaresUi(model) }
    }

    /** مكالمة أو خروج: يتوقف الصوت فورًا. */
    override fun onStop() {
        model.speaker.hush()
        super.onStop()
    }
}
