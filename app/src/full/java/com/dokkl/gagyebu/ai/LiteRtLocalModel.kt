package com.dokkl.gagyebu.ai

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * LiteRT-LM 으로 모델 파일(.litertlm, 예: Gemma 3 1B)을 앱 안에서 돌린다.
 * - 모델은 앱 전용 저장공간의 ai-model 폴더에 하나만 둔다
 * - 엔진은 처음 쓸 때 만든다 (몇 초 걸리고 메모리를 1GB 안팎 쓴다). 한 번에 한 요청만 처리한다
 * - 실패는 모두 null 로 돌려준다: 앱은 AI 없이도 그대로 동작해야 한다
 */
@Singleton
class LiteRtLocalModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocalModel {
    override val isSupported: Boolean = true

    private val dir: File get() = File(context.filesDir, LocalModelFiles.DIR)
    private val mutex = Mutex()
    private var engine: Engine? = null
    private var enginePath: String? = null

    private fun modelFile(): File? = dir.listFiles()?.firstOrNull { it.name.endsWith(LocalModelFiles.SUFFIX) && it.length() > 0 }

    override fun modelName(): String? = modelFile()?.name

    override fun modelSize(): Long = modelFile()?.length() ?: 0

    @Volatile private var error: String? = null
    override fun lastError(): String? = error

    private fun describe(step: String, t: Throwable) = "$step: ${t::class.simpleName}: ${t.message?.take(300)}"

    override fun delete() {
        closeEngine()
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun closeEngine() {
        runCatching { engine?.close() }
        engine = null
        enginePath = null
    }

    override suspend fun generate(prompt: String): String? = withContext(Dispatchers.Default) {
        mutex.withLock {
            runCatching {
                val e = engine() ?: return@runCatching null
                error = null
                // 분류·추출용: 낮은 온도로 같은 입력에 같은 답이 나오게 한다. 대화는 매번 새로 만들어 앞 질문이 섞이지 않게 한다
                e.createConversation(ConversationConfig(samplerConfig = SamplerConfig(topK = 5, topP = 0.9, temperature = 0.1)))
                    .use { it.sendMessage(prompt).toString() }
            }.onFailure { Log.w(TAG, "모델 실행 실패", it); error = describe("실행", it) }.getOrNull()
        }
    }

    private fun engine(): Engine? {
        val file = modelFile() ?: return null
        if (engine != null && enginePath == file.path) return engine
        closeEngine()
        val errors = mutableListOf<String>()
        // GPU 가 빠르지만 기기·모델에 따라 실패할 수 있어, 안 되면 CPU 로 다시 시도한다
        val created = listOf(Backend.GPU(), Backend.CPU()).firstNotNullOfOrNull { backend ->
            runCatching {
                Engine(EngineConfig(modelPath = file.path, backend = backend, cacheDir = context.cacheDir.path)).also { it.initialize() }
            }.onFailure {
                Log.w(TAG, "엔진 초기화 실패: $backend", it)
                errors += describe("${backend::class.simpleName} 초기화", it)
            }.getOrNull()
        }
        if (created == null) error = errors.joinToString("\n")
        engine = created
        enginePath = file.path.takeIf { created != null }
        return created
    }

    private companion object {
        const val TAG = "LocalModel"
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LocalModelModule {
    @Binds
    abstract fun bindLocalModel(impl: LiteRtLocalModel): LocalModel
}
