package com.dokkl.gagyebu.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 문자 앱에서 "공유 → 저금이 가계부"로 받은 텍스트를 가져오기 화면에 넘긴다 */
@Singleton
class SharedTextHolder @Inject constructor() {
    private val _text = MutableStateFlow<String?>(null)
    val text: StateFlow<String?> = _text.asStateFlow()

    fun offer(value: String) { _text.value = value }

    fun consume(): String? = _text.value.also { _text.value = null }
}
