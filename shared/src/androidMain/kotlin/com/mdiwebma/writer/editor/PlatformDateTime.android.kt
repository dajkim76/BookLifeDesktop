package com.mdiwebma.writer.editor

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual fun currentDateText(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

actual fun currentTimeText(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
