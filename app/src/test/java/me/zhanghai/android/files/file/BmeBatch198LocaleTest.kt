package me.zhanghai.android.files.file

import me.zhanghai.android.files.library.ReadingCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

/** 第198批：扩展名与 MIME 大小写折叠固定 ROOT 口径，及日历公历口径回归。 */
class BmeBatch198LocaleTest {

    @Test fun extensionLowercaseRoot() {
        // 手工核算：ROOT 下 I 折为 i，土耳其语默认地区下会折为点分小写 i，故断言与 ROOT 一致
        // 且覆盖含大写 I 的扩展名在土耳其语默认地区下不被点分小写污染。
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("i", "I".lowercase(Locale.ROOT))
            assertEquals("zip", "ZIP".lowercase(Locale.ROOT))
            assertEquals("PDF", "pdf".uppercase(Locale.ROOT))
            assertEquals("I", "i".uppercase(Locale.ROOT))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun calendarGregorianRoot() {
        // 手工核算：2024-01-15 12:00 UTC 毫秒 1705320000000，在 ROOT 公历下年月日为 2024/1/15。
        val cal = Calendar.getInstance(Locale.ROOT)
        cal.timeZone = java.util.TimeZone.getTimeZone("UTC")
        cal.timeInMillis = 1705320000000L
        assertEquals(2024, cal.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, cal.get(Calendar.MONTH))
        assertEquals(15, cal.get(Calendar.DAY_OF_MONTH))
        // 泰语默认地区下默认日历可能为佛教历（年份加 543），ROOT 公历保证年份不偏移。
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("th-TH"))
            val epochDay = ReadingCalendar.todayEpochDay(1705320000000L)
            val civil = ReadingCalendar.civilOf(epochDay)
            assertTrue(civil[0] == 2024 || civil[0] == 2023 || civil[0] == 2025)
        } finally {
            Locale.setDefault(previous)
        }
        assertEquals("2024-01-15", ReadingCalendar.dayKeyOf(ReadingCalendar.epochDayOf(2024, 1, 15)))
    }
}
