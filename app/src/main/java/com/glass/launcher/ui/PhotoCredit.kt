package com.glass.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** The photo's credit, small and faint in the bottom-right corner, out of the way of the dock and the clock. */
@Composable
fun PhotoCredit(credit: String) {
    Box(Modifier.fillMaxSize().padding(end = d(64), bottom = d(34)), contentAlignment = Alignment.BottomEnd) {
        Txt(credit, 14, Modifier.widthIn(max = d(720)), color = Color.White.copy(alpha = 0.42f), maxLines = 1)
    }
}
