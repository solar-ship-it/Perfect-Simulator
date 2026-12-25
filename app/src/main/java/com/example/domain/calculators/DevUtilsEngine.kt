package com.example.domain.calculators

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

// ---- Regex ----

data class RegexPreset(
    val id: String,
    val label: String,
    val pattern: String,
    val sampleText: String,
    val ignoreCase: Boolean = false
)

data class RegexMatchInfo(
    val index: Int,
    val start: Int,
    val end: Int,
    val value: String,
    val groups: List<String>
)

data class RegexTestResult(
    val matches: List<RegexMatchInfo>,
    val error: String?
)

// ---- JSON ----

data class JsonPreset(
    val id: String,
    val label: String,
    val raw: String
)

data class JsonFormatResult(
    val formatted: String?,
    val minified: String?,
    val error: String?,
    val keyCount: Int = 0,
    val objectCount: Int = 0,
    val arrayCount: Int = 0,
    val maxDepth: Int = 0
)

// ---- Cron ----

data class CronPreset(
    val id: String,
    val label: String,
    val expression: String
)

data class CronParseResult(
    val isValid: Boolean,
    val description: String,
    val nextRuns: List<String>,
    val fieldBreakdown: List<Pair<String, String>>,
    val error: String? = null
)

object DevUtilsEngine {

    val regexPresets: List<RegexPreset> = listOf(
        RegexPreset(
            id = "ipv4",
            label = "IPv4",
            pattern = """\b(?:(?:25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(?:25[0-5]|2[0-4]\d|1?\d?\d)\b""",
            sampleText = "Gateway 192.168.1.1, DNS 8.8.8.8, invalid 999.1.2.3, server 10.20.30.40."
        ),
        RegexPreset(
            id = "email",
            label = "Email",
            pattern = """[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""",
            sampleText = "Alerts go to ops@example.org or support+lab@paebd.com (not user@)."
        ),
        RegexPreset(
            id = "semver",
            label = "SemVer",
            pattern = """v?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.-]+))?""",
            sampleText = "Releases: v1.2.0, 2.14.3-beta.1, 0.9.5-rc2, build 42."
        ),
        RegexPreset(
            id = "hex_color",
            label = "Hex Color",
            pattern = """#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{3})\b""",
            sampleText = "Theme tokens: primary #1E40AF, accent #0EA5E9, white #fff, bad #12345."
        ),
        RegexPreset(
            id = "mac",
            label = "MAC Addr",
            pattern = """\b(?:[0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}\b""",
            sampleText = "eth0=aa:bb:cc:11:22:33 wlan0=DE:AD:BE:EF:00:42"
        ),
        RegexPreset(
            id = "iso_date",
            label = "ISO Date",
            pattern = """(\d{4})-(\d{2})-(\d{2})""",
            sampleText = "Deployed 2026-12-25, patch window 2027-01-04, legacy 12/25/26."
        )
    )

    val jsonPresets: List<JsonPreset> = listOf(
        JsonPreset(
            id = "telemetry",
            label = "IoT Sensor",
            raw = """{"device":"esp32-lab-04","uptimeSec":84210,"online":true,"readings":[{"ch":"V_BUS","val":12.04,"unit":"V"},{"ch":"I_LOAD","val":1.82,"unit":"A"}],"wifi":{"rssi":-58,"ip":"192.168.1.44"}}"""
        ),
        JsonPreset(
            id = "api_user",
            label = "API User",
            raw = """{"id":42,"name":"Nadia Rahman","role":"engineer","skills":["Kotlin","SPICE","TCP/IP"],"active":true,"lastLogin":null}"""
        ),
        JsonPreset(
            id = "k8s_pod",
            label = "K8s Spec",
            raw = """{"apiVersion":"v1","kind":"Pod","metadata":{"name":"sim-worker","labels":{"env":"prod","tier":"backend"}},"spec":{"containers":[{"name":"engine","image":"sim:2.4","ports":[{"containerPort":8080}]}]}}"""
        ),
        JsonPreset(
            id = "invalid",
            label = "Broken JSON",
            raw = """{"service": "dhcp", "leaseSec": 3600, "enabled": true,}"""
        )
    )

    val cronPresets: List<CronPreset> = listOf(
        CronPreset("every5", "Every 5 min", "*/5 * * * *"),
        CronPreset("hourly", "Hourly :00", "0 * * * *"),
        CronPreset("daily9", "Daily 09:00", "0 9 * * *"),
        CronPreset("weekdays", "Weekdays 08:30", "30 8 * * 1-5"),
        CronPreset("backup", "Backup 02:15", "15 2 * * MON-FRI"),
        CronPreset("monthly", "1st of Month", "0 0 1 * *"),
        CronPreset("sunday", "Sun Midnight", "0 0 * * 0")
    )

    fun testRegex(
        pattern: String,
        text: String,
        ignoreCase: Boolean = false,
        multiline: Boolean = false,
        dotAll: Boolean = false,
        maxMatches: Int = 50
    ): RegexTestResult {
        if (pattern.isEmpty()) {
            return RegexTestResult(emptyList(), "Enter a regex pattern")
        }
        var flags = 0
        if (ignoreCase) flags = flags or Pattern.CASE_INSENSITIVE
        if (multiline) flags = flags or Pattern.MULTILINE
        if (dotAll) flags = flags or Pattern.DOTALL

        return try {
            val compiled = Pattern.compile(pattern, flags)
            val matcher = compiled.matcher(text)
            val matches = mutableListOf<RegexMatchInfo>()
            var idx = 0
            while (matcher.find() && idx < maxMatches) {
                val groups = (1..matcher.groupCount()).map { g -> matcher.group(g).orEmpty() }
                matches.add(
                    RegexMatchInfo(
                        index = idx + 1,
                        start = matcher.start(),
                        end = matcher.end(),
                        value = matcher.group(),
                        groups = groups
                    )
                )
                idx++
                // Avoid infinite loop on zero-length matches
                if (matcher.start() == matcher.end() && matcher.end() >= text.length) break
            }
            RegexTestResult(matches, null)
        } catch (e: PatternSyntaxException) {
            RegexTestResult(emptyList(), e.description ?: "Invalid regular expression")
        }
    }

    // ---- Pure Kotlin RFC 8259 JSON parser & pretty-printer ----

    fun formatJson(raw: String, indentSpaces: Int = 2): JsonFormatResult {
        val text = raw.trim()
        if (text.isEmpty()) {
            return JsonFormatResult(null, null, "Paste or type JSON to validate and format")
        }
        val parser = SimpleJsonParser(text)
        return try {
            val value = parser.parseRoot()
            val stats = JsonStats()
            collectStats(value, depth = 1, stats = stats)
            JsonFormatResult(
                formatted = stringify(value, indentSpaces, pretty = true, level = 0),
                minified = stringify(value, indentSpaces = 0, pretty = false, level = 0),
                error = null,
                keyCount = stats.keys,
                objectCount = stats.objects,
                arrayCount = stats.arrays,
                maxDepth = stats.maxDepth
            )
        } catch (e: JsonParseError) {
            JsonFormatResult(null, null, e.message ?: "Invalid JSON")
        }
    }

    private class JsonParseError(msg: String) : RuntimeException(msg)
    private class JsonStats(var keys: Int = 0, var objects: Int = 0, var arrays: Int = 0, var maxDepth: Int = 0)

    private sealed class JVal {
        data class Obj(val entries: List<Pair<String, JVal>>) : JVal()
        data class Arr(val items: List<JVal>) : JVal()
        data class Str(val value: String) : JVal()
        data class Num(val raw: String) : JVal()
        data class Bool(val value: Boolean) : JVal()
        data object NullVal : JVal()
    }

    private fun collectStats(v: JVal, depth: Int, stats: JsonStats) {
        if (depth > stats.maxDepth) stats.maxDepth = depth
        when (v) {
            is JVal.Obj -> {
                stats.objects++
                stats.keys += v.entries.size
                v.entries.forEach { (_, child) -> collectStats(child, depth + 1, stats) }
            }
            is JVal.Arr -> {
                stats.arrays++
                v.items.forEach { child -> collectStats(child, depth + 1, stats) }
            }
            else -> Unit
        }
    }

    private fun escapeJsonString(s: String): String = buildString {
        append('"')
        for (ch in s) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append(String.format(Locale.US, "\\u%04x", ch.code)) else append(ch)
            }
        }
        append('"')
    }

    private fun stringify(v: JVal, indentSpaces: Int, pretty: Boolean, level: Int): String = when (v) {
        is JVal.NullVal -> "null"
        is JVal.Bool -> v.value.toString()
        is JVal.Num -> v.raw
        is JVal.Str -> escapeJsonString(v.value)
        is JVal.Arr -> {
            if (v.items.isEmpty()) "[]"
            else if (!pretty) v.items.joinToString(",", "[", "]") { stringify(it, 0, false, 0) }
            else {
                val pad = " ".repeat((level + 1) * indentSpaces)
                val closePad = " ".repeat(level * indentSpaces)
                v.items.joinToString(",\n", "[\n", "\n$closePad]") {
                    pad + stringify(it, indentSpaces, true, level + 1)
                }
            }
        }
        is JVal.Obj -> {
            if (v.entries.isEmpty()) "{}"
            else if (!pretty) v.entries.joinToString(",", "{", "}") { (k, valObj) ->
                "${escapeJsonString(k)}:${stringify(valObj, 0, false, 0)}"
            } else {
                val pad = " ".repeat((level + 1) * indentSpaces)
                val closePad = " ".repeat(level * indentSpaces)
                v.entries.joinToString(",\n", "{\n", "\n$closePad}") { (k, valObj) ->
                    "$pad${escapeJsonString(k)}: ${stringify(valObj, indentSpaces, true, level + 1)}"
                }
            }
        }
    }

    private class SimpleJsonParser(private val src: String) {
        private var pos = 0

        fun parseRoot(): JVal {
            skipWs()
            val v = parseValue()
            skipWs()
            if (pos < src.length) fail("Unexpected trailing character '${src[pos]}'")
            return v
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun fail(msg: String): Nothing {
            val line = src.take(pos).count { it == '\n' } + 1
            val lastNl = src.take(pos).lastIndexOf('\n')
            val col = pos - lastNl
            throw JsonParseError("$msg (line $line, col $col)")
        }

        private fun parseValue(): JVal {
            skipWs()
            if (pos >= src.length) fail("Unexpected end of JSON input")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JVal.Str(parseString())
                't' -> parseLiteral("true", JVal.Bool(true))
                'f' -> parseLiteral("false", JVal.Bool(false))
                'n' -> parseLiteral("null", JVal.NullVal)
                '-', in '0'..'9' -> parseNumber()
                else -> fail("Unexpected token '${src[pos]}'")
            }
        }

        private fun parseLiteral(expected: String, result: JVal): JVal {
            if (src.startsWith(expected, pos)) {
                pos += expected.length
                return result
            }
            fail("Expected '$expected'")
        }

        private fun parseObject(): JVal.Obj {
            pos++ // '{'
            skipWs()
            val entries = mutableListOf<Pair<String, JVal>>()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return JVal.Obj(entries)
            }
            while (true) {
                skipWs()
                if (pos >= src.length || src[pos] != '"') fail("Expected quoted object key")
                val key = parseString()
                skipWs()
                if (pos >= src.length || src[pos] != ':') fail("Expected ':' after key \"$key\"")
                pos++
                val value = parseValue()
                entries.add(key to value)
                skipWs()
                if (pos >= src.length) fail("Unterminated object")
                when (src[pos]) {
                    ',' -> {
                        pos++
                        skipWs()
                        if (pos < src.length && src[pos] == '}') fail("Trailing comma is not allowed in JSON")
                    }
                    '}' -> {
                        pos++
                        return JVal.Obj(entries)
                    }
                    else -> fail("Expected ',' or '}' in object")
                }
            }
        }

        private fun parseArray(): JVal.Arr {
            pos++ // '['
            skipWs()
            val items = mutableListOf<JVal>()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return JVal.Arr(items)
            }
            while (true) {
                items.add(parseValue())
                skipWs()
                if (pos >= src.length) fail("Unterminated array")
                when (src[pos]) {
                    ',' -> {
                        pos++
                        skipWs()
                        if (pos < src.length && src[pos] == ']') fail("Trailing comma is not allowed in JSON")
                    }
                    ']' -> {
                        pos++
                        return JVal.Arr(items)
                    }
                    else -> fail("Expected ',' or ']' in array")
                }
            }
        }

        private fun parseString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> {
                        if (pos >= src.length) fail("Unterminated escape sequence")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) fail("Invalid \\u escape")
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: fail("Invalid hex escape \\u$hex")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> fail("Invalid escape '\\$esc'")
                        }
                    }
                    ch.code < 0x20 -> fail("Unescaped control character in string")
                    else -> sb.append(ch)
                }
            }
            fail("Unterminated string literal")
        }

        private fun parseNumber(): JVal.Num {
            val start = pos
            if (src[pos] == '-') pos++
            if (pos >= src.length) fail("Invalid number")
            if (src[pos] == '0') pos++
            else if (src[pos] in '1'..'9') {
                while (pos < src.length && src[pos] in '0'..'9') pos++
            } else fail("Invalid number")
            if (pos < src.length && src[pos] == '.') {
                pos++
                if (pos >= src.length || src[pos] !in '0'..'9') fail("Expected digit after decimal point")
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                if (pos >= src.length || src[pos] !in '0'..'9') fail("Expected digit in exponent")
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            return JVal.Num(src.substring(start, pos))
        }
    }

    // ---- Cron 5-field Parser & Next-Runs Evaluator ----

    private val monthNames = mapOf(
        "JAN" to 1, "FEB" to 2, "MAR" to 3, "APR" to 4, "MAY" to 5, "JUN" to 6,
        "JUL" to 7, "AUG" to 8, "SEP" to 9, "OCT" to 10, "NOV" to 11, "DEC" to 12
    )
    private val dowNames = mapOf(
        "SUN" to 0, "MON" to 1, "TUE" to 2, "WED" to 3, "THU" to 4, "FRI" to 5, "SAT" to 6
    )

    fun parseCron(
        rawExpression: String,
        referenceTimeMs: Long = System.currentTimeMillis(),
        maxRuns: Int = 5
    ): CronParseResult {
        val parts = rawExpression.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.size != 5) {
            return CronParseResult(
                isValid = false,
                description = "",
                nextRuns = emptyList(),
                fieldBreakdown = emptyList(),
                error = "Expected 5 fields: minute hour day-of-month month day-of-week"
            )
        }

        val mins = parseCronField(parts[0], 0, 59, emptyMap(), false)
            ?: return invalidCron("Invalid minute field '${parts[0]}' (0–59)")
        val hours = parseCronField(parts[1], 0, 23, emptyMap(), false)
            ?: return invalidCron("Invalid hour field '${parts[1]}' (0–23)")
        val doms = parseCronField(parts[2], 1, 31, emptyMap(), false)
            ?: return invalidCron("Invalid day-of-month field '${parts[2]}' (1–31)")
        val months = parseCronField(parts[3], 1, 12, monthNames, false)
            ?: return invalidCron("Invalid month field '${parts[3]}' (1–12 or JAN–DEC)")
        val dows = parseCronField(parts[4], 0, 7, dowNames, isDow = true)
            ?: return invalidCron("Invalid day-of-week field '${parts[4]}' (0–7 or SUN–SAT)")

        val description = buildCronDescription(parts[0], parts[1], parts[2], parts[3], parts[4])
        val breakdown = listOf(
            "Minute" to describeField(parts[0], mins.size == 60),
            "Hour" to describeField(parts[1], hours.size == 24),
            "Day (Month)" to describeField(parts[2], doms.size == 31),
            "Month" to describeField(parts[3], months.size == 12),
            "Day (Week)" to describeField(parts[4], dows.size == 7)
        )

        val fmt = SimpleDateFormat("EEE, yyyy-MM-dd HH:mm", Locale.US)
        val cal = Calendar.getInstance().apply {
            timeInMillis = referenceTimeMs
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, 1)
        }

        val runs = mutableListOf<String>()
        val domWild = parts[2] == "*"
        val dowWild = parts[4] == "*"
        var guard = 0
        // Search up to 2 years (~1,051,200 minutes), jumping by month/day/hour when possible.
        while (runs.size < maxRuns && guard < 200_000) {
            guard++
            val m = cal.get(Calendar.MONTH) + 1
            if (m !in months) {
                cal.add(Calendar.MONTH, 1)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                continue
            }
            val dom = cal.get(Calendar.DAY_OF_MONTH)
            val dow = cal.get(Calendar.DAY_OF_WEEK) - 1 // Sun=0..Sat=6
            val dayMatch = when {
                domWild && dowWild -> true
                domWild -> dow in dows
                dowWild -> dom in doms
                else -> (dom in doms) || (dow in dows)
            }
            if (!dayMatch) {
                cal.add(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                continue
            }
            val hr = cal.get(Calendar.HOUR_OF_DAY)
            if (hr !in hours) {
                cal.add(Calendar.HOUR_OF_DAY, 1)
                cal.set(Calendar.MINUTE, 0)
                continue
            }
            val min = cal.get(Calendar.MINUTE)
            if (min !in mins) {
                cal.add(Calendar.MINUTE, 1)
                continue
            }
            runs.add(fmt.format(cal.time))
            cal.add(Calendar.MINUTE, 1)
        }

        return CronParseResult(
            isValid = true,
            description = description,
            nextRuns = runs,
            fieldBreakdown = breakdown
        )
    }

    private fun invalidCron(msg: String) = CronParseResult(
        isValid = false,
        description = "",
        nextRuns = emptyList(),
        fieldBreakdown = emptyList(),
        error = msg
    )

    private fun parseCronField(
        raw: String,
        minVal: Int,
        maxVal: Int,
        names: Map<String, Int>,
        isDow: Boolean
    ): Set<Int>? {
        val out = sortedSetOf<Int>()
        for (segment in raw.uppercase(Locale.US).split(',')) {
            if (segment.isEmpty()) return null
            val stepParts = segment.split('/')
            if (stepParts.size > 2) return null
            val step = if (stepParts.size == 2) stepParts[1].toIntOrNull()?.takeIf { it > 0 } ?: return null else 1
            val rangePart = stepParts[0]
            val (start, end) = when {
                rangePart == "*" -> minVal to (if (isDow) 6 else maxVal)
                rangePart.contains('-') -> {
                    val ab = rangePart.split('-')
                    if (ab.size != 2) return null
                    val a = parseCronAtom(ab[0], names) ?: return null
                    val b = parseCronAtom(ab[1], names) ?: return null
                    if (a < minVal || b > maxVal || a > b) return null
                    a to b
                }
                else -> {
                    val v = parseCronAtom(rangePart, names) ?: return null
                    if (v !in minVal..maxVal) return null
                    val upper = if (stepParts.size == 2) (if (isDow) 6 else maxVal) else v
                    v to upper
                }
            }
            var cur = start
            while (cur <= end) {
                out.add(if (isDow && cur == 7) 0 else cur)
                cur += step
            }
        }
        return out.takeIf { it.isNotEmpty() }
    }

    private fun parseCronAtom(tok: String, names: Map<String, Int>): Int? =
        names[tok] ?: tok.toIntOrNull()

    private fun describeField(raw: String, isAll: Boolean): String = when {
        raw == "*" || isAll -> "Every value"
        raw.startsWith("*/") -> "Every ${raw.removePrefix("*/")}"
        else -> raw
    }

    private fun buildCronDescription(min: String, hr: String, dom: String, mon: String, dow: String): String {
        val timePart = when {
            min.startsWith("*/") && hr == "*" -> "Every ${min.removePrefix("*/")} minutes"
            min == "0" && hr == "*" -> "At the top of every hour"
            min.all { it.isDigit() } && hr.all { it.isDigit() } ->
                "At ${hr.padStart(2, '0')}:${min.padStart(2, '0')}"
            else -> "Minute $min, hour $hr"
        }
        val dayPart = when {
            dom == "*" && mon == "*" && dow == "*" -> "every day"
            dow == "1-5" || dow.equals("MON-FRI", ignoreCase = true) -> "on weekdays (Mon–Fri)"
            dow != "*" && dom == "*" -> "on day-of-week $dow"
            dom != "*" && dow == "*" -> "on day $dom of ${if (mon == "*") "every month" else "month $mon"}"
            else -> "on day $dom or weekday $dow"
        }
        return "$timePart, $dayPart"
    }
}
