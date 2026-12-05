package com.example.booxpageturner

data class HidReport(val reportId: Int, val payload: ByteArray)

enum class PageTurnMode {
    ARROWS,
    PAGE,
    MEDIA;

    fun reportFor(forward: Boolean): HidReport = when (this) {
        ARROWS -> keyboardReport(if (forward) KEY_RIGHT else KEY_LEFT)
        PAGE -> keyboardReport(if (forward) KEY_PAGE_DOWN else KEY_PAGE_UP)
        MEDIA -> HidReport(
            REPORT_ID_CONSUMER,
            byteArrayOf(
                (if (forward) CONSUMER_VOLUME_DOWN else CONSUMER_VOLUME_UP).toByte()
            )
        )
    }

    companion object {
        const val REPORT_ID_KEYBOARD = 1
        const val REPORT_ID_CONSUMER = 2

        private const val KEY_LEFT = 0x50
        private const val KEY_RIGHT = 0x4F
        private const val KEY_PAGE_UP = 0x4B
        private const val KEY_PAGE_DOWN = 0x4E

        private const val CONSUMER_VOLUME_UP = 0x01
        private const val CONSUMER_VOLUME_DOWN = 0x02

        fun fromStorage(value: String?): PageTurnMode =
            entries.firstOrNull { it.name == value } ?: ARROWS

        private fun keyboardReport(usage: Int): HidReport =
            HidReport(
                REPORT_ID_KEYBOARD,
                byteArrayOf(0x00, 0x00, usage.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00)
            )
    }
}
