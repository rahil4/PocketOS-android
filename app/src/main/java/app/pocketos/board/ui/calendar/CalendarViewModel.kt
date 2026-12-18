package app.pocketos.board.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pocketos.board.data.repo.CalEntry
import app.pocketos.board.data.repo.CalendarRepository
import app.pocketos.board.data.repo.HolidayRepository
import app.pocketos.board.data.repo.HolidayYear
import app.pocketos.board.domain.Jalali
import app.pocketos.board.data.repo.PrefRepository
import app.pocketos.board.data.repo.SearchResult
import app.pocketos.board.domain.CalRange
import app.pocketos.board.domain.CalendarLogic
import app.pocketos.board.domain.Dot
import app.pocketos.board.domain.CalView
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class CalUi(
    val loaded: Boolean = false,
    val view: CalView = CalView.MONTH,
    val anchor: LocalDate = LocalDate.now(),
    val from: LocalDate = LocalDate.now(),
    val to: LocalDate = LocalDate.now(),
    val entries: List<CalEntry> = emptyList(),
    val overdue: List<CalEntry> = emptyList(),
    val truncated: Boolean = false,
    val tag: String? = null,
)

/** درخواست رفتن به یک روز (مثلاً «فردا: N کار ←» از خانه). */
@javax.inject.Singleton
class CalendarTarget @Inject constructor() {
    val request = MutableStateFlow<LocalDate?>(null)
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val repo: CalendarRepository,
    private val prefs: PrefRepository,
    private val holidayRepository: HolidayRepository,
    private val calendarTarget: CalendarTarget,
    private val clock: Clock,
) : ViewModel() {
    val today: LocalDate get() = LocalDate.now(clock)

    private val view = MutableStateFlow(CalView.MONTH)
    private val anchor = MutableStateFlow(LocalDate.now(clock))
    private val tag = MutableStateFlow<String?>(null)

    val query = MutableStateFlow("")

    init {
        viewModelScope.launch { view.value = CalView.of(prefs.getString(PrefRepository.CAL_VIEW)) }
        viewModelScope.launch {
            calendarTarget.request.collect { d ->
                if (d != null) {
                    openDay(d)
                    calendarTarget.request.value = null
                }
            }
        }
    }

    val ui: StateFlow<CalUi> = combine(view, anchor, tag) { v, a, t -> Triple(v, a, t) }
        .flatMapLatest { (v, a, t) ->
            val (from, to) = CalRange.of(v, a)
            val now = today
            val overdue = if (v != CalView.MONTH && now in from..to) repo.observeOverdue(now, t) else flow { emit(emptyList()) }
            combine(repo.observeRange(from, to, t), overdue) { range, od ->
                CalUi(true, v, a, from, to, range.entries, od, range.truncated, t)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalUi())

    /** سال‌های شبکه و نوار هفته، از جمله روزهای مجاور نوروز. */
    val holidays: StateFlow<Map<Int, HolidayYear>> = anchor.map { day ->
        val monthRange = CalRange.of(CalView.MONTH, day)
        val weekRange = CalRange.of(CalView.WEEK, day)
        setOf(Jalali.toJalali(monthRange.first).year, Jalali.toJalali(monthRange.second).year,
            Jalali.toJalali(weekRange.first).year, Jalali.toJalali(weekRange.second).year,
            Jalali.toJalali(day.plusDays(2)).year)
    }.distinctUntilChanged().flatMapLatest { years ->
        combine(years.map { year -> holidayRepository.observe(year).map { year to it } }) { results -> results.toMap() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** نقطهٔ روزهای هفته برای نوار هفتهٔ نمای «روز». */
    val strip: StateFlow<Map<LocalDate, Dot>> = combine(view, anchor, tag) { v, a, t -> Triple(v, a, t) }
        .flatMapLatest { (v, a, t) ->
            if (v != CalView.DAY) flowOf(emptyMap())
            else {
                val (from, to) = CalRange.of(CalView.WEEK, a)
                repo.observeRange(from, to, t).map { CalendarLogic.dots(it.entries.map { e -> e.item }, today) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** نتیجهٔ جست‌وجو؛ با هر تغییرِ کارها دوباره حساب می‌شود. null یعنی جست‌وجو فعال نیست. */
    val search: StateFlow<SearchResult?> = combine(query.debounce(200), repo.observeVersion()) { q, _ -> q }
        .flatMapLatest { q -> flow { emit(if (q.isBlank()) null else repo.search(q, today)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun filteredTasks(filter: String) = repo.observeFiltered(today, filter)

    fun setView(v: CalView) {
        view.value = v
        viewModelScope.launch { prefs.setString(PrefRepository.CAL_VIEW, v.code) }
    }

    fun goToday() { anchor.value = today }

    fun go(dir: Int) { anchor.value = CalRange.shift(view.value, anchor.value, dir) }

    fun select(day: LocalDate) { anchor.value = day }

    /** از نتیجهٔ جست‌وجو یا عنوان روز: برو به نمای «روز» همان روز. */
    fun openDay(day: LocalDate) {
        query.value = ""
        anchor.value = day
        setView(CalView.DAY)
    }

    fun setTag(t: String?) { tag.value = t }
}
