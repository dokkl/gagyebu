package com.dokkl.gagyebu.capture

import android.Manifest
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * 문자 저장소에서 받은 문자를 읽는다.
 *
 * 국내 카드사 문자는 "[Web발신]" 장문(LMS)이 많은데, 장문은 SMS 가 아니라 MMS 저장소에 들어간다.
 * 그래서 SMS 와 MMS 를 둘 다 읽어야 결제 문자를 놓치지 않는다.
 * - SMS date: 밀리초 / MMS date: 초 단위
 * - MMS 본문은 part 테이블의 text/plain 파트에 있다
 *
 * 요즘 카드사 승인 알림은 채팅+(RCS)로 오는데, 삼성 메시지는 이를 전용 저장소에 따로 둔다 (readRcs).
 *
 * 결제 문자인지는 호출하는 쪽(ImportAnalyzer)에서 판별하고, 결제가 아닌 문자는 저장하지 않는다.
 */
class ContentResolverSmsSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : SmsSource {

    override val isAvailable: Boolean = true
    override val permission: String = Manifest.permission.READ_SMS

    private val zone: ZoneId = ZoneId.systemDefault()

    override suspend fun read(fromMillis: Long, toMillis: Long): List<RawMessage> = withContext(Dispatchers.IO) {
        lastNote = null
        readSms(fromMillis, toMillis) + readMms(fromMillis, toMillis) + readRcs(fromMillis, toMillis)
    }

    @Volatile
    override var lastNote: String? = null
        private set

    /**
     * 삼성 메시지의 채팅+(RCS) 메시지. 표준 문자 저장소가 아니라 삼성 전용 저장소(content://im/chat)에 있다.
     * 공개 문서가 없어 열 이름을 실행 중에 찾고, 읽지 못하면 이유를 [lastNote] 에 남긴 채 빈 목록을 돌려준다.
     * (삼성이 아닌 기기에는 이 저장소가 없다)
     */
    private fun readRcs(fromMillis: Long, toMillis: Long): List<RawMessage> {
        val result = mutableListOf<RawMessage>()
        runCatching {
            val cursor = context.contentResolver.query(RCS_CHAT_URI, null, null, null, null)
            if (cursor == null) {
                lastNote = "채팅+ 저장소가 없어요 (삼성 메시지가 아닌 기기)"
                return@runCatching
            }
            cursor.use {
                val names = it.columnNames.toList()
                val bodyIdx = BODY_COLUMNS.firstNotNullOfOrNull { c -> names.indexOf(c).takeIf { i -> i >= 0 } }
                val dateIdx = DATE_COLUMNS.firstNotNullOfOrNull { c -> names.indexOf(c).takeIf { i -> i >= 0 } }
                if (bodyIdx == null || dateIdx == null) {
                    lastNote = "채팅+ 저장소 형식을 몰라요. 열: ${names.joinToString(",").take(300)}"
                    return@runCatching
                }
                while (it.moveToNext()) {
                    var date = it.getLong(dateIdx)
                    if (date in 1 until SECONDS_LIMIT) date *= 1000 // 초 단위로 저장된 경우
                    if (date !in fromMillis..toMillis) continue
                    val body = it.getString(bodyIdx)?.takeIf { b -> b.isNotBlank() } ?: continue
                    result += RawMessage(RcsBody.toPlainText(body), toDateTime(date), isRcs = true, original = body)
                }
            }
        }.onFailure { e -> lastNote = "채팅+ 메시지를 읽지 못했어요: ${e::class.simpleName} ${e.message.orEmpty().take(120)}" }
        return result
    }

    private fun readSms(fromMillis: Long, toMillis: Long): List<RawMessage> {
        val result = mutableListOf<RawMessage>()
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} BETWEEN ? AND ?",
            arrayOf(fromMillis.toString(), toMillis.toString()),
            "${Telephony.Sms.DATE} ASC",
        )?.use { cursor ->
            val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (cursor.moveToNext()) {
                val body = cursor.getString(bodyIdx) ?: continue
                result += RawMessage(body, toDateTime(cursor.getLong(dateIdx)))
            }
        }
        return result
    }

    private fun readMms(fromMillis: Long, toMillis: Long): List<RawMessage> {
        val result = mutableListOf<RawMessage>()
        context.contentResolver.query(
            Telephony.Mms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Mms._ID, Telephony.Mms.DATE),
            "${Telephony.Mms.DATE} BETWEEN ? AND ?",
            arrayOf((fromMillis / 1000).toString(), (toMillis / 1000).toString()),
            "${Telephony.Mms.DATE} ASC",
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(Telephony.Mms._ID)
            val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.DATE)
            while (cursor.moveToNext()) {
                val body = readMmsText(cursor.getLong(idIdx)) ?: continue
                result += RawMessage(body, toDateTime(cursor.getLong(dateIdx) * 1000), isMms = true)
            }
        }
        return result
    }

    private fun readMmsText(mmsId: Long): String? {
        val parts = mutableListOf<String>()
        context.contentResolver.query(
            MMS_PART_URI,
            arrayOf(Telephony.Mms.Part._ID, Telephony.Mms.Part.CONTENT_TYPE, Telephony.Mms.Part._DATA, Telephony.Mms.Part.TEXT),
            "${Telephony.Mms.Part.MSG_ID} = ?",
            arrayOf(mmsId.toString()),
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.Part._ID)
            val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.Part.CONTENT_TYPE)
            val dataIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.Part._DATA)
            val textIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.Part.TEXT)
            while (cursor.moveToNext()) {
                if (cursor.getString(typeIdx) != "text/plain") continue
                val text = if (cursor.getString(dataIdx) != null) {
                    // 긴 본문은 파일로 저장되어 있다
                    val partUri = Uri.withAppendedPath(MMS_PART_URI, cursor.getLong(idIdx).toString())
                    runCatching {
                        context.contentResolver.openInputStream(partUri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    }.getOrNull()
                } else {
                    cursor.getString(textIdx)
                }
                text?.let { parts += it }
            }
        }
        return parts.joinToString("\n").ifBlank { null }
    }

    private fun toDateTime(millis: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)

    private companion object {
        val MMS_PART_URI: Uri = Uri.parse("content://mms/part")
        val RCS_CHAT_URI: Uri = Uri.parse("content://im/chat")
        val BODY_COLUMNS = listOf("body", "content", "text", "message")
        val DATE_COLUMNS = listOf("date", "date_sent", "inserted_timestamp", "timestamp")
        /** 이보다 작으면 밀리초가 아니라 초로 본다 (10^11 ms = 1973년) */
        const val SECONDS_LIMIT = 100_000_000_000L
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SmsSourceModule {
    @Binds
    abstract fun bindSmsSource(impl: ContentResolverSmsSource): SmsSource
}
