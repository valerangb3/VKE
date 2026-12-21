package com.vgb3.vke.presentation.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.vgb3.vke.R

@Composable
fun ScreenshotViewer(
    screenshots: List<String>,
    currentIndex: Int,
    onIndexChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    if (currentIndex !in screenshots.indices) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.screenshot_counter, currentIndex + 1, screenshots.size),
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.screenshot_close), color = Color.White)
                }
            }

            // Новый ключ удаляет состояние ошибки и запрос Coil предыдущего снимка.
            key(currentIndex, screenshots[currentIndex]) {
                var isLoading by remember { mutableStateOf(true) }
                var hasError by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = screenshots[currentIndex],
                        contentDescription = stringResource(
                            R.string.screenshot_image,
                            currentIndex + 1,
                            screenshots.size,
                        ),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        onLoading = {
                            isLoading = true
                            hasError = false
                        },
                        onSuccess = {
                            isLoading = false
                            hasError = false
                        },
                        onError = {
                            isLoading = false
                            hasError = true
                        },
                    )
                    if (isLoading) {
                        val loadingDescription = stringResource(R.string.screenshot_loading)
                        CircularProgressIndicator(
                            modifier = Modifier.semantics { contentDescription = loadingDescription },
                            color = Color.White,
                        )
                    }
                    if (hasError) {
                        Text(
                            text = stringResource(R.string.screenshot_load_error),
                            modifier = Modifier.padding(24.dp),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            val navigationButtonColors = ButtonDefaults.buttonColors(
                disabledContainerColor = Color(0xFF2C2C2C),
                disabledContentColor = Color(0xFFB3B3B3),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = { onIndexChange(currentIndex - 1) },
                    enabled = currentIndex > 0,
                    colors = navigationButtonColors,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.screenshot_previous))
                }
                Button(
                    onClick = { onIndexChange(currentIndex + 1) },
                    enabled = currentIndex < screenshots.lastIndex,
                    colors = navigationButtonColors,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.screenshot_next))
                }
            }
        }
    }
}
