package com.amahasheeruslab.hurooffares

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.Catalog
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RuntimeEnvironment

/** لقطات من الواجهة الفعلية ببيانات مصطنعة، على أربعة قياسات. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreensTest(private val device: String, qualifiers: String) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices() = listOf(
            arrayOf("phone", "ar-w411dp-h891dp-xhdpi"),
            arrayOf("phone-small", "ar-w360dp-h640dp-xhdpi"),
            arrayOf("phone-land", "ar-w891dp-h411dp-land-xhdpi"),
            arrayOf("tablet-land", "ar-w1280dp-h800dp-land-hdpi"),
        )
    }

    init {
        RuntimeEnvironment.setQualifiers(qualifiers)
        FaresApp.speakerFactory = { FakeSpeaker() }
    }

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    private val model get() = ViewModelProvider(rule.activity)[AppModel::class.java]
    private val ba = Catalog["ba"]

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device-$name.png")
    }

    private fun show(s: Screen) {
        rule.runOnUiThread {
            model.rested()
            model.open(Screen.Home)
            if (s != Screen.Home) model.open(s)
        }
        rule.waitForIdle()
    }

    private fun stage(label: String) = rule.onAllNodesWithContentDescription(label)[0].performClick()

    @Test
    fun tour() {
        shot("01-home")
        show(Screen.Lesson("ba"))
        shot("02-ba-start")
        rule.trace(ba, to = 0.55f)
        shot("03-ba-half")
        rule.trace(ba, from = 0.52f)
        shot("04-ba-dot")
        rule.mainClock.autoAdvance = false
        ba.tracks.dots[0].let { rule.dot(ba, it.center) }
        rule.mainClock.advanceTimeBy(1100)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device-05-ba-swim.png")
        rule.mainClock.autoAdvance = true
        shot("06-ba-done")
        stage("أين الحرف؟")
        shot("07-find")
        rule.onNodeWithContentDescription("حرف الباء").performClick()
        shot("08-found")
        stage("نضع النقاط")
        shot("09-dots")
        stage("نسمع")
        shot("10-sounds")
        stage("دليل أخف")
        shot("11-light")
        show(Screen.Name)
        for (n in listOf("فاء", "ألف")) rule.onNodeWithContentDescription("بطاقة $n").performClick()
        shot("12-name")
        for (n in listOf("راء", "سين")) rule.onNodeWithContentDescription("بطاقة $n").performClick()
        shot("13-name-done")
        rule.runOnUiThread {
            for ((id, a, helped) in listOf(
                Triple("ta", Activity.TRACE, true), Triple("ta", Activity.RECOGNIZE, true), Triple("ta", Activity.RECOGNIZE, true),
                Triple("alif", Activity.TRACE, false), Triple("sin", Activity.FREE, false), Triple("ra", Activity.TRACE, false),
            )) model.record(model.issueToken(), id, a, helped)
        }
        show(Screen.Library)
        shot("14-library")
        show(Screen.Adults)
        shot("15-adults")
        show(Screen.Privacy)
        shot("16-privacy")
    }

    @Test
    fun letters() {
        if (device != "phone") return
        for (l in Catalog.letters) {
            show(Screen.Lesson(l.id))
            shot("letter-${l.id}-a")
            rule.writeLetter(l)
            shot("letter-${l.id}-b")
        }
    }
}
