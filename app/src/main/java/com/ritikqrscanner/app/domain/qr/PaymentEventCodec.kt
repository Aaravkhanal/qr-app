package com.ritikqrscanner.app.domain.qr

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal object PaymentEventCodec {
    private val paymentId = Regex("[A-Za-z0-9._-]+@[A-Za-z0-9._-]+")
    private val amount = Regex("[0-9]{1,12}(\\.[0-9]{1,2})?")
    private val timeZones by lazy { TimeZone.getAvailableIDs().toSet() }

    fun parseUpi(value: String): QrPayload.Upi {
        val invalid = QrPayload.Upi("")
        val uri = runCatching { URI(value) }.getOrNull() ?: return invalid
        if (!uri.scheme.equals("upi", true) || !uri.rawAuthority.equals("pay", true) ||
            !uri.rawPath.isNullOrEmpty() || uri.rawFragment != null
        ) return invalid
        val fields = linkedMapOf<String, String>()
        for (part in uri.rawQuery.orEmpty().split('&')) {
            val key = part.substringBefore('=').lowercase(Locale.ROOT)
            val decoded = runCatching {
                URLDecoder.decode(part.substringAfter('=', "").replace("+", "%2B"), "UTF-8")
            }.getOrNull() ?: return invalid
            if (!key.matches(Regex("[a-z0-9_]+")) || fields.put(key, decoded) != null ||
                decoded.any(Char::isISOControl)
            ) return invalid
        }
        return QrPayload.Upi(
            fields["pa"].orEmpty(), fields["pn"].orEmpty(), fields["am"].orEmpty(),
            fields["tn"].orEmpty(), fields["tr"].orEmpty(), fields["cu"] ?: "INR", value
        )
    }

    fun encode(payment: QrPayload.Upi): String = payment.scannedUri ?: listOf(
        "pa" to payment.id.trim(), "pn" to payment.payee.trim(), "am" to payment.amount.trim(),
        "tn" to payment.note, "tr" to payment.reference, "cu" to payment.currency
    ).filter { it.second.isNotEmpty() }.joinToString("&", prefix = "upi://pay?") { (key, value) ->
        "$key=${URLEncoder.encode(value, "UTF-8").replace("+", "%20")}"
    }

    fun validate(payment: QrPayload.Upi): List<String> = buildList {
        if (!paymentId.matches(payment.id.trim())) add("Enter a UPI ID such as name@bank.")
        val value = payment.amount.trim()
        if (value.isNotEmpty() && (!amount.matches(value) || value.toBigDecimal().signum() <= 0)) {
            add("Enter a positive amount with up to two decimal places.")
        }
        if (payment.currency != "INR") add("UPI payments must use INR.")
    }

    fun parseEvent(value: String): QrPayload.CalendarEvent {
        val lines = value.replace(Regex("\\r?\\n[ \\t]"), "").lines()
        val body = lines.dropWhile { !it.equals("BEGIN:VEVENT", true) }.drop(1)
        if (body.none { it.equals("END:VEVENT", true) }) return QrPayload.CalendarEvent("", "")
        val fields = body.takeWhile { !it.equals("END:VEVENT", true) }.filter { ':' in it }
            .associateBy { it.substringBefore(':').substringBefore(';').uppercase(Locale.ROOT) }
        fun field(key: String) = fields[key]?.substringAfter(':').orEmpty()
        fun zone(key: String) = fields[key]?.substringBefore(':')?.split(';')?.drop(1)
            ?.firstOrNull { it.startsWith("TZID=", true) }?.substringAfter('=')?.trim('"').orEmpty()
        fun text(key: String) = Regex("""\\([nN,;\\])""").replace(field(key)) {
            if (it.groupValues[1].equals("n", true)) "\n" else it.groupValues[1]
        }
        return QrPayload.CalendarEvent(text("SUMMARY"), field("DTSTART"), field("DTEND"),
            text("LOCATION"), text("DESCRIPTION"), zone("DTSTART"), zone("DTEND"))
    }

    fun encode(event: QrPayload.CalendarEvent): String = buildString {
        fun field(key: String, value: String) {
            if (value.isNotEmpty()) append(key).append(':').append(value).append("\r\n")
        }
        fun escape(value: String) = value.replace("\\", "\\\\").replace(";", "\\;")
            .replace(",", "\\,").replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\\n")
        append("BEGIN:VEVENT\r\n")
        field("SUMMARY", escape(event.title))
        fun dateKey(key: String, date: String, zone: String) = when {
            date.length == 8 -> "$key;VALUE=DATE"
            zone in timeZones -> "$key;TZID=$zone"
            else -> key
        }
        field(dateKey("DTSTART", event.start, event.startTimeZone), event.start)
        field(dateKey("DTEND", event.end, event.endTimeZone), event.end)
        field("LOCATION", escape(event.location))
        field("DESCRIPTION", escape(event.description))
        append("END:VEVENT")
    }

    fun eventTime(value: String, zone: String = ""): Long? {
        if (zone.isNotEmpty() && zone !in timeZones) return null
        val pattern = when {
            value.matches(Regex("[0-9]{8}")) -> "yyyyMMdd"
            value.matches(Regex("[0-9]{8}T[0-9]{6}Z")) -> "yyyyMMdd'T'HHmmss'Z'"
            value.matches(Regex("[0-9]{8}T[0-9]{6}")) -> "yyyyMMdd'T'HHmmss"
            else -> return null
        }
        return runCatching {
            SimpleDateFormat(pattern, Locale.ROOT).apply {
                isLenient = false
                if (value.endsWith('Z') || value.length == 8) timeZone = TimeZone.getTimeZone("UTC")
                else if (zone.isNotEmpty()) timeZone = TimeZone.getTimeZone(zone)
            }.parse(value)?.time
        }.getOrNull()
    }

    fun validate(event: QrPayload.CalendarEvent): List<String> = buildList {
        if (event.title.isBlank()) add("Enter an event title.")
        val start = eventTime(event.start, event.startTimeZone)
        if (start == null) add("Enter a valid event start date or time.")
        if (event.end.isNotEmpty()) {
            val end = eventTime(event.end, event.endTimeZone)
            if (end == null || (event.start.length == 8) != (event.end.length == 8) ||
                (start != null && end <= start)
            ) add("Enter an end date or time after the start.")
        }
    }
}
