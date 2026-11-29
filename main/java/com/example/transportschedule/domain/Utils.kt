package com.example.transportschedule.domain

import com.example.transportschedule.data.local.StopTrip
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

data class Departure(val trip: StopTrip, val secondsLeft: Int)

object ScheduleUtils {
    const val ALL_DAYS = 127

    /** День недели ISO (1 = Пн ... 7 = Вс) -> бит маски. */
    fun dayMask(isoDay: Int): Int = 1 shl (isoDay - 1)

    /** Список дней ISO -> маска; пусто или null = все дни. */
    fun maskOf(days: List<Int>?): Int {
        if (days.isNullOrEmpty()) return ALL_DAYS
        val mask = days.filter { it in 1..7 }.fold(0) { acc, d -> acc or dayMask(d) }
        return if (mask == 0) ALL_DAYS else mask
    }

    fun runsOn(mask: Int, isoDay: Int): Boolean = (mask and dayMask(isoDay)) != 0

    fun forDay(trips: List<StopTrip>, isoDay: Int): List<StopTrip> =
        trips.filter { runsOn(it.days, isoDay) }

    fun dayShort(isoDay: Int): String =
        listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")[isoDay - 1]

    /** Ближайшие отправления сегодня (после текущего момента), по возрастанию времени. */
    fun upcoming(
        trips: List<StopTrip>,
        nowSeconds: Int,
        routeFilter: Int? = null,
        limit: Int = 50
    ): List<Departure> =
        trips.asSequence()
            .filter { routeFilter == null || it.routeId == routeFilter }
            .map { Departure(it, it.minutes * 60 - nowSeconds) }
            .filter { it.secondsLeft >= 0 }
            .sortedBy { it.secondsLeft }
            .take(limit)
            .toList()

    fun formatTime(minutes: Int): String =
        String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

    /** "06:15" -> 375; неверный формат -> null. */
    fun parseMinutes(text: String): Int? {
        val parts = text.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatCountdown(seconds: Int): String = when {
        seconds < 60 -> "менее минуты"
        seconds < 3600 -> "${seconds / 60} мин"
        else -> "${seconds / 3600} ч ${(seconds % 3600) / 60} мин"
    }

    fun typeLabel(type: String): String = when (type.uppercase()) {
        "BUS" -> "Автобус"
        "TRAM" -> "Трамвай"
        "TROLLEY" -> "Троллейбус"
        "MINIBUS" -> "Маршрутка"
        else -> "Транспорт"
    }
}

object Validators {
    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(email: String): Boolean = emailRegex.matches(email.trim())

    fun isValidName(name: String): Boolean = name.trim().length >= 2

    /** null — пароль подходит, иначе текст ошибки. */
    fun passwordError(password: String): String? = when {
        password.length < 8 -> "Пароль должен содержать не менее 8 символов"
        password.none { it.isDigit() } -> "Пароль должен содержать хотя бы одну цифру"
        password.none { it.isLetter() } -> "Пароль должен содержать хотя бы одну букву"
        else -> null
    }
}

object PasswordHasher {
    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(salt: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest((salt + password).toByteArray(Charsets.UTF_8)).toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { String.format("%02x", it) }
}
