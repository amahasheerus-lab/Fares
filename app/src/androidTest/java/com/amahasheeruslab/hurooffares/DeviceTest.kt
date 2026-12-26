package com.amahasheeruslab.hurooffares

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.Catalog
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** تشغيل فعلي على محاكي أو جهاز، بملفات الصوت الحقيقية ودون شبكة. */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    private val model get() = ViewModelProvider(rule.activity)[AppModel::class.java]

    @Before
    fun clean() = rule.runOnUiThread { model.eraseProgress() }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(400)
        val dir = File(rule.activity.getExternalFilesDir(null), "shots").apply { mkdirs() }
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun earlySixLettersAndNameStation() {
        for (id in Catalog.earlySix) {
            val l = Catalog[id]
            rule.runOnUiThread {
                model.rested()
                model.open(Screen.Home)
                model.open(Screen.Lesson(id))
            }
            rule.writeLetter(l)
            shot("letter-$id")
            assertEquals(id, 1, model.book[id][Activity.TRACE].alone)
        }
        rule.runOnUiThread { model.open(Screen.Name) }
        for (n in listOf("فاء", "ألف", "راء", "سين")) rule.onNodeWithContentDescription("بطاقة $n").performClick()
        shot("name-station")
        assertEquals(1, model.book["fa"][Activity.NAME].total)
    }

    /**
     * يقلب الاتجاه الحالي وينتظر النشاط الجديد قبل waitForIdle. تلك الدالة تنتظر إطارًا من شاشة
     * النشاط القديم، فإن أُزيلت أثناء الانتظار لا يصل الإطار وتدور بلا مهلة.
     */
    private fun turn() {
        fun now() = rule.activity.resources.configuration.orientation
        val before = now()
        rule.runOnUiThread {
            rule.activity.requestedOrientation = if (before == Configuration.ORIENTATION_PORTRAIT) {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
        val limit = SystemClock.uptimeMillis() + 15_000
        while (now() == before) {
            check(SystemClock.uptimeMillis() < limit) { "لم يتغير اتجاه الشاشة" }
            Thread.sleep(50)
        }
        Thread.sleep(1500)
        rule.waitForIdle()
    }

    @Test
    fun rotationKeepsHalfStrokeAndDoesNotDoubleCredit() {
        val ba = Catalog["ba"]
        rule.runOnUiThread { model.open(Screen.Lesson("ba")) }
        rule.trace(ba, to = 0.5f)
        turn()
        shot("ba-half-turned")
        rule.trace(ba, from = 0.47f)
        rule.dot(ba, ba.tracks.dots[0].center)
        assertEquals(1, model.book["ba"][Activity.TRACE].total)
        turn()
        assertEquals(1, model.book["ba"][Activity.TRACE].total)
        rule.onAllNodesWithContentDescription("أين الحرف؟")[0].performClick()
        shot("find")
    }

    /** كل ملف صوت يُفتح ويُجهَّز على الجهاز دون شبكة أو محرك نطق. */
    @Test
    fun everyVoiceClipDecodes() {
        val assets = rule.activity.assets
        val names = assets.list("voice").orEmpty().filter { it.endsWith(".ogg") }
        assertEquals(221, names.size)
        for (n in names) {
            val p = android.media.MediaPlayer()
            assets.openFd("voice/$n").use { p.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            p.prepare()
            assert(p.duration in 150..8000) { "$n ${p.duration}" }
            p.release()
        }
    }
}
