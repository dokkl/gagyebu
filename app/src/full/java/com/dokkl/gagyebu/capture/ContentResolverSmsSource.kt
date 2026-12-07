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
 * 결제 문자인지는 호출하는 쪽(ImportAnalyzer)에서 판별하고, 결제가 아닌 문자는 저장하지 않는다.
 */
class ContentResolverSmsSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : SmsSource {

    override val isAvailable: Boolean = true
    override val permission: String = Manifest.permission.READ_SMS

    private val zone: ZoneId = ZoneId.systemDefault()

    override suspend fun read(fromMillis: Long, toMillis: Long): List<RawMessage> = withContext(Dispatchers.IO) {
        readSms(fromMillis, toMillis) + readMms(fromMillis, toMillis)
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
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SmsSourceModule {
    @Binds
    abstract fun bindSmsSource(impl: ContentResolverSmsSource): SmsSource
}
