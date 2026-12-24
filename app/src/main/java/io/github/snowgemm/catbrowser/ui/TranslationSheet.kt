@file:Suppress("ktlint:standard:function-naming")

package io.github.snowgemm.catbrowser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.snowgemm.catbrowser.browser.BrowserTab
import io.github.snowgemm.catbrowser.browser.BrowserTranslationController
import io.github.snowgemm.catbrowser.browser.BrowserTranslationPolicy
import io.github.snowgemm.catbrowser.browser.TranslationLanguage
import io.github.snowgemm.catbrowser.browser.TranslationSheetState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TranslationSheet(
    translations: BrowserTranslationController,
    tab: BrowserTab,
    state: TranslationSheetState,
) {
    val translatedTo = tab.pageTranslation?.translatedTo
    val canTranslate = BrowserTranslationPolicy.canTranslate(state.source, state.target)
    val targetName = state.target.languageName(state.targets)
    val downloadBytes = state.downloadBytes

    ModalBottomSheet(
        onDismissRequest = translations::close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Dịch trang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            if (translatedTo != null) {
                HintText("Trang đang hiển thị bản dịch sang ${translatedTo.languageName(state.targets)}.")
                OutlinedButton(
                    onClick = {
                        translations.restoreOriginal(tab)
                        translations.close()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Hiện bản gốc") }
                HorizontalDivider()
            }

            if (state.isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Đang tải danh sách ngôn ngữ…")
                }
            } else {
                LanguagePicker(
                    label = "Ngôn ngữ của trang",
                    languages = state.sources,
                    selectedCode = state.source,
                    enabled = !state.isTranslating,
                    onSelect = translations::selectSource,
                )
                LanguagePicker(
                    label = "Dịch sang",
                    languages = state.targets,
                    selectedCode = state.target,
                    enabled = !state.isTranslating,
                    onSelect = translations::selectTarget,
                )
                if (!canTranslate && state.source != null && state.target != null && state.message == null) {
                    HintText("Hai ngôn ngữ phải khác nhau.")
                }
            }

            HintText(
                "Việc dịch chạy hoàn toàn trên thiết bị. Dữ liệu ngôn ngữ, nếu cần tải, đến từ Mozilla " +
                    "và chỉ được tải sau khi bạn xác nhận.",
            )

            state.message?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }

            Button(
                onClick = { translations.translate(tab) },
                enabled = !state.isTranslating && downloadBytes != null && canTranslate,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isTranslating) {
                    CircularProgressIndicator(
                        Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Đang dịch…")
                } else if (downloadBytes == null && state.message == null) {
                    Text("Đang kiểm tra dung lượng…")
                } else {
                    val sizeSuffix =
                        if (downloadBytes != null && downloadBytes > 0) {
                            " · tải thêm ${BrowserTranslationPolicy.downloadSizeLabel(downloadBytes)}"
                        } else {
                            ""
                        }
                    Text("Dịch sang $targetName$sizeSuffix")
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = translations::close) { Text("Huỷ") }
            }
        }
    }
}

@Composable
private fun LanguagePicker(
    label: String,
    languages: List<TranslationLanguage>,
    selectedCode: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled && languages.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(selectedCode.languageName(languages))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            languages.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language.name) },
                    trailingIcon =
                        if (language.code == selectedCode) {
                            { Text("✓") }
                        } else {
                            null
                        },
                    onClick = {
                        expanded = false
                        onSelect(language.code)
                    },
                )
            }
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
}

private fun String?.languageName(languages: List<TranslationLanguage>): String =
    languages.firstOrNull { it.code == this }?.name ?: this ?: "—"
