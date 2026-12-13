package com.rylan.kedu.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 在大屏上限制内容宽度并居中，避免文字行长过宽影响阅读。
 * 手机上不产生任何效果。
 */
@Composable
fun ContentContainer(
    modifier: Modifier = Modifier,
    maxWidth: Int = 760,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth.dp)
                .wrapContentWidth()
                .fillMaxWidth(),
        ) {
            content()
        }
    }
}
