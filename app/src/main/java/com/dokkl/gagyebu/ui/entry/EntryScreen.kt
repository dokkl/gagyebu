package com.dokkl.gagyebu.ui.entry

import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.dokkl.gagyebu.ui.components.pressBounce
import com.dokkl.gagyebu.ui.components.toast
import com.dokkl.gagyebu.ui.components.confirmHaptic
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.components.CategoryEditorDialog
import com.dokkl.gagyebu.ui.components.TypeToggle
import com.dokkl.gagyebu.util.formatDayHeader
import com.dokkl.gagyebu.util.formatWon
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(
    onDone: () -> Unit,
    viewModel: EntryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val form = state.form
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val view = LocalView.current
    LaunchedEffect(form.doneMessage) {
        val message = form.doneMessage ?: return@LaunchedEffect
        view.confirmHaptic()
        view.toast(message)
        onDone()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEdit) "내역 수정" else "내역 추가") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                actions = {
                    if (state.isEdit) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "삭제")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TypeToggle(selected = form.type, onSelect = viewModel::onTypeChange)

            state.foreignLabel?.let { foreign ->
                Text(
                    "해외 결제 $foreign · 카드사에서 청구된 원화 금액을 입력해 주세요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            OutlinedTextField(
                value = form.amountText,
                onValueChange = viewModel::onAmountChange,
                label = { Text("금액") },
                suffix = { Text("원") },
                supportingText = {
                    form.amountText.toLongOrNull()?.let { Text(formatWon(it)) }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("카테고리", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.categories.forEach { category ->
                    FilterChip(
                        selected = form.categoryId == category.id,
                        onClick = { viewModel.onCategorySelect(category.id) },
                        label = { Text(listOf(category.emoji, category.name).filter { it.isNotBlank() }.joinToString(" ")) },
                    )
                }
                AssistChip(
                    onClick = viewModel::startNewCategory,
                    label = { Text("추가") },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }

            Text("결제수단", style = MaterialTheme.typography.labelLarge)
            val methods = if (form.type == TransactionType.EXPENSE) {
                PaymentMethod.entries
            } else {
                listOf(PaymentMethod.BANK, PaymentMethod.CASH)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = form.paymentMethod == null,
                    onClick = { viewModel.onPaymentMethodChange(null) },
                    label = { Text("선택 안 함") },
                )
                methods.forEach { method ->
                    FilterChip(
                        selected = form.paymentMethod == method,
                        onClick = { viewModel.onPaymentMethodChange(method) },
                        label = { Text(method.label) },
                    )
                }
            }

            // 할부는 신용카드(또는 미지정)일 때만
            val installmentAllowed = form.paymentMethod == null || form.paymentMethod == PaymentMethod.CREDIT_CARD
            if (form.type == TransactionType.EXPENSE && (installmentAllowed || state.lockedInstallmentLabel != null)) {
                val locked = state.lockedInstallmentLabel
                if (locked != null) {
                    Text(locked, style = MaterialTheme.typography.labelLarge)
                } else {
                    Text("할부", style = MaterialTheme.typography.labelLarge)
                    val options = (listOf(2, 3, 6, 10, 12, 24) + listOfNotNull(form.installmentMonths)).distinct().sorted()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = form.installmentMonths == null,
                            onClick = { viewModel.onInstallmentChange(null) },
                            label = { Text("일시불") },
                        )
                        options.forEach { months ->
                            FilterChip(
                                selected = form.installmentMonths == months,
                                onClick = { viewModel.onInstallmentChange(months) },
                                label = { Text("${months}개월") },
                            )
                        }
                    }
                }
            }

            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                Text("  ${formatDayHeader(form.date)}")
            }

            OutlinedTextField(
                value = form.merchant,
                onValueChange = viewModel::onMerchantChange,
                label = { Text(if (form.type == TransactionType.INCOME) "입금처 (선택)" else "사용처 (선택)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.memo,
                onValueChange = viewModel::onMemoChange,
                label = { Text("메모 (선택)") },
                modifier = Modifier.fillMaxWidth(),
            )

            form.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            val saveSource = remember { MutableInteractionSource() }
            Button(
                onClick = viewModel::save,
                interactionSource = saveSource,
                modifier = Modifier.fillMaxWidth().height(52.dp).pressBounce(saveSource),
            ) {
                Text("저장", style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = form.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        // DatePicker 는 UTC 자정 기준 millis 를 돌려준다
                        viewModel.onDateChange(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("취소") } },
        ) {
            DatePicker(state = pickerState)
        }
    }

    state.newCategory?.let { draft ->
        CategoryEditorDialog(
            title = if (form.type == TransactionType.EXPENSE) "지출 카테고리 추가" else "수입 카테고리 추가",
            name = draft.name,
            color = draft.color,
            emoji = draft.emoji,
            error = draft.error,
            onNameChange = viewModel::onNewCategoryNameChange,
            onColorChange = viewModel::onNewCategoryColorChange,
            onEmojiChange = viewModel::onNewCategoryEmojiChange,
            onSave = viewModel::saveNewCategory,
            onDismiss = viewModel::dismissNewCategory,
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("내역 삭제") },
            text = {
                Text(
                    if (state.lockedInstallmentLabel != null) "매월 나눠 기록된 할부 내역 전체가 삭제돼요."
                    else "이 내역을 삭제할까요?",
                )
            },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; viewModel.delete() }) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("취소") } },
        )
    }
}

