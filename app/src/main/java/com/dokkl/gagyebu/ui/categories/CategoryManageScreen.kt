package com.dokkl.gagyebu.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.data.repository.CategoryWithCount
import com.dokkl.gagyebu.domain.CategoryRules
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.components.TypeToggle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManageScreen(
    onBack: () -> Unit,
    viewModel: CategoryManageViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("카테고리 관리") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::startAdd,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("추가") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item {
                TypeToggle(
                    selected = state.type,
                    onSelect = viewModel::onTypeChange,
                    modifier = Modifier.padding(16.dp),
                )
                Text(
                    "카테고리를 누르면 이름·색을 바꾸거나 삭제할 수 있습니다. 화살표로 순서를 바꿉니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            itemsIndexed(state.items, key = { _, item -> item.category.id }) { index, item ->
                CategoryManageRow(
                    item = item,
                    canMoveUp = index > 0,
                    canMoveDown = index < state.items.lastIndex,
                    onMoveUp = { viewModel.move(index, index - 1) },
                    onMoveDown = { viewModel.move(index, index + 1) },
                    onClick = { viewModel.startEdit(item.category) },
                )
                HorizontalDivider()
            }
        }
    }

    state.editor?.let { editor ->
        EditorDialog(
            editor = editor,
            type = state.type,
            onNameChange = viewModel::onEditorNameChange,
            onColorChange = viewModel::onEditorColorChange,
            onSave = viewModel::saveEditor,
            onDelete = viewModel::requestDelete,
            onDismiss = viewModel::dismissEditor,
        )
    }
    state.deletion?.let { deletion ->
        DeleteDialog(
            deletion = deletion,
            onTargetChange = viewModel::onDeleteTargetChange,
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDeletion,
        )
    }
}

@Composable
private fun CategoryManageRow(
    item: CategoryWithCount,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "${item.category.name} 편집", onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(16.dp).background(Color(item.category.color), CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.category.name)
            Text(
                "내역 ${item.usageCount}건",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "${item.category.name} 위로")
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "${item.category.name} 아래로")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorDialog(
    editor: EditorState,
    type: TransactionType,
    onNameChange: (String) -> Unit,
    onColorChange: (Long) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val typeLabel = if (type == TransactionType.EXPENSE) "지출" else "수입"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editor.id == null) "$typeLabel 카테고리 추가" else "카테고리 편집") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = editor.name,
                    onValueChange = onNameChange,
                    label = { Text("이름") },
                    singleLine = true,
                    isError = editor.error != null,
                    supportingText = {
                        Text(editor.error ?: "${editor.name.trim().length}/${CategoryRules.MAX_NAME_LENGTH}")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("색상", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CategoryRules.PALETTE.forEach { color ->
                        val selected = color == editor.color
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(color), CircleShape)
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier,
                                )
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { onColorChange(color) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Filled.Check, contentDescription = "선택됨", tint = Color.White)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Text("저장") } },
        dismissButton = {
            Row {
                if (editor.id != null) {
                    TextButton(onClick = onDelete) {
                        Text("삭제", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("취소") }
            }
        },
    )
}

@Composable
private fun DeleteDialog(
    deletion: DeletionState,
    onTargetChange: (Long) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val name = deletion.category.name
    val needsTarget = deletion.usageCount > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("'$name' 삭제") },
        text = {
            if (!needsTarget) {
                Text("이 카테고리를 삭제할까요?")
            } else {
                Column {
                    Text("내역 ${deletion.usageCount}건이 있습니다. 내역을 옮길 카테고리를 고르세요.")
                    Spacer(Modifier.padding(top = 8.dp))
                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        deletion.candidates.forEach { candidate ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = deletion.targetId == candidate.id,
                                        role = Role.RadioButton,
                                        onClick = { onTargetChange(candidate.id) },
                                    )
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = deletion.targetId == candidate.id, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.size(10.dp).background(Color(candidate.color), CircleShape))
                                Spacer(Modifier.width(8.dp))
                                Text(candidate.name)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !needsTarget || deletion.targetId != null) {
                Text(if (needsTarget) "옮기고 삭제" else "삭제", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}
