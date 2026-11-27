package com.ritikqrscanner.app.data

import com.ritikqrscanner.app.domain.qr.QrPayloadParser
import com.ritikqrscanner.app.domain.qr.QrPayloadType
import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {
    fun observeHistory(query: String, filter: String): Flow<List<HistoryItem>> = dao.observeHistory(
        escapedQuery = HistoryPrivacyPolicy.escapeLikeQuery(query.trim()),
        entryType = filter.takeIf { it == "Scanned" || it == "Generated" },
        pinnedOnly = filter == "Pinned"
    )

    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun add(content: String, format: String, type: String, business: Boolean = false): HistorySaveResult {
        if (!HistoryPrivacyPolicy.canStore(content, format)) return HistorySaveResult.SENSITIVE_SKIPPED
        return if (dao.insertUnlessConsecutiveDuplicate(HistoryItem(content = content, format = format, type = type, business = business))) {
            HistorySaveResult.SAVED
        } else {
            HistorySaveResult.DUPLICATE_SKIPPED
        }
    }

    suspend fun removePreviouslyStoredSensitiveEntries() {
        val sensitiveIds = dao.getAllOnce()
            .filterNot { HistoryPrivacyPolicy.canStore(it.content, it.format) }
            .map(HistoryItem::id)
        if (sensitiveIds.isNotEmpty()) dao.deleteByIds(sensitiveIds)
    }

    suspend fun update(item: HistoryItem) = dao.update(item)
    suspend fun delete(item: HistoryItem) = dao.delete(item)
    suspend fun clear() = dao.clearHistory()

    suspend fun prune(days: Int, limit: Int) {
        val cutoff = if (days > 0) System.currentTimeMillis() - days * 86_400_000L else null
        dao.prune(cutoff, limit)
    }
}

enum class HistorySaveResult {
    SAVED,
    SENSITIVE_SKIPPED,
    DUPLICATE_SKIPPED
}

object HistoryPrivacyPolicy {
    private val sensitiveTypes = setOf(
        QrPayloadType.WIFI,
        QrPayloadType.VCARD,
        QrPayloadType.EMAIL,
        QrPayloadType.TELEPHONE,
        QrPayloadType.SMS,
        QrPayloadType.UPI,
        QrPayloadType.CALENDAR
    )

    fun canStore(content: String, format: String): Boolean =
        QrPayloadParser.parse(content, format).type !in sensitiveTypes

    fun escapeLikeQuery(query: String): String = buildString(query.length) {
        query.forEach { character ->
            if (character == '\\' || character == '%' || character == '_') append('\\')
            append(character)
        }
    }
}
