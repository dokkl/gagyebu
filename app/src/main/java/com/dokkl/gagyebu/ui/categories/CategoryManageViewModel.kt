package com.dokkl.gagyebu.ui.categories

import com.dokkl.gagyebu.domain.CategoryEmoji
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.repository.CategoryRepository
import com.dokkl.gagyebu.data.repository.CategoryWithCount
import com.dokkl.gagyebu.domain.CategoryRules
import com.dokkl.gagyebu.domain.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 추가·편집 대화상자. id 가 null 이면 새 카테고리 */
data class EditorState(
    val id: Long?,
    val name: String,
    val color: Long,
    val emoji: String = CategoryEmoji.DEFAULT,
    /** 사용자가 이모지를 직접 골랐는지. 안 골랐으면 이름을 입력할 때마다 이모지를 추천해 바꾼다 */
    val emojiPicked: Boolean = false,
    val error: String? = null,
)

/** 삭제 대화상자. 내역이 있으면 옮길 카테고리(targetId)를 골라야 한다 */
data class DeletionState(
    val category: CategoryEntity,
    val usageCount: Int,
    val candidates: List<CategoryEntity>,
    val targetId: Long? = null,
)

data class CategoryManageUiState(
    val type: TransactionType = TransactionType.EXPENSE,
    val items: List<CategoryWithCount> = emptyList(),
    val editor: EditorState? = null,
    val deletion: DeletionState? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoryManageViewModel @Inject constructor(
    private val repository: CategoryRepository,
) : ViewModel() {

    private val type = MutableStateFlow(TransactionType.EXPENSE)
    private val editor = MutableStateFlow<EditorState?>(null)
    private val deletion = MutableStateFlow<DeletionState?>(null)

    val uiState: StateFlow<CategoryManageUiState> = combine(
        type.flatMapLatest { repository.observeWithCounts(it) },
        type,
        editor,
        deletion,
    ) { items, t, e, d -> CategoryManageUiState(t, items, e, d) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryManageUiState())

    private val items: List<CategoryWithCount> get() = uiState.value.items

    fun onTypeChange(value: TransactionType) {
        type.value = value
        editor.value = null
        deletion.value = null
    }

    // ---------- 추가·편집 ----------

    fun startAdd() {
        editor.value = EditorState(id = null, name = "", color = CategoryRules.suggestColor(items.map { it.category.color }))
    }

    fun startEdit(category: CategoryEntity) {
        editor.value = EditorState(
            id = category.id, name = category.name, color = category.color,
            emoji = category.emoji.ifBlank { CategoryEmoji.suggest(category.name) }, emojiPicked = category.emoji.isNotBlank(),
        )
    }

    fun onEditorNameChange(name: String) = editor.update {
        it?.copy(name = name, error = null, emoji = if (it.emojiPicked) it.emoji else CategoryEmoji.suggest(name))
    }
    fun onEditorEmojiChange(emoji: String) = editor.update { it?.copy(emoji = emoji, emojiPicked = true) }
    fun onEditorColorChange(color: Long) = editor.update { it?.copy(color = color) }
    fun dismissEditor() { editor.value = null }

    fun saveEditor() {
        val e = editor.value ?: return
        val otherNames = items.filter { it.category.id != e.id }.map { it.category.name }
        CategoryRules.validateName(e.name, otherNames)?.let { error ->
            editor.update { it?.copy(error = error) }
            return
        }
        viewModelScope.launch {
            if (e.id == null) {
                repository.add(e.name, type.value, e.color, e.emoji)
            } else {
                items.firstOrNull { it.category.id == e.id }?.category?.let {
                    repository.update(it.copy(name = e.name, color = e.color, emoji = e.emoji))
                }
            }
            editor.value = null
        }
    }

    // ---------- 순서 ----------

    fun move(from: Int, to: Int) {
        val reordered = CategoryRules.move(items.map { it.category.id }, from, to)
        viewModelScope.launch { repository.reorder(reordered) }
    }

    // ---------- 삭제 ----------

    fun requestDelete() {
        val id = editor.value?.id ?: return
        val target = items.firstOrNull { it.category.id == id }?.category ?: return
        if (items.size <= 1) {
            editor.update { it?.copy(error = "카테고리는 최소 1개 있어야 합니다") }
            return
        }
        viewModelScope.launch {
            val candidates = items.map { it.category }.filter { it.id != id }
            deletion.value = DeletionState(
                category = target,
                usageCount = repository.usageCount(id),
                candidates = candidates,
                // '기타'가 있으면 기본으로 골라 둔다
                targetId = candidates.firstOrNull { it.name.startsWith("기타") }?.id,
            )
            editor.value = null
        }
    }

    fun onDeleteTargetChange(id: Long) = deletion.update { it?.copy(targetId = id) }
    fun dismissDeletion() { deletion.value = null }

    fun confirmDelete() {
        val d = deletion.value ?: return
        if (d.usageCount > 0 && d.targetId == null) return
        viewModelScope.launch {
            repository.delete(d.category, moveTo = if (d.usageCount > 0) d.targetId else null)
            deletion.value = null
        }
    }
}
