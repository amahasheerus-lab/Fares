package com.amahasheeruslab.hurooffares.data

import android.util.AtomicFile
import com.amahasheeruslab.hurooffares.engine.ProgressBook
import java.io.File
import java.io.IOException

/**
 * ملف نصي محلي واحد وكتابته ذرّية: عند انقطاع الكتابة تبقى النسخة السابقة.
 * الملف التالف يُحفظ جانبًا ولا يُحذف بصمت.
 */
class ProgressStore(dir: File) {
    private val file = File(dir, "progress.txt")
    private val atomic = AtomicFile(file)

    fun load(): ProgressBook {
        val text = try {
            atomic.readFully().toString(Charsets.UTF_8)
        } catch (_: IOException) {
            return ProgressBook()
        }
        return ProgressBook.decode(text) ?: ProgressBook().also {
            file.copyTo(File(file.parentFile, "progress.damaged.txt"), overwrite = true)
        }
    }

    fun save(book: ProgressBook) {
        val out = try {
            atomic.startWrite()
        } catch (_: IOException) {
            return
        }
        try {
            out.write(book.encode().toByteArray())
            atomic.finishWrite(out)
        } catch (_: IOException) {
            atomic.failWrite(out)
        }
    }

    fun erase() {
        atomic.delete()
        File(file.parentFile, "progress.damaged.txt").delete()
    }
}
