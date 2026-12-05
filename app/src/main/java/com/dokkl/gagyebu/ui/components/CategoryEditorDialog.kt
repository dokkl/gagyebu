package com.dokkl.gagyebu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dokkl.gagyebu.domain.CategoryEmoji
import com.dokkl.gagyebu.domain.CategoryRules

/**
 * 카테고리 이름·이모지·색 입력 창. 카테고리 관리 화면과 입력 화면(바로 추가)이 같이 쓴다.
 * @param onDelete null 이면 삭제 버튼을 숨긴다 (새로 추가할 때)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorDialog(
    title: String,
    name: String,
    color: Long,
    emoji: String,
    error: String?,
    onNameChange: (String) -> Unit,
    onColorChange: (Long) -> Unit,
    onEmojiChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CategoryBadge(emoji, color, size = 48.dp)
                    Text(name.trim().ifEmpty { "새 카테고리" }, style = MaterialTheme.typography.titleMedium)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("이름") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = { Text(error ?: "${name.trim().length}/${CategoryRules.MAX_NAME_LENGTH}") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("이모지", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CategoryEmoji.CHOICES.forEach { option ->
                        val selected = option == emoji
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    if (selected) Color(color).copy(alpha = 0.3f) else Color.Transparent,
                                    CircleShape,
                                )
                                .then(
                                    if (selected) Modifier.border(2.dp, Color(color), CircleShape) else Modifier,
                                )
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { onEmojiChange(option) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(option, fontSize = 20.sp)
                        }
                    }
                }
                Text("색상", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CategoryRules.PALETTE.forEach { option ->
                        val selected = option == color
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(option), CircleShape)
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier,
                                )
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { onColorChange(option) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) // 파스텔 위라 흰색보다 진한 색이 잘 보인다
                            Icon(Icons.Filled.Check, contentDescription = "선택됨", tint = Color(0xFF2E211D))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Text("저장") } },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("삭제", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("취소") }
            }
        },
    )
}
