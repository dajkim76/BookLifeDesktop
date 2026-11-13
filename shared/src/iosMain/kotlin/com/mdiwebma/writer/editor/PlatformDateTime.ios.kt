package com.mdiwebma.writer.editor

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale

actual fun currentDateText(): String = NSDateFormatter().apply {
    locale = NSLocale("en_US_POSIX")
    dateFormat = "yyyy-MM-dd"
}.stringFromDate(NSDate())

actual fun currentTimeText(): String = NSDateFormatter().apply {
    locale = NSLocale("en_US_POSIX")
    dateFormat = "HH:mm"
}.stringFromDate(NSDate())
