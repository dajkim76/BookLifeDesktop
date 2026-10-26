package com.denser.hyphen.ui.internal

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class FootnoteScrollState(
    private val scope: CoroutineScope
) {
    private val footerRequesters = mutableMapOf<String, BringIntoViewRequester>()
    private val refPositions = mutableMapOf<String, Pair<BringIntoViewRequester, Rect>>()

    fun registerFooterRequester(id: String, requester: BringIntoViewRequester) {
        footerRequesters[id] = requester
    }

    fun registerRefPosition(id: String, requester: BringIntoViewRequester, rect: Rect) {
        if (!refPositions.containsKey(id)) {
            refPositions[id] = requester to rect
        }
    }

    fun scrollToDef(id: String) {
        scope.launch {
            footerRequesters[id]?.bringIntoView()
        }
    }

    fun scrollToRef(id: String) {
        scope.launch {
            val pair = refPositions[id] ?: return@launch
            pair.first.bringIntoView(pair.second)
        }
    }
}

@Composable
internal fun rememberFootnoteScrollState(): FootnoteScrollState {
    val scope = rememberCoroutineScope()
    return remember(scope) { FootnoteScrollState(scope) }
}
