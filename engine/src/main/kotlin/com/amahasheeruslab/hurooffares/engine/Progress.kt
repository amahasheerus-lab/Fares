package com.amahasheeruslab.hurooffares.engine

/** يُحفظ نوع النشاط كما هو. الاستماع والمساعدة لا يُسجَّلان كتتبّع مستقل. */
enum class Activity { TRACE, TRACE_LIGHT, FREE, LISTEN_ONLY, RECOGNIZE, DOTS, NAME }

data class Tally(val alone: Int = 0, val helped: Int = 0) {
    val total get() = alone + helped
}

data class LetterProgress(
    val tallies: Map<Activity, Tally> = emptyMap(),
    /** نجاحات تتبّع مستقلة متتالية تقترح الدليل الأخف. */
    val traceStreak: Int = 0,
    /** آخر يوم مراجعة كرقم يوم منذ 1970، دون وقت. */
    val lastDay: Long = 0,
) {
    operator fun get(a: Activity) = tallies[a] ?: Tally()
    val suggestLight get() = traceStreak >= 2
    val touched get() = tallies.values.any { it.total > 0 }
}

/** تقدّم مجمّع محلي فقط. لا حركات إصبع ولا صوت ولا معرّف. */
data class ProgressBook(
    val letters: Map<String, LetterProgress> = emptyMap(),
    val lastLetter: String? = null,
    val nextToken: Long = 1,
    /** أرقام الأنشطة المحفوظة أخيرًا، لمنع مضاعفة الرصيد بعد الدوران أو إعادة التشغيل. */
    val done: List<Long> = emptyList(),
) {
    operator fun get(id: String) = letters[id] ?: LetterProgress()

    fun issueToken(): Pair<Long, ProgressBook> = nextToken to copy(nextToken = nextToken + 1)

    fun record(token: Long, letter: String, activity: Activity, helped: Boolean, day: Long): ProgressBook {
        if (token in done || token >= nextToken || token <= 0) return this
        if (done.size == KEEP && token < done.first()) return this
        val old = this[letter]
        val t = old[activity]
        val streak = when {
            activity != Activity.TRACE -> old.traceStreak
            helped -> 0
            else -> old.traceStreak + 1
        }
        val updated = old.copy(
            tallies = old.tallies + (activity to if (helped) t.copy(helped = t.helped + 1) else t.copy(alone = t.alone + 1)),
            traceStreak = streak,
            lastDay = day,
        )
        return copy(letters = letters + (letter to updated), lastLetter = letter, done = (done + token).sorted().takeLast(KEEP))
    }

    fun encode(): String = buildString {
        appendLine("v=1")
        appendLine("token=$nextToken")
        appendLine("done=${done.joinToString(" ")}")
        lastLetter?.let { appendLine("last=$it") }
        for ((id, p) in letters) {
            val t = p.tallies.entries.joinToString(" ") { "${it.key.name}:${it.value.alone}:${it.value.helped}" }
            appendLine("L=$id|${p.traceStreak}|${p.lastDay}|$t")
        }
        append("end")
    }

    companion object {
        const val KEEP = 32

        /** يعيد null عند ملف تالف أو مبتور ليُستعمل الاحتياطي. */
        fun decode(text: String): ProgressBook? = runCatching {
            val lines = text.lines()
            require(lines.first() == "v=1" && lines.last() == "end")
            val kv = lines.drop(1).dropLast(1).map { it.substringBefore('=') to it.substringAfter('=') }
            fun one(k: String) = kv.firstOrNull { it.first == k }?.second
            ProgressBook(
                letters = kv.filter { it.first == "L" }.associate { (_, v) ->
                    val (id, streak, day, tallies) = v.split('|')
                    id to LetterProgress(
                        tallies.split(' ').filter { it.isNotBlank() }.associate {
                            val (a, x, y) = it.split(':')
                            Activity.valueOf(a) to Tally(x.toInt(), y.toInt())
                        },
                        streak.toInt(),
                        day.toLong(),
                    )
                },
                lastLetter = one("last"),
                nextToken = one("token")!!.toLong(),
                done = one("done").orEmpty().split(' ').filter { it.isNotBlank() }.map { it.toLong() },
            )
        }.getOrNull()
    }
}

/** اقتراح واحد للأهل مبني على ما سُجّل فقط، دون حكم على الرسم الحر. */
sealed interface Advice {
    data object Start : Advice
    data class PracticeOnPaper(val a: String, val b: String) : Advice
    data class TryLight(val id: String) : Advice
    data class Revisit(val id: String) : Advice
    data class TryRecognize(val id: String) : Advice
    data class Next(val id: String) : Advice
}

fun ProgressBook.advice(today: Long, order: List<Letter> = Catalog.letters): Advice {
    val seen = order.filter { this[it.id].touched }
    if (seen.isEmpty()) return Advice.Start
    seen.firstOrNull { val r = this[it.id][Activity.RECOGNIZE]; r.helped >= 2 && r.helped > r.alone }
        ?.let { return Advice.PracticeOnPaper(it.id, it.near) }
    seen.firstOrNull { this[it.id].suggestLight && this[it.id][Activity.TRACE_LIGHT].total == 0 }
        ?.let { return Advice.TryLight(it.id) }
    seen.filter { today - this[it.id].lastDay >= 3 }.minByOrNull { this[it.id].lastDay }
        ?.let { return Advice.Revisit(it.id) }
    seen.firstOrNull { this[it.id][Activity.RECOGNIZE].total == 0 }?.let { return Advice.TryRecognize(it.id) }
    return order.firstOrNull { !this[it.id].touched }?.let { Advice.Next(it.id) } ?: Advice.Revisit(seen.first().id)
}
