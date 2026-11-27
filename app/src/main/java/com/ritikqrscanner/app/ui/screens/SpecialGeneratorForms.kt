package com.ritikqrscanner.app.ui.screens

import android.net.Uri
import com.ritikqrscanner.app.domain.qr.QrPayload
import com.ritikqrscanner.app.domain.qr.QrPayloadEncoder
import com.ritikqrscanner.app.domain.qr.QrPayloadValidator
import org.json.JSONObject

internal class SpecialGeneratorForm(
    val fields: List<String>,
    private val payload: ((Int) -> String) -> QrPayload
) {
    fun build(values: List<String>) = payload { values.getOrElse(it) { "" }.trim() }
}

internal fun specialGeneratorForm(type: String, business: Boolean): SpecialGeneratorForm? = when (type) {
    "BusinessCard" -> SpecialGeneratorForm(listOf(
        "Full name", "Company", "Job title", "Website", "Phones (comma-separated)",
        "Emails (comma-separated)", "Address"
    )) {
        val phones = it(4).split(',').map(String::trim).filter(String::isNotEmpty)
        val emails = it(5).split(',').map(String::trim).filter(String::isNotEmpty)
        QrPayload.VCard(it(0), phones.firstOrNull().orEmpty(), emails.firstOrNull().orEmpty(), it(3),
            company = it(1), jobTitle = it(2), address = it(6),
            otherPhones = phones.drop(1), otherEmails = emails.drop(1))
    }
    "UPI" -> if (business) {
        SpecialGeneratorForm(listOf("Payee name", "UPI ID", "Fixed amount (INR)", "Payment note", "Invoice reference")) {
            if (it(0).isBlank() || it(2).isBlank()) QrPayload.PlainText("")
            else QrPayload.Upi(it(1), it(0), it(2), it(3), it(4))
        }
    } else {
        SpecialGeneratorForm(listOf("UPI ID", "Amount (INR, optional)", "Note (optional)")) {
            QrPayload.Upi(it(0), amount = it(1), note = it(2))
        }
    }
    "Calendar" -> SpecialGeneratorForm(listOf(
        "Event title", "Start (YYYY-MM-DD or YYYY-MM-DD HH:MM)",
        "End (optional, same format)", "Location (optional)"
    )) {
        QrPayload.CalendarEvent(it(0), calendarDate(it(1)), calendarDate(it(2)), it(3))
    }
    "Social", "Menu", "Review", "Feedback", "App" -> {
        val label = when (type) {
            "Social" -> if (business) "Existing link hub URL" else "Social profile or chat URL"
            "Menu" -> "Menu page or PDF URL"
            "Review" -> "Google review URL"
            "Feedback" -> "Feedback form URL"
            else -> "Play Store or App Store URL"
        }
        SpecialGeneratorForm(listOf(label)) { QrPayload.Url(it(0)) }
    }
    "Ticket" -> SpecialGeneratorForm(listOf("Event name", "Attendee ID", "Event date (YYYY-MM-DD)")) {
        if (it(0).isBlank() || it(1).isBlank() ||
            !it(2).matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) ||
            !QrPayloadValidator.validate(QrPayload.CalendarEvent(it(0), calendarDate(it(2)))).isValid
        ) QrPayload.PlainText("")
        else QrPayload.PlainText(JSONObject().put("event", it(0)).put("attendeeId", it(1)).put("date", it(2)).toString())
    }
    "UTM" -> SpecialGeneratorForm(listOf("Website URL", "Source", "Medium", "Campaign", "Content (optional)", "Term (optional)")) {
        val url = QrPayload.Url(it(0))
        if (!QrPayloadValidator.validate(url).isValid) url
        else if ((1..3).any { index -> it(index).isBlank() }) QrPayload.PlainText("")
        else {
            val original = Uri.parse(QrPayloadEncoder.encode(url))
            val builder = original.buildUpon().clearQuery()
            val tags = listOf("utm_source", "utm_medium", "utm_campaign", "utm_content", "utm_term")
            original.queryParameterNames.filterNot { key -> key in tags }.forEach { key ->
                original.getQueryParameters(key).forEach { value -> builder.appendQueryParameter(key, value) }
            }
            tags.forEachIndexed { index, key ->
                it(index + 1).takeIf(String::isNotBlank)?.let { value -> builder.appendQueryParameter(key, value) }
            }
            QrPayload.Url(builder.build().toString())
        }
    }
    else -> null
}

private fun calendarDate(value: String): String = when {
    value.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) -> value.replace("-", "")
    value.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}")) ->
        value.replace("-", "").replace(" ", "T").replace(":", "") + "00"
    else -> value
}
