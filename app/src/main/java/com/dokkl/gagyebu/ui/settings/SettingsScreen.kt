package com.dokkl.gagyebu.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.ai.AiStatus
import com.dokkl.gagyebu.capture.Institutions
import com.dokkl.gagyebu.capture.NotificationAccess
import com.dokkl.gagyebu.domain.ThemeMode
import com.dokkl.gagyebu.ui.components.CardMethodRow

@Composable
fun SettingsScreen(
    onManageCategories: () -> Unit,
    onImport: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val captureEnabled by viewModel.captureEnabled.collectAsStateWithLifecycle()
    val testResult by viewModel.testResult.collectAsStateWithLifecycle()
    val splitInstallments by viewModel.splitInstallments.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val cardMethods by viewModel.cardMethods.collectAsStateWithLifecycle()
    val aiEnabled by viewModel.aiEnabled.collectAsStateWithLifecycle()
    val aiStatus by viewModel.aiStatus.collectAsStateWithLifecycle()
    val localModelName by viewModel.localModelName.collectAsStateWithLifecycle()
    val localModelMessage by viewModel.localModelMessage.collectAsStateWithLifecycle()
    val aiBusy by viewModel.aiBusy.collectAsStateWithLifecycle()
    var aiTestInput by remember { mutableStateOf("") }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importLocalModel)
    }
    var accessGranted by remember { mutableStateOf(NotificationAccess.isGranted(context)) }
    var showDisclosure by remember { mutableStateOf(false) }
    var testInput by remember { mutableStateOf("") }

    // 시스템 설정에서 돌아왔을 때 권한 상태를 다시 읽는다
    LifecycleResumeEffect(Unit) {
        accessGranted = NotificationAccess.isGranted(context)
        onPauseOrDispose { }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard("결제 알림 자동 인식") {
            if (accessGranted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("자동 인식 사용", modifier = Modifier.weight(1f))
                    Switch(checked = captureEnabled, onCheckedChange = viewModel::setCaptureEnabled)
                }
                Text(
                    "알림 접근이 허용되어 있어요. 권한을 해제하려면 시스템 설정에서 꺼 주세요.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { context.startActivity(NotificationAccess.settingsIntent()) }) {
                    Text("시스템 설정 열기")
                }
            } else {
                Text(
                    "카드·은행 결제 알림을 읽어 내역을 자동으로 기록해요. 알림 접근 권한이 필요해요.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = { showDisclosure = true }) { Text("알림 접근 허용하기") }
            }
        }

        SectionCard("지난 문자 가져오기") {
            Text(
                "자동 인식을 켜기 전에 받은 결제 문자를 가져와요. 문자를 붙여넣거나 문자 앱에서 공유할 수도 있어요.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onImport) { Text("가져오기") }
        }

        SectionCard("AI 도움 (실험)") {
            Text(
                "규칙으로 안 되는 곳만 폰 안의 AI가 도와요. 처음 보는 가게의 카테고리를 추천하고, 처음 보는 형식의 결제 알림을 읽어요. " +
                    "AI가 한 일은 확인 대기함에 ✨로 표시되고, 확정하기 전에는 기록되지 않아요.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "AI는 폰 안에서만 돌아요. 결제 내용은 폰 밖으로 나가지 않아요.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("AI 도움 사용", modifier = Modifier.weight(1f))
                Switch(
                    checked = aiEnabled && aiStatus != AiStatus.UNAVAILABLE,
                    onCheckedChange = viewModel::setAiEnabled,
                    enabled = aiStatus != null && aiStatus != AiStatus.UNAVAILABLE,
                )
            }
            Text(
                when (aiStatus) {
                    null -> "이 폰에서 쓸 수 있는지 확인하고 있어요…"
                    AiStatus.UNAVAILABLE -> "이 폰은 기기 안 AI(Gemini Nano)를 지원하지 않아요. 나머지 기능은 그대로 쓸 수 있어요."
                    AiStatus.DOWNLOADABLE -> "AI 모델을 내려받아야 해요. 용량이 크니 와이파이에서 받아 주세요."
                    AiStatus.DOWNLOADING -> "AI 모델을 내려받고 있어요. 시간이 걸릴 수 있어요."
                    AiStatus.AVAILABLE -> if (aiEnabled) "사용 중이에요 ✨" else "이 폰에서 쓸 수 있어요."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (aiStatus == AiStatus.DOWNLOADABLE) {
                OutlinedButton(onClick = viewModel::downloadAiModel) { Text("AI 모델 내려받기") }
            }

            if (viewModel.localModelSupported) {
                HorizontalDivider()
                Text("모델 파일 직접 넣기", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Gemini Nano를 지원하지 않는 폰에서도 AI를 쓰는 실험 기능이에요. " +
                        "Gemma 3 1B 같은 .litertlm 모델 파일(약 500MB)을 폰에 내려받은 뒤 불러오면, 앱 안에서만 돌아요.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    localModelName?.let { "불러온 모델: $it" } ?: "아직 불러온 모델이 없어요.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { modelPicker.launch(arrayOf("*/*")) }, enabled = !aiBusy) {
                        Text(if (localModelName == null) "모델 파일 불러오기" else "다른 모델로 바꾸기")
                    }
                    if (localModelName != null) {
                        TextButton(onClick = viewModel::deleteLocalModel, enabled = !aiBusy) { Text("삭제") }
                    }
                }
                if (aiStatus == AiStatus.AVAILABLE) {
                    OutlinedTextField(
                        value = aiTestInput,
                        onValueChange = { aiTestInput = it },
                        label = { Text("AI 테스트: 가맹점 이름") },
                        placeholder = { Text("(주)우아한형제들") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { viewModel.testAiCategory(aiTestInput) },
                        enabled = aiTestInput.isNotBlank() && !aiBusy,
                    ) { Text("카테고리 물어보기") }
                }
                localModelMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }

        SectionCard("내 카드") {
            Text(
                "카드별로 신용카드인지 체크카드인지 정해 두면 결제 문구에 표시가 없어도 그대로 기록해요. " +
                    "카드는 '지난 문자 가져오기' 결과에서 등록할 수 있어요.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (cardMethods.isEmpty()) {
                Text("아직 등록한 카드가 없어요.", style = MaterialTheme.typography.bodySmall)
            }
            cardMethods.toSortedMap().forEach { (key, method) ->
                CardMethodRow(
                    label = key,
                    selected = method,
                    onSelect = { viewModel.setCardMethod(key, it) },
                    onClear = { viewModel.setCardMethod(key, null) },
                )
            }
        }

        SectionCard("카테고리") {
            Text("카테고리를 추가·편집하거나 순서를 바꿔요.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onManageCategories) { Text("카테고리 관리") }
        }

        SectionCard("할부 기록 방식") {
            RadioOption(
                title = "결제한 달에 전액 기록",
                description = "카드 승인 금액 그대로 기록해요.",
                selected = !splitInstallments,
                onSelect = { viewModel.setSplitInstallments(false) },
            )
            RadioOption(
                title = "매월 나눠 기록",
                description = "예: 30만원 3개월 → 매월 10만원씩 3건. 실제 지출 흐름에 가까워요.",
                selected = splitInstallments,
                onSelect = { viewModel.setSplitInstallments(true) },
            )
            Text(
                "바꾼 설정은 이후 확정하는 할부부터 적용돼요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard("화면 테마") {
            RadioOption(
                title = "기기 설정 따름",
                description = "기기의 다크 모드 설정에 맞춰요.",
                selected = themeMode == ThemeMode.SYSTEM,
                onSelect = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
            )
            RadioOption(
                title = "라이트",
                description = "항상 밝은 화면으로 보여요.",
                selected = themeMode == ThemeMode.LIGHT,
                onSelect = { viewModel.setThemeMode(ThemeMode.LIGHT) },
            )
            RadioOption(
                title = "다크",
                description = "항상 어두운 화면으로 보여요.",
                selected = themeMode == ThemeMode.DARK,
                onSelect = { viewModel.setThemeMode(ThemeMode.DARK) },
            )
        }

        SectionCard("지원 금융기관") {
            Text(Institutions.names.joinToString(", "), style = MaterialTheme.typography.bodySmall)
            Text(
                "문자, 카카오톡 알림톡, 각 금융 앱의 푸시 알림을 읽어요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard("인식 테스트") {
            Text(
                "받은 결제 알림 문구를 붙여넣어 어떻게 인식되는지 확인해요. 저장되지는 않아요.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                value = testInput,
                onValueChange = { testInput = it },
                placeholder = { Text("[신한카드] 승인 12,500원 12/04 12:31 스타벅스") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { viewModel.testParse(testInput) }, enabled = testInput.isNotBlank()) {
                Text("인식해 보기")
            }
            testResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }

        SectionCard("개인정보") {
            Text(
                "모든 내역은 이 기기에만 저장되고 외부로 보내지 않아요. " +
                    "결제와 관련 없는 알림은 저장하지 않고 바로 버려요.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (showDisclosure) {
        // 플레이 사용자 데이터 정책: 민감한 접근을 요청하기 전에 앱 안에서 목적을 고지하고 동의를 받는다
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            title = { Text("알림 읽기 권한 안내") },
            text = {
                Text(
                    "저금이 가계부는 결제 내역을 자동으로 기록하기 위해 다음 앱의 알림 내용을 읽어요.\n\n" +
                        "• 문자 앱, 카카오톡, 카드사·은행 앱\n" +
                        "• 그 외 앱의 알림은 읽지 않아요\n" +
                        "• 결제 알림이 아니면 저장하지 않고 바로 버려요\n" +
                        "• 인식된 내역은 이 기기에만 저장되고 외부로 보내지 않아요\n\n" +
                        "다음 화면에서 '저금이 가계부'의 알림 접근을 허용해 주세요. 언제든 끌 수 있어요.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDisclosure = false
                    context.startActivity(NotificationAccess.settingsIntent())
                }) { Text("동의하고 계속") }
            },
            dismissButton = { TextButton(onClick = { showDisclosure = false }) { Text("나중에") } },
        )
    }
}

@Composable
private fun RadioOption(title: String, description: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}
