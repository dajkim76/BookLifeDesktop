package com.mdiwebma.writer.editor

actual fun currentDateText(): String = js(
    "(() => { const d = new Date(); const p = n => String(n).padStart(2, '0'); return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()); })()"
)

actual fun currentTimeText(): String = js(
    "(() => { const d = new Date(); const p = n => String(n).padStart(2, '0'); return p(d.getHours()) + ':' + p(d.getMinutes()); })()"
)
