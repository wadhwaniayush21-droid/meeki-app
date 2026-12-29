package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exact byte-for-byte ESP32-C3 BLE GATT protocol encoder, sanitizer, and parser.
 */
object BleProtocol {

    /** Keep printable ASCII (0x20..0x7E) only; strip degree signs and non-ASCII characters. */
    fun sanitizeAscii(input: String, replacePipe: Boolean = true): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when {
                ch == '°' -> continue
                ch == '|' && replacePipe -> sb.append(' ')
                ch.code in 0x20..0x7E -> sb.append(ch)
                ch == '\n' || ch == '\r' || ch == '\t' -> sb.append(' ')
                else -> continue
            }
        }
        return sb.toString().replace(Regex(" +"), " ").trim()
    }

    /** Truncate any raw command string cleanly to at most [AppConstants.BLE_MAX_PACKET_BYTES] bytes. */
    fun enforcePacketLimit(raw: String): String {
        val asciiOnly = sanitizeAscii(raw, replacePipe = false)
        val bytes = asciiOnly.toByteArray(Charsets.US_ASCII)
        if (bytes.size <= AppConstants.BLE_MAX_PACKET_BYTES) return asciiOnly
        return String(bytes, 0, AppConstants.BLE_MAX_PACKET_BYTES, Charsets.US_ASCII)
    }

    fun byteCount(raw: String): Int = sanitizeAscii(raw, replacePipe = false).toByteArray(Charsets.US_ASCII).size

    fun timeCommand(date: Date = Date()): String {
        val fmt = SimpleDateFormat("HHmmss", Locale.US)
        return "TIME:${fmt.format(date)}"
    }

    fun weatherCommand(city: String, tempC: Int, condition: String): String {
        val c = sanitizeAscii(city).ifBlank { "City" }.take(24)
        val cond = sanitizeAscii(condition).ifBlank { "Clear" }.take(18)
        return enforcePacketLimit("WX:$c|${tempC}C|$cond")
    }

    fun musicCommand(playing: Boolean, title: String, artist: String): String {
        val state = if (playing) "1" else "0"
        val t = sanitizeAscii(title).ifBlank { "Unknown" }.take(64)
        val a = sanitizeAscii(artist).ifBlank { "Unknown" }.take(48)
        return enforcePacketLimit("MUSIC:$state|$t|$a")
    }

    fun musicToggleCommand(): String = "MUSIC:TOGGLE"

    fun callCommand(name: String, number: String): String {
        val n = sanitizeAscii(name).ifBlank { "Caller" }.take(40)
        val num = sanitizeAscii(number).take(24)
        return enforcePacketLimit("CALL:$n|$num")
    }

    fun callEndCommand(): String = "CALL_END"

    fun messageCommand(sender: String, text: String): String {
        val s = sanitizeAscii(sender).ifBlank { "Alert" }.take(32)
        val msg = sanitizeAscii(text).take(120)
        return enforcePacketLimit("MSG:$s|$msg")
    }

    fun remindCommand(text: String): String {
        val clean = sanitizeAscii(text).ifBlank { "Reminder" }
        return enforcePacketLimit("REMIND:$clean")
    }

    fun modeCommand(mode: KeychainMode): String = "MODE:${mode.index}"

    fun expressionCommand(expression: OledExpression): String = "CMD:${expression.code}"

    fun idleCommand(): String = "CMD:IDLE"

    fun phoneCommand(phone: String): String {
        val clean = sanitizeAscii(phone).replace(" ", "")
        return enforcePacketLimit("CMD:PHONE:$clean")
    }

    fun findCommand(): String = "FIND"

    fun demoAwakeCommand(awake: Boolean): String = if (awake) "DEMO:1" else "DEMO:0"

    fun statusCommand(): String = "STATUS"

    fun sleepCommand(): String = "SLEEP"

    data class ParsedStat(
        val battery: Int? = null,
        val batteryReported: Boolean = false,
        val tempC: Int? = null,
        val sessions: Int? = null,
        val timeSynced: Boolean? = null,
        val weatherSynced: Boolean? = null,
        val musicSynced: Boolean? = null,
        val hidConnected: Boolean? = null,
        val demoAwake: Boolean? = null
    )

    private val batteryRegex = Regex("^(-?\\d+(?:\\.\\d+)?)%?$")

    /**
     * Strictly parse battery strings like "84", "85.6", "85.6%", "-1", or "N/A".
     * Returns null for negative sentinels, non-numeric tokens, or out-of-range values (> 100).
     */
    fun parseBatteryValue(raw: String?): Int? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val match = batteryRegex.matchEntire(cleaned) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        if (value < 0.0 || value > 100.0) return null
        return kotlin.math.round(value).toInt().coerceIn(0, 100)
    }

    /** Parse `STAT:BAT=84,TMP=37C,SESS=2,TIME=1,WX=1,MUS=0,HID=1,DEMO=0` */
    fun parseStat(payload: String): ParsedStat? {
        if (!payload.startsWith("STAT:")) return null
        val body = payload.removePrefix("STAT:").trim()
        val map = mutableMapOf<String, String>()
        body.split(",").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = pair.substring(0, idx).trim().uppercase(Locale.US)
                val v = pair.substring(idx + 1).trim()
                map[k] = v
            }
        }
        val hasBatKey = map.containsKey("BAT")
        return ParsedStat(
            battery = if (hasBatKey) parseBatteryValue(map["BAT"]) else null,
            batteryReported = hasBatKey,
            tempC = map["TMP"]?.replace("C", "", ignoreCase = true)?.trim()?.toIntOrNull(),
            sessions = map["SESS"]?.toIntOrNull()?.coerceAtLeast(0),
            timeSynced = map["TIME"]?.let { it == "1" },
            weatherSynced = map["WX"]?.let { it == "1" },
            musicSynced = map["MUS"]?.let { it == "1" },
            hidConnected = map["HID"]?.let { it == "1" },
            demoAwake = map["DEMO"]?.let { it == "1" }
        )
    }

    /** Parse `BATT:<0-100>` (returns null for `-1`, `N/A`, blank, or out-of-range values). */
    fun parseBattery(payload: String): Int? {
        if (!payload.startsWith("BATT:")) return null
        return parseBatteryValue(payload.removePrefix("BATT:"))
    }

    fun wmoCodeToCondition(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
        71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Storm"
        else -> "Clear"
    }

    fun todayIsoDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun formatClockLog(): String {
        return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
    }
}
