package com.amahasheeruslab.hurooffares

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import com.amahasheeruslab.hurooffares.audio.Fx
import com.amahasheeruslab.hurooffares.data.Prefs
import com.amahasheeruslab.hurooffares.data.ProgressStore
import com.amahasheeruslab.hurooffares.data.Settings
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.ParentPin
import com.amahasheeruslab.hurooffares.engine.ProgressBook
import com.amahasheeruslab.hurooffares.engine.Pt
import java.time.LocalDate

sealed interface Screen {
    val code: String

    data object Home : Screen {
        override val code = "home"
    }
    data object Library : Screen {
        override val code = "library"
    }
    data object Name : Screen {
        override val code = "name"
    }
    data object Adults : Screen {
        override val code = "adults"
    }
    data object Privacy : Screen {
        override val code = "privacy"
    }
    data class Lesson(val letter: String) : Screen {
        override val code = "lesson:$letter"
    }

    companion object {
        fun of(code: String): Screen = when {
            code.startsWith("lesson:") -> Lesson(code.removePrefix("lesson:"))
            else -> listOf(Library, Name, Adults, Privacy).firstOrNull { it.code == code } ?: Home
        }
    }
}

class AppModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val store = ProgressStore(app.noBackupFilesDir)
    private val settings = Settings(app)
    val speaker = FaresApp.speakerFactory(app)

    var book by mutableStateOf(store.load())
        private set
    var prefs by mutableStateOf(settings.load())
        private set
    var stack by mutableStateOf((saved.get<String>(STACK) ?: "home").split('/').map(Screen::of))
        private set
    val screen get() = stack.last()

    /** أنشطة هذه الجلسة فقط، لاقتراح استراحة بعد ثلاثة. لا تُحفظ. */
    var sinceRest by mutableIntStateOf(saved.get<Int>(REST) ?: 0)
        private set
    val restDue get() = sinceRest >= 3

    var hasPin by mutableStateOf(settings.pin != null)
        private set

    init {
        speaker.volumes(prefs.voice, prefs.effects)
    }

    fun open(s: Screen) {
        speaker.hush()
        navigate(if (s == Screen.Home) listOf(s) else stack + s)
    }

    /** ينتقل بين الحروف دون تراكم شاشات. */
    fun swap(s: Screen) {
        speaker.hush()
        navigate(stack.dropLast(1) + s)
    }

    fun back(): Boolean {
        if (stack.size <= 1) return false
        speaker.hush()
        navigate(stack.dropLast(1))
        return true
    }

    private fun navigate(s: List<Screen>) {
        stack = s
        saved[STACK] = s.joinToString("/") { it.code }
    }

    fun issueToken(): Long {
        val (token, next) = book.issueToken()
        commit(next)
        return token
    }

    fun record(token: Long, letter: String, activity: Activity, helped: Boolean) {
        val next = book.record(token, letter, activity, helped, LocalDate.now().toEpochDay())
        if (next == book) return
        commit(next)
        sinceRest++
        saved[REST] = sinceRest
    }

    fun rested() {
        sinceRest = 0
        saved[REST] = 0
    }

    /** رسم حر مؤقت في الذاكرة فقط، ليبقى بعد الدوران. لا يُكتب إلى أي ملف. */
    val freeInk = mutableStateListOf<List<Pt>>()
    var freeOwner = 0L

    private fun commit(b: ProgressBook) {
        book = b
        store.save(b)
    }

    fun change(p: Prefs) {
        prefs = p
        settings.save(p)
        speaker.volumes(p.voice, p.effects)
    }

    fun createPin(pin: String) {
        settings.pin = ParentPin.create(pin)
        hasPin = true
    }

    fun checkPin(entry: String): ParentPin.Check? {
        val r = settings.pin?.check(entry, System.currentTimeMillis()) ?: return null
        when (r) {
            is ParentPin.Check.Ok -> settings.pin = r.pin
            is ParentPin.Check.Wrong -> settings.pin = r.pin
            is ParentPin.Check.Wait -> Unit
        }
        return r
    }

    fun eraseProgress() {
        store.erase()
        // الأرقام تستمر في التصاعد كي لا يُحسب نشاط مفتوح قبل المسح.
        commit(ProgressBook(nextToken = book.nextToken, done = listOf(book.nextToken - 1)))
        rested()
    }

    fun say(vararg keys: String) = speaker.say(*keys)
    fun fx(f: Fx) = speaker.effect(f)

    override fun onCleared() = speaker.release()

    private companion object {
        const val STACK = "stack"
        const val REST = "rest"
    }
}
