package com.dokkl.gagyebu.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** 불러온 모델 파일이 있으면 그것을, 없으면 Gemini Nano 를 쓰는지 확인한다. */
class CompositeAiTest {

    private class FakeLocal(override val isSupported: Boolean, var name: String?) : LocalModel {
        override fun modelName() = name
        override fun delete() { name = null }
        override suspend fun generate(prompt: String): String? = "local"
    }

    private class FakeNano(private val status: AiStatus) : OnDeviceAi {
        override suspend fun status() = status
        override suspend fun download() = false
        override suspend fun generate(prompt: String): String? = "nano"
    }

    /** 모델 파일이 있으면 Nano 를 지원하지 않는 기기에서도 쓸 수 있다 */
    @Test
    fun localModelWins() = runBlocking {
        val ai = CompositeAi(FakeLocal(true, "gemma.litertlm"), FakeNano(AiStatus.UNAVAILABLE))
        assertEquals(AiStatus.AVAILABLE, ai.status())
        assertEquals("local", ai.generate("q"))
    }

    /** 모델 파일이 없으면 Nano 의 상태와 답을 그대로 따른다 */
    @Test
    fun fallsBackToNano() = runBlocking {
        val local = FakeLocal(true, "gemma.litertlm")
        val ai = CompositeAi(local, FakeNano(AiStatus.AVAILABLE))
        local.delete()
        assertEquals(AiStatus.AVAILABLE, ai.status())
        assertEquals("nano", ai.generate("q"))
        assertEquals(AiStatus.UNAVAILABLE, CompositeAi(FakeLocal(true, null), FakeNano(AiStatus.UNAVAILABLE)).status())
    }

    /** play 빌드는 파일이 있어도 쓰지 않는다 */
    @Test
    fun unsupportedBuildIgnoresLocal() = runBlocking {
        val ai = CompositeAi(FakeLocal(false, "gemma.litertlm"), FakeNano(AiStatus.UNAVAILABLE))
        assertEquals(AiStatus.UNAVAILABLE, ai.status())
    }
}
