@file:Suppress("ktlint:standard:function-naming")

package io.github.snowgemm.catbrowser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.snowgemm.catbrowser.browser.BrowserReaderController
import io.github.snowgemm.catbrowser.browser.BrowserSiteInfoPolicy
import io.github.snowgemm.catbrowser.browser.ReaderState

@Composable
internal fun ReaderModeView(
    reader: BrowserReaderController,
    state: ReaderState,
) {
    Dialog(
        onDismissRequest = reader::close,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                ReaderToolbar(reader)
                HorizontalDivider()
                when {
                    state.isLoading ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    state.message != null ->
                        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(state.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    else -> ReaderArticle(reader, state)
                }
            }
        }
    }
}

@Composable
private fun ReaderToolbar(reader: BrowserReaderController) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = reader::close) { Text("✕ Thoát") }
        Spacer(Modifier.weight(1f))
        TextButton(
            onClick = { reader.changeFontSize(-1) },
            modifier = Modifier.semantics { contentDescription = "Giảm cỡ chữ" },
        ) { Text("A−") }
        TextButton(
            onClick = { reader.changeFontSize(1) },
            modifier = Modifier.semantics { contentDescription = "Tăng cỡ chữ" },
        ) { Text("A+", fontSize = 17.sp) }
        TextButton(onClick = reader::cycleLineSpacing) { Text("Giãn dòng") }
    }
}

@Composable
private fun ReaderArticle(
    reader: BrowserReaderController,
    state: ReaderState,
) {
    val fontSize = reader.fontSize
    val lineHeight = (fontSize * reader.lineSpacing).sp
    SelectionContainer {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy((fontSize * 0.8f).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                    Text(
                        state.title,
                        modifier = Modifier.semantics { heading() },
                        fontFamily = FontFamily.Serif,
                        fontSize = (fontSize + 6).sp,
                        lineHeight = ((fontSize + 6) * 1.3f).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        BrowserSiteInfoPolicy.webHost(state.url).orEmpty(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            items(state.paragraphs) { paragraph ->
                Text(
                    paragraph,
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                    fontFamily = FontFamily.Serif,
                    fontSize = fontSize.sp,
                    lineHeight = lineHeight,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}
