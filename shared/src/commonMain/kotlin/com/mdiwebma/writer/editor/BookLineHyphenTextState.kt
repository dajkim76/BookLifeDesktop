package com.mdiwebma.writer.editor

import com.denser.hyphen.model.TriggerConfig
import com.denser.hyphen.state.HyphenTextState

fun createBookLineHyphenState(): HyphenTextState {
    return HyphenTextState(
        initialTriggerConfigs = listOf(
            TriggerConfig(
                trigger = "/",
                scheme = "slash",
                requireLeadingWhitespace = true,
                isMention = false
            ),
        )
    )
}
