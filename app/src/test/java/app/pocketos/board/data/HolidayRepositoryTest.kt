package app.pocketos.board.data

import app.pocketos.board.data.repo.HolidayRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HolidayRepositoryTest {
    private val json = """{"year":1405,"data":[{"year_sh":1405,"month_sh":1,"day_sh":1,"date_gregorian":"2026-03-21","estimate":true,"events":[{"title_fa":"نوروز","is_holiday":true},{"title_fa":"مناسبت دیگر","is_holiday":true},{"title_fa":"غیر تعطیل","is_holiday":false}]}]}"""

    @Test fun parsesHolidayNamesAndEstimatedDates() {
        val day = HolidayRepository.parse(json, 1405).getValue(LocalDate.of(2026, 3, 21))
        assertEquals(listOf("نوروز", "مناسبت دیگر"), day.titles)
        assertTrue(day.estimated)
    }

    @Test fun rejectsWrongYearAndInconsistentDates() {
        assertThrows(IllegalArgumentException::class.java) { HolidayRepository.parse(json, 1404) }
        assertThrows(IllegalArgumentException::class.java) { HolidayRepository.parse(json.replace("2026-03-21", "2026-03-22"), 1405) }
    }
}
