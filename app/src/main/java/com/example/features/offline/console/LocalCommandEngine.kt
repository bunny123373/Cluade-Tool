package com.example.features.offline.console

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.StatFs
import android.util.Base64
import com.example.core.FileShareHelper
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class ConsoleEntry(
    val command: String,
    val output: String,
    val isError: Boolean = false,
    val id: Long = System.nanoTime()
)

data class SupportSnapshot(
    val deviceName: String,
    val androidVersion: String,
    val apiLevel: Int,
    val abi: String,
    val networkStatus: String,
    val freeStorage: String,
    val totalStorage: String,
    val appVersion: String
) {
    fun toPlainReport(): String = """
        Balu AI Tools — Device Support Report
        Device: $deviceName
        Android: $androidVersion (API $apiLevel)
        CPU ABI: $abi
        Network: $networkStatus
        Storage: $freeStorage free of $totalStorage
        App Version: $appVersion
        Privacy: Zero API keys or personal data included.
    """.trimIndent()
}

/**
 * 100% pure-Kotlin Google Play-compliant local command processor and diagnostics engine.
 * Executes safe built-in offline commands with zero arbitrary OS shell execution or DCL.
 */
object LocalCommandEngine {

    val quickCommands: List<Pair<String, String>> = listOf(
        "help" to "Help",
        "calc (24 * 15) + sqrt(144)" to "Calc",
        "uuid" to "UUID",
        "passgen 16" to "PassGen",
        "hash sha256 BaluAI" to "SHA-256",
        "base64 enc Balu AI Tools" to "Base64",
        "unit 100 km mi" to "Units",
        "timestamp" to "Time",
        "device-info" to "Device",
        "net-check" to "Net",
        "storage-info" to "Storage"
    )

    fun captureSupportSnapshot(context: Context): SupportSnapshot {
        val device = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "unknown" }

        val netStatus = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(network)
            when {
                caps == null -> "Offline (No active network)"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Connected • Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Connected • Mobile Data"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Connected • Ethernet"
                else -> "Connected"
            }
        }.getOrElse { "Status unavailable" }

        val (freeStr, totalStr) = runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            val free = stat.availableBlocksLong * stat.blockSizeLong
            val total = stat.blockCountLong * stat.blockSizeLong
            FileShareHelper.formatFileSize(free) to FileShareHelper.formatFileSize(total)
        }.getOrElse { "N/A" to "N/A" }

        val appVer = runCatching {
            val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
            pkg.versionName ?: "1.0.0"
        }.getOrElse { "1.0.0" }

        return SupportSnapshot(
            deviceName = device,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            abi = abi,
            networkStatus = netStatus,
            freeStorage = freeStr,
            totalStorage = totalStr,
            appVersion = appVer
        )
    }

    fun execute(rawCommand: String, context: Context? = null): ConsoleEntry {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            return ConsoleEntry(command = "", output = "Type `help` to list all offline local commands.", isError = false)
        }

        val spaceIdx = trimmed.indexOf(' ')
        val cmd = (if (spaceIdx == -1) trimmed else trimmed.substring(0, spaceIdx)).lowercase(Locale.US)
        val args = if (spaceIdx == -1) "" else trimmed.substring(spaceIdx + 1).trim()

        return when (cmd) {
            "help", "?" -> ConsoleEntry(
                command = trimmed,
                output = """
                    Available Local Offline Commands:
                    • calc <expr>            Math evaluator (+ - * / ^ () sqrt sin cos)
                    • base64 enc|dec <text>  Encode or decode Base64
                    • hash sha256|md5 <txt>  Generate cryptographic digest
                    • uuid                   Generate random UUID v4
                    • passgen [length]       Generate strong password (8–64 chars)
                    • json <raw_json>        Pretty-print & validate JSON
                    • url enc|dec <text>     URL encode or decode text
                    • wordcount <text>       Count words, chars, lines & reading time
                    • timestamp [epoch]      Current time or decode Unix epoch
                    • unit <val> <from> <to> Convert km/mi, kg/lb, c/f, mb/gb, cm/in
                    • device-info            Local Android device & CPU snapshot
                    • net-check              Local connectivity & transport check
                    • storage-info           Internal storage availability
                    • clear                  Clear terminal output
                """.trimIndent()
            )

            "calc", "math" -> {
                if (args.isBlank()) {
                    ConsoleEntry(trimmed, "Usage: calc (25 * 4) + sqrt(81)", isError = true)
                } else {
                    runCatching {
                        val value = MathExpressionParser(args).parse()
                        val formatted = if (value % 1.0 == 0.0 && value in -1e15..1e15) {
                            value.toLong().toString()
                        } else {
                            String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
                        }
                        ConsoleEntry(trimmed, "= $formatted")
                    }.getOrElse {
                        ConsoleEntry(trimmed, "Math error: ${it.message ?: "Invalid expression"}", isError = true)
                    }
                }
            }

            "base64", "b64" -> handleBase64(trimmed, args)
            "hash" -> handleHash(trimmed, args)
            "uuid" -> ConsoleEntry(trimmed, UUID.randomUUID().toString())
            "passgen" -> handlePassgen(trimmed, args)
            "json" -> handleJsonFormat(trimmed, args)
            "url" -> handleUrlCodec(trimmed, args)
            "wordcount", "wc" -> handleWordCount(trimmed, args)
            "timestamp", "time", "date" -> handleTimestamp(trimmed, args)
            "unit", "convert" -> handleUnitConversion(trimmed, args)

            "device-info", "device" -> {
                val out = if (context != null) {
                    val snap = captureSupportSnapshot(context)
                    "Device: ${snap.deviceName}\nAndroid: ${snap.androidVersion} (API ${snap.apiLevel})\nCPU ABI: ${snap.abi}\nApp Version: ${snap.appVersion}"
                } else {
                    "Device: ${Build.MANUFACTURER} ${Build.MODEL} • API ${Build.VERSION.SDK_INT}"
                }
                ConsoleEntry(trimmed, out)
            }

            "net-check", "net" -> {
                val out = if (context != null) {
                    captureSupportSnapshot(context).networkStatus
                } else {
                    "Network check requires Android context."
                }
                ConsoleEntry(trimmed, out)
            }

            "storage-info", "storage" -> {
                val out = if (context != null) {
                    val snap = captureSupportSnapshot(context)
                    "Available: ${snap.freeStorage}\nTotal: ${snap.totalStorage}"
                } else {
                    "Storage check requires Android context."
                }
                ConsoleEntry(trimmed, out)
            }

            else -> ConsoleEntry(
                command = trimmed,
                output = "Unknown local command '$cmd'. Type `help` to see all 14 built-in offline commands.",
                isError = true
            )
        }
    }

    private fun handleBase64(full: String, args: String): ConsoleEntry {
        val parts = args.split(" ", limit = 2)
        if (parts.size < 2) {
            return ConsoleEntry(full, "Usage: base64 enc <text>  OR  base64 dec <base64>", isError = true)
        }
        val mode = parts[0].lowercase(Locale.US)
        val payload = parts[1]
        return when (mode) {
            "enc", "encode" -> {
                val encoded = Base64.encodeToString(payload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                ConsoleEntry(full, encoded)
            }
            "dec", "decode" -> runCatching {
                val decoded = String(Base64.decode(payload, Base64.DEFAULT), Charsets.UTF_8)
                ConsoleEntry(full, decoded)
            }.getOrElse {
                ConsoleEntry(full, "Invalid Base64 input.", isError = true)
            }
            else -> ConsoleEntry(full, "Use 'enc' or 'dec': base64 enc Hello", isError = true)
        }
    }

    private fun handleHash(full: String, args: String): ConsoleEntry {
        val parts = args.split(" ", limit = 2)
        if (parts.size < 2) {
            return ConsoleEntry(full, "Usage: hash sha256 <text>  OR  hash md5 <text>", isError = true)
        }
        val algo = when (parts[0].lowercase(Locale.US)) {
            "sha256", "sha-256" -> "SHA-256"
            "sha1", "sha-1" -> "SHA-1"
            "md5" -> "MD5"
            else -> return ConsoleEntry(full, "Supported algorithms: sha256, sha1, md5", isError = true)
        }
        val digest = MessageDigest.getInstance(algo).digest(parts[1].toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return ConsoleEntry(full, "$algo:\n$hex")
    }

    private fun handlePassgen(full: String, args: String): ConsoleEntry {
        val len = args.toIntOrNull()?.coerceIn(8, 64) ?: 16
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*-_"
        val rng = SecureRandom()
        val generated = buildString(len) {
            repeat(len) { append(chars[rng.nextInt(chars.length)]) }
        }
        return ConsoleEntry(full, generated)
    }

    private fun handleJsonFormat(full: String, args: String): ConsoleEntry {
        if (args.isBlank()) {
            return ConsoleEntry(full, "Usage: json {\"name\":\"Balu\",\"offline\":true}", isError = true)
        }
        return runCatching {
            val trimmed = args.trim()
            val formatted = when {
                trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
                trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
                else -> error("JSON must start with { or [")
            }
            ConsoleEntry(full, formatted)
        }.getOrElse {
            ConsoleEntry(full, "Invalid JSON: ${it.message}", isError = true)
        }
    }

    private fun handleUrlCodec(full: String, args: String): ConsoleEntry {
        val parts = args.split(" ", limit = 2)
        if (parts.size < 2) {
            return ConsoleEntry(full, "Usage: url enc <text>  OR  url dec <text>", isError = true)
        }
        return when (parts[0].lowercase(Locale.US)) {
            "enc", "encode" -> ConsoleEntry(full, URLEncoder.encode(parts[1], "UTF-8"))
            "dec", "decode" -> runCatching {
                ConsoleEntry(full, URLDecoder.decode(parts[1], "UTF-8"))
            }.getOrElse {
                ConsoleEntry(full, "Invalid URL-encoded string.", isError = true)
            }
            else -> ConsoleEntry(full, "Use 'enc' or 'dec': url enc hello world", isError = true)
        }
    }

    private fun handleWordCount(full: String, args: String): ConsoleEntry {
        if (args.isBlank()) {
            return ConsoleEntry(full, "Usage: wordcount <paste your text here>", isError = true)
        }
        val words = args.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size
        val chars = args.length
        val noSpaceChars = args.count { !it.isWhitespace() }
        val lines = args.lines().size
        val readSec = ((words / 200.0) * 60.0).toInt().coerceAtLeast(1)
        return ConsoleEntry(
            full,
            "Words: $words • Characters: $chars ($noSpaceChars no-space)\nLines: $lines • Est. reading time: ~${readSec}s"
        )
    }

    private fun handleTimestamp(full: String, args: String): ConsoleEntry {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
        if (args.isBlank()) {
            val now = System.currentTimeMillis()
            return ConsoleEntry(full, "Local: ${fmt.format(Date(now))}\nEpoch (s): ${now / 1000}\nEpoch (ms): $now")
        }
        val raw = args.toLongOrNull()
            ?: return ConsoleEntry(full, "Usage: timestamp  OR  timestamp 1700000000", isError = true)
        val millis = if (raw < 10_000_000_000L) raw * 1000L else raw
        return ConsoleEntry(full, "Decoded: ${fmt.format(Date(millis))}\nEpoch (ms): $millis")
    }

    private fun handleUnitConversion(full: String, args: String): ConsoleEntry {
        val parts = args.split(Regex("\\s+"))
        if (parts.size != 3) {
            return ConsoleEntry(full, "Usage: unit <value> <from> <to> (e.g., unit 10 km mi, unit 37 c f)", isError = true)
        }
        val value = parts[0].toDoubleOrNull()
            ?: return ConsoleEntry(full, "Invalid number '${parts[0]}'.", isError = true)
        val from = parts[1].lowercase(Locale.US)
        val to = parts[2].lowercase(Locale.US)

        val result: Double? = when (from to to) {
            "km" to "mi" -> value * 0.621371
            "mi" to "km" -> value / 0.621371
            "m" to "ft" -> value * 3.28084
            "ft" to "m" -> value / 3.28084
            "cm" to "in" -> value / 2.54
            "in" to "cm" -> value * 2.54
            "kg" to "lb" -> value * 2.20462
            "lb" to "kg" -> value / 2.20462
            "c" to "f" -> (value * 9.0 / 5.0) + 32.0
            "f" to "c" -> (value - 32.0) * 5.0 / 9.0
            "mb" to "gb" -> value / 1024.0
            "gb" to "mb" -> value * 1024.0
            "kb" to "mb" -> value / 1024.0
            "mb" to "kb" -> value * 1024.0
            else -> null
        }

        return if (result != null) {
            val formatted = String.format(Locale.US, "%.4f", result).trimEnd('0').trimEnd('.')
            ConsoleEntry(full, "${parts[0]} $from = $formatted $to")
        } else {
            ConsoleEntry(
                full,
                "Unsupported conversion '$from -> $to'. Supported: km↔mi, m↔ft, cm↔in, kg↔lb, c↔f, kb↔mb↔gb.",
                isError = true
            )
        }
    }
}

/**
 * Pure-Kotlin recursive-descent arithmetic evaluator supporting +, -, *, /, ^, (), sqrt, sin, cos.
 */
private class MathExpressionParser(private val input: String) {
    private var pos = -1
    private var ch = 0

    private fun nextChar() {
        ch = if (++pos < input.length) input[pos].code else -1
    }

    private fun eat(charToEat: Int): Boolean {
        while (ch == ' '.code) nextChar()
        if (ch == charToEat) {
            nextChar()
            return true
        }
        return false
    }

    fun parse(): Double {
        nextChar()
        val x = parseExpression()
        if (pos < input.length) error("Unexpected '${ch.toChar()}'")
        return x
    }

    private fun parseExpression(): Double {
        var x = parseTerm()
        while (true) {
            when {
                eat('+'.code) -> x += parseTerm()
                eat('-'.code) -> x -= parseTerm()
                else -> return x
            }
        }
    }

    private fun parseTerm(): Double {
        var x = parseFactor()
        while (true) {
            when {
                eat('*'.code) -> x *= parseFactor()
                eat('/'.code) -> {
                    val d = parseFactor()
                    if (d == 0.0) error("Division by zero")
                    x /= d
                }
                else -> return x
            }
        }
    }

    private fun parseFactor(): Double {
        if (eat('+'.code)) return parseFactor()
        if (eat('-'.code)) return -parseFactor()

        var x: Double
        val startPos = pos
        if (eat('('.code)) {
            x = parseExpression()
            if (!eat(')'.code)) error("Missing closing ')'")
        } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
            while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
            x = input.substring(startPos, pos).toDouble()
        } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
            while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
            val func = input.substring(startPos, pos).lowercase(Locale.US)
            x = when (func) {
                "pi" -> Math.PI
                "e" -> Math.E
                else -> {
                    val arg = parseFactor()
                    when (func) {
                        "sqrt" -> sqrt(arg)
                        "sin" -> sin(Math.toRadians(arg))
                        "cos" -> cos(Math.toRadians(arg))
                        else -> error("Unknown function '$func'")
                    }
                }
            }
        } else {
            error("Unexpected character '${ch.toChar()}'")
        }

        if (eat('^'.code)) x = x.pow(parseFactor())
        return x
    }
}
