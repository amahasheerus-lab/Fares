package com.amahasheeruslab.hurooffares.engine

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.min

/** رمز محلي للكبار مع إبطاء متزايد. يُخزَّن ملح وبصمة فقط. */
data class ParentPin(val salt: String, val hash: String, val fails: Int = 0, val lockedUntil: Long = 0) {
    sealed interface Check {
        data class Ok(val pin: ParentPin) : Check
        data class Wrong(val pin: ParentPin) : Check
        data class Wait(val seconds: Long) : Check
    }

    fun check(entry: String, now: Long): Check {
        // إذا أُرجعت الساعة إلى الخلف لا يتجاوز الانتظار أقصى مهلة.
        val until = min(lockedUntil, now + MAX_WAIT)
        if (now < until) return Check.Wait((until - now + 999) / 1000)
        if (MessageDigest.isEqual(derive(entry, salt).toByteArray(), hash.toByteArray())) {
            return Check.Ok(copy(fails = 0, lockedUntil = 0))
        }
        val f = fails + 1
        val wait = if (f < FREE_TRIES) 0L else min(MAX_WAIT, 30_000L shl min(f - FREE_TRIES, 6))
        return Check.Wrong(copy(fails = f, lockedUntil = if (wait == 0L) 0 else now + wait))
    }

    fun encode() = "$salt:$hash:$fails:$lockedUntil"

    companion object {
        const val FREE_TRIES = 3
        const val MAX_WAIT = 15 * 60_000L
        private const val ROUNDS = 120_000

        fun valid(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }

        fun create(pin: String): ParentPin {
            require(valid(pin))
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.hex()
            return ParentPin(salt, derive(pin, salt))
        }

        fun decode(s: String?): ParentPin? {
            val p = s?.split(':') ?: return null
            if (p.size != 4) return null
            return ParentPin(p[0], p[1], p[2].toIntOrNull() ?: return null, p[3].toLongOrNull() ?: return null)
        }

        private fun derive(pin: String, salt: String): String {
            val spec = PBEKeySpec(pin.toCharArray(), salt.toByteArray(), ROUNDS, 256)
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.hex()
        }

        private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
