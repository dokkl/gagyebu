package com.dokkl.gagyebu.ui.importer

import androidx.compose.ui.Alignment
import com.dokkl.gagyebu.ui.components.MascotMood
import com.dokkl.gagyebu.ui.components.Mascot
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.dokkl.gagyebu.capture.ParsedPayment
import com.dokkl.gagyebu.capture.RawMessage
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.ui.components.CardMethodRow
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.theme.ExpenseColor
import com.dokkl.gagyebu.ui.theme.IncomeColor
import com.dokkl.gagyebu.util.formatWon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("yyyy.M.d")
private val timeFormatter = DateTimeFormatter.ofPattern("M/d HH:mm")
private const val PREVIEW_LIMIT = 50

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    onBack: () -> Unit,
    onOpenInbox: () -> Unit,
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cardMethods by viewModel.cardMethods.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSmsDisclosure by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.scanSms() else viewModel.onPermissionDenied()
    }

    fun startSmsScan() {
        val permission = state.smsPermission
        if (permission == null || ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            viewModel.scanSms()
        } else {
            showSmsDisclosure = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("지난 문자 가져오기") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.working) LinearProgressIndicator(Modifier.fillMaxWidth())

            state.result?.let { result ->
                ResultCard(result, onOpenInbox)
            }

            state.preview?.let { preview ->
                PreviewCard(
                    preview, working = state.working, onSave = viewModel::saveAll,
                    cardMethods = cardMethods, onCardMethod = viewModel::setCardMethod,
                )
            }

            if (state.smsAvailable) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("문자에서 가져오기", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "기간 안에 받은 문자 중 결제 문자만 골라 확인 대기함에 넣어요. 결제가 아닌 문자는 저장하지 않아요.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DateButton("시작", state.from, viewModel::onFromChange, Modifier.weight(1f))
                            DateButton("끝", state.to, viewModel::onToChange, Modifier.weight(1f))
                        }
                        Button(onClick = ::startSmsScan, enabled = !state.working, modifier = Modifier.fillMaxWidth()) {
                            Text("문자 검색")
                        }
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("붙여넣기로 가져오기", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "문자 앱에서 결제 문자를 여러 개 골라 복사해 붙여넣거나, 문자 앱의 '공유 → 저금이 가계부'로 보내 주세요. " +
                            "메시지가 빈 줄이나 [Web발신], [카드사명]으로 구분되면 한 번에 여러 건을 인식해요.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = state.pasteText,
                        onValueChange = viewModel::onPasteChange,
                        placeholder = { Text("[신한카드] 승인 12,500원 12/04 12:31 스타벅스\n\n[KB국민체크] 승인 4,800원 12/04 18:02 GS25") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = viewModel::analyzePaste,
                        enabled = state.pasteText.isNotBlank() && !state.working,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("분석하기") }
                }
            }
        }
    }

    if (showSmsDisclosure) {
        // 시스템 권한 창을 띄우기 전에 앱 안에서 목적을 먼저 알린다
        AlertDialog(
            onDismissRequest = { showSmsDisclosure = false },
            title = { Text("문자 읽기 권한 안내") },
            text = {
                Text(
                    "지난 결제 내역을 가져오기 위해 선택한 기간의 문자를 읽어요.\n\n" +
                        "• 카드사·은행의 결제 문자만 분석해요\n" +
                        "• 결제가 아닌 문자는 저장하지 않아요\n" +
                        "• 가져온 내역은 이 기기에만 저장되고 외부로 보내지 않아요\n" +
                        "• 가져오기 버튼을 누를 때만 읽어요",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSmsDisclosure = false
                    state.smsPermission?.let { permissionLauncher.launch(it) }
                }) { Text("동의하고 계속") }
            },
            dismissButton = { TextButton(onClick = { showSmsDisclosure = false }) { Text("취소") } },
        )
    }

    state.message?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissMessage,
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissMessage) { Text("확인") } },
        )
    }
}

@Composable
private fun PreviewCard(
    preview: ImportPreview,
    working: Boolean,
    onSave: () -> Unit,
    cardMethods: Map<String, PaymentMethod>,
    onCardMethod: (String, PaymentMethod) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${preview.scannedLabel} 중 결제 ${preview.payments.size}건을 찾았어요",
                style = MaterialTheme.typography.titleSmall,
            )
            preview.note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (preview.missed.isNotEmpty()) MissedSection(preview.missed)
            preview.rcsSample?.let { sample ->
                val clipboard = LocalClipboardManager.current
                val context = LocalContext.current
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(sample))
                    Toast.makeText(context, "채팅+ 원본 1건을 복사했어요", Toast.LENGTH_SHORT).show()
                }) { Text("가맹점이 이상하게 나오면: 채팅+ 원본 1건 복사") }
            }
            if (preview.payments.isEmpty()) {
                Text(
                    "결제 문자를 찾지 못했어요. 기간을 넓히거나, 설정 탭의 인식 테스트로 문구가 인식되는지 확인해 보세요.",
                    style = MaterialTheme.typography.bodySmall,
                )
                return@Column
            }
            CardsSection(preview.payments, cardMethods, onCardMethod)
            preview.payments.take(PREVIEW_LIMIT).forEach { p -> PaymentLine(p, p.resolveMethod(cardMethods)) }
            if (preview.payments.size > PREVIEW_LIMIT) {
                Text("외 ${preview.payments.size - PREVIEW_LIMIT}건", style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Text(
                "이미 들어와 있는 내역과 겹치는 건은 자동으로 건너뛰어요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onSave, enabled = !working, modifier = Modifier.fillMaxWidth()) {
                Text("확인 대기함에 ${preview.payments.size}건 넣기")
            }
        }
    }
}

private fun PaymentMethod.shortLabel(): String = when (this) {
    PaymentMethod.CREDIT_CARD -> "신용"
    PaymentMethod.CHECK_CARD -> "체크"
    else -> label
}

/**
 * 찾은 결제에 나온 카드 목록. 문구에 신용·체크 표시가 없는 카드는 추정이라, 여기서 한 번 정해 두면
 * 이번 가져오기와 앞으로의 자동 인식에 모두 적용된다.
 */
@Composable
private fun CardsSection(
    payments: List<ParsedPayment>,
    cardMethods: Map<String, PaymentMethod>,
    onCardMethod: (String, PaymentMethod) -> Unit,
) {
    // 카드별로 문구에서 추정한 결제수단 (가장 많이 나온 것)
    val cards = payments.filter { it.cardKey != null }
        .groupBy { it.cardKey!! }
        .mapValues { (_, list) -> list.mapNotNull { it.paymentMethod }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key }
        .toSortedMap()
    if (cards.isEmpty()) return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text("내 카드 💳", style = MaterialTheme.typography.titleSmall)
            Text(
                "신용카드인지 체크카드인지 확인해 주세요. 한 번 정하면 앞으로도 그대로 기록해요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            cards.forEach { (key, guessed) ->
                CardMethodRow(
                    label = key + if (key in cardMethods) "" else " (추정)",
                    selected = cardMethods[key] ?: guessed,
                    onSelect = { onCardMethod(key, it) },
                )
            }
        }
    }
}

/**
 * 결제처럼 보이지만 인식하지 못한 문자. 펼치면 원문을 보여 주고, 복사해서 개발자에게 알려 줄 수 있다.
 * 화면에만 보여 주고 저장하지 않는다.
 */
@Composable
private fun MissedSection(missed: List<RawMessage>) {
    var expanded by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "결제 같은데 못 읽은 문자 ${missed.size}건 🤔",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                "카드사마다 문구가 달라서 아직 모르는 형식이에요. 복사해서 알려 주시면 읽을 수 있게 고칠게요. (이름·카드번호는 가려 주세요)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            if (expanded) {
                missed.take(MISSED_LIMIT).forEach { m ->
                    Text(
                        m.body.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { expanded = !expanded }) { Text(if (expanded) "접기" else "원문 보기") }
                OutlinedButton(onClick = {
                    clipboard.setText(AnnotatedString(missed.take(MISSED_LIMIT).joinToString("\n\n") { it.body.trim() }))
                    Toast.makeText(context, "복사했어요", Toast.LENGTH_SHORT).show()
                }) { Text("모두 복사") }
            }
        }
    }
}

private const val MISSED_LIMIT = 20

@Composable
private fun PaymentLine(p: ParsedPayment, method: PaymentMethod?) {
    val isIncome = p.type == TransactionType.INCOME
    // 눌러서 원문을 펼쳐 볼 수 있다 (잘못 읽은 건을 확인·제보하기 위해)
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "원문 보기") { expanded = !expanded },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(p.occurredAt.format(timeFormatter), style = MaterialTheme.typography.bodySmall)
        Text(
            listOfNotNull(p.merchant ?: p.institution, method?.shortLabel(), "취소".takeIf { p.isCancellation }).joinToString(" · "),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            p.amount?.let { (if (isIncome) "+" else "-") + formatWon(it) }
                ?: p.foreign?.let { "${it.currency} ${it.amount.toPlainString()}" }.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (isIncome) IncomeColor else ExpenseColor,
        )
    }
    if (expanded) {
        Text(
            p.rawText.trim(),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                .padding(8.dp),
        )
    }
}

@Composable
private fun ResultCard(result: ImportResult, onOpenInbox: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Mascot(if (result.saved > 0) MascotMood.CHEER else MascotMood.HAPPY, size = 56.dp)
                Text(if (result.saved > 0) "저금이가 다 가져왔어요!" else "가져오기 완료", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                buildString {
                    append("확인 대기함에 ${result.saved}건을 넣었어요.")
                    if (result.duplicates > 0) append("\n이미 있는 내역 ${result.duplicates}건은 건너뛰었어요.")
                    if (result.cancellationsApplied > 0) append("\n승인취소 ${result.cancellationsApplied}건은 원거래와 함께 정리했어요.")
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (result.saved > 0) {
                OutlinedButton(onClick = onOpenInbox) { Text("확인 대기함 열기") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateButton(label: String, date: LocalDate, onChange: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = modifier) {
        Text("$label ${date.format(dateFormatter)}")
    }
    if (open) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    open = false
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("취소") } },
        ) { DatePicker(state = pickerState) }
    }
}
