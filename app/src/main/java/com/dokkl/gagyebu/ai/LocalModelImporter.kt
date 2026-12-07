package com.dokkl.gagyebu.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * 사용자가 고른 모델 파일을 앱 전용 저장공간으로 복사한다 (실행기가 파일 경로를 요구한다).
 * 모델은 하나만 둔다: 새로 불러오면 이전 것은 지운다.
 */
class LocalModelImporter @Inject constructor(@ApplicationContext private val context: Context) {

    sealed interface Result {
        data class Done(val name: String) : Result
        data class Failed(val reason: String) : Result
    }

    suspend fun import(uri: Uri, onProgress: (copied: Long, total: Long) -> Unit): Result = withContext(Dispatchers.IO) {
        val (name, size) = describe(uri)
        if (name == null || !name.endsWith(LocalModelFiles.SUFFIX)) {
            return@withContext Result.Failed("${LocalModelFiles.SUFFIX} 파일을 골라 주세요. (고른 파일: ${name ?: "알 수 없음"})")
        }
        val dir = File(context.filesDir, LocalModelFiles.DIR).apply { mkdirs() }
        if (size > 0 && dir.usableSpace < size + SPACE_MARGIN) {
            return@withContext Result.Failed("저장 공간이 부족해요. ${size / MB}MB 이상 비워 주세요.")
        }
        val temp = File(dir, "$name.part")
        runCatching {
            dir.listFiles()?.forEach { it.delete() }
            context.contentResolver.openInputStream(uri)!!.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(1 shl 20)
                    var copied = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        copied += n
                        onProgress(copied, size)
                    }
                }
            }
            check(temp.renameTo(File(dir, name))) { "파일 이름을 바꾸지 못했어요" }
            Result.Done(name)
        }.getOrElse { e ->
            temp.delete()
            Result.Failed("불러오지 못했어요: ${e.message ?: e::class.simpleName}")
        }
    }

    private fun describe(uri: Uri): Pair<String?, Long> =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) to (if (c.isNull(1)) 0L else c.getLong(1)) else null
        } ?: (uri.lastPathSegment?.substringAfterLast('/') to 0L)

    private companion object {
        const val MB = 1024 * 1024L
        const val SPACE_MARGIN = 200 * MB
    }
}
