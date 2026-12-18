package app.pocketos.board.ui.calendar

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pocketos.board.data.repo.CalEntry
import app.pocketos.board.data.repo.HolidayYear
import app.pocketos.board.data.repo.OfficialHoliday
import app.pocketos.board.domain.CalRange
import app.pocketos.board.domain.CalView
import app.pocketos.board.domain.CalendarLogic
import app.pocketos.board.domain.DayMarks
import app.pocketos.board.domain.Digits
import app.pocketos.board.domain.Dot
import app.pocketos.board.domain.Jalali
import app.pocketos.board.ui.common.Chip
import app.pocketos.board.ui.common.EmptyNote
import app.pocketos.board.ui.common.SectionLabel
import app.pocketos.board.ui.stream.StreamViewModel
import app.pocketos.board.ui.stream.TaskRow
import app.pocketos.board.ui.theme.board
import java.time.LocalDate

private val WEEKDAY_LETTERS = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

private enum class TaskFilter(val label: String, val code: String) {
    CALENDAR("تقویم", ""), TODAY("امروز", "today"), OVERDUE("عقب‌افتاده", "overdue"), FUTURE("آینده", "future"), DONE("انجام‌شده", "done")
}

private class Nav(val customer: (Long) -> Unit, val case: (Long) -> Unit, val tag: (String) -> Unit)

@Composable
fun CalendarScreen(
    onOpenCustomer: (Long) -> Unit,
    onOpenCase: (Long) -> Unit,
    vm: CalendarViewModel = hiltViewModel(),
    stream: StreamViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val result by vm.search.collectAsStateWithLifecycle()
    val strip by vm.strip.collectAsStateWithLifecycle()
    val holidayYears by vm.holidays.collectAsStateWithLifecycle()
    val holidays = remember(holidayYears) { holidayYears.values.flatMap { it.holidays.entries }.associate { it.key to it.value } }
    val today = vm.today
    val nav = Nav(onOpenCustomer, onOpenCase) { vm.setTag(it) }
    var taskFilter by rememberSaveable { mutableStateOf(TaskFilter.CALENDAR) }
    val filtered by remember(taskFilter, today) { vm.filteredTasks(taskFilter.code) }.collectAsStateWithLifecycle(initialValue = emptyList())

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        CalendarViewSelector(ui.view, vm::setView)
        // جست‌وجو همیشه بالاست
        OutlinedTextField(
            query, { vm.query.value = it }, singleLine = true,
            placeholder = { Text("جست‌وجو در کارها…", color = MaterialTheme.board.muted) },
            trailingIcon = if (query.isNotEmpty()) ({ Text("✕", color = MaterialTheme.board.muted, modifier = Modifier.clickable { vm.query.value = "" }.padding(12.dp)) }) else null,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )

        if (query.isNotBlank()) {
            SearchResults(result, today, stream, nav) { vm.openDay(it) }
            return@Column
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TaskFilter.entries.forEach { filter ->
                FilterChip(selected = filter == taskFilter, onClick = { taskFilter = filter }, label = { Text(filter.label) })
            }
        }
        if (taskFilter != TaskFilter.CALENDAR) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (filtered.isEmpty()) item { EmptyNote("کاری در این دسته نیست") }
                if (filtered.size > 200) item { Text("فقط ۲۰۰ کار اول نشان داده می‌شود.", style = MaterialTheme.typography.bodySmall) }
                items(filtered.take(200), key = { it.task.id }) { row ->
                    TaskRow(row.task, stream, onTag = { taskFilter = TaskFilter.CALENDAR; vm.setTag(it) }, done = row.task.doneAt != null) {
                        val label = listOfNotNull(row.customerName, row.caseTitle).joinToString(" · ")
                        if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
                    }
                }
            }
            return@Column
        }

        val entryByKey = remember(ui.entries) { ui.entries.associateBy { it.item.key } }
        val byDay = remember(ui.entries) { CalendarLogic.byDay(ui.entries.map { it.item }) }
        fun rows(day: LocalDate): List<CalEntry> = byDay[day].orEmpty().mapNotNull { entryByKey[it.key] }

        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        ) {
            ui.tag?.let { t -> item("tagbar") { TagBar(t) { vm.setTag(null) } } }

            // عنوان با فلش‌ها
            item("mh") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ vm.go(-1) }) { Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "قبلی", modifier = Modifier.size(30.dp), tint = MaterialTheme.board.muted) }
                    Text(
                        CalRange.title(ui.view, ui.anchor), fontSize = 21.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f).clickable { vm.goToday() },
                    )
                    IconButton({ vm.go(1) }) { Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "بعدی", modifier = Modifier.size(30.dp), tint = MaterialTheme.board.muted) }
                }
            }
            if (ui.anchor != today && (ui.view == CalView.MONTH || today !in ui.from..ui.to)) {
                item("today") { Row(Modifier.fillMaxWidth()) { Chip("بازگشت به امروز") { vm.goToday() } } }
            }

            if (ui.truncated) {
                item("trunc") {
                    Text("فقط ۴۰۰ کار اول این بازه نشان داده شد؛ برای دیدن بقیه، نمای «روز» یا یک برچسب را انتخاب کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
                }
            }

            when (ui.view) {
                CalView.MONTH -> monthSection(ui.anchor, today, ui.entries, byDay, holidays, holidayYears, ::rows, stream, nav) { vm.select(it) }
                else -> {
                    if (ui.view == CalView.DAY) item("strip") { WeekStrip(ui.anchor, today, strip, holidays) { vm.select(it) } }
                    if (ui.overdue.isNotEmpty()) item("late") { OverdueCard(ui.overdue, today, stream, nav) }
                    CalRange.days(ui.from, ui.to).forEach { d -> daySection(d, ui.view, today, rows(d), holidays[d], stream, nav) { vm.setView(CalView.MONTH); vm.select(d) } }
                }
            }
        }
    }
}

// ───────────────────────── اجزا ─────────────────────────

/** انتخاب‌گر بومی با نشانگر لغزنده، الهام‌گرفته از HaloToggleGroup. */
@Composable
private fun CalendarViewSelector(selected: CalView, onSelect: (CalView) -> Unit) {
    val views = CalView.entries
    val shape = RoundedCornerShape(50)
    val surface = MaterialTheme.colorScheme.surface
    val line = MaterialTheme.board.line
    val accent = MaterialTheme.colorScheme.primary
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(top = 14.dp).height(48.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.55f), line, accent.copy(alpha = 0.35f))))
            .padding(1.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(surface, surface.copy(alpha = 0.96f))))
            .border(1.dp, line, shape).padding(3.dp)
            .selectableGroup(),
    ) {
        val width = maxWidth / views.size
        val target = width * views.indexOf(selected).coerceAtLeast(0)
        val position by animateDpAsState(
            targetValue = target,
            animationSpec = spring(dampingRatio = 0.83f, stiffness = 420f),
            label = "calendar-view-thumb",
        )
        Box(Modifier.offset(x = position).width(width).height(40.dp).clip(shape)
            .background(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.82f))))
            .border(1.dp, accent.copy(alpha = 0.7f), shape))
        Row(Modifier.fillMaxSize()) {
            views.forEach { view ->
                val active = view == selected
                Box(
                    Modifier.weight(1f).fillMaxSize().clip(shape)
                        .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(view) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(view.label, style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) MaterialTheme.board.accentInk else MaterialTheme.board.muted,
                        maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TagBar(tag: String, onClear: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.board.accentSoft)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), shape).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("فیلتر:", style = MaterialTheme.typography.bodyMedium)
            Text("#$tag", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
        }
        Text("✕ برداشتن", color = MaterialTheme.board.muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.clickable(onClick = onClear))
    }
}

/** کارت روز (`.dy`): عنوان، شمارش، ردیف‌ها؛ امروز = دورخط سبز، مانده = کهربایی. */
@Composable
private fun DayCard(
    title: String,
    count: String,
    today: Boolean = false,
    late: Boolean = false,
    badge: String? = null,
    dim: Boolean = false,
    onTitle: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val border = when {
        late -> MaterialTheme.board.amber.copy(alpha = 0.45f)
        today -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.board.line
    }
    Column(
        Modifier.fillMaxWidth().alpha(if (dim) 0.85f else 1f).clip(shape)
            .background(if (late) MaterialTheme.board.amberSoft else MaterialTheme.colorScheme.surface)
            .border(1.dp, border, shape).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    title, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    color = if (late) MaterialTheme.board.amber else MaterialTheme.colorScheme.onSurface,
                    modifier = if (onTitle != null) Modifier.clickable(onClick = onTitle) else Modifier,
                )
                if (badge != null) {
                    Text(
                        badge, color = MaterialTheme.board.accentInk, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 7.dp),
                    )
                }
            }
            Text(count, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
        }
        content()
    }
}

private fun countText(entries: List<CalEntry>): String {
    val tasks = entries.filter { it.task != null }
    val open = tasks.count { !it.item.done }
    val done = tasks.size - open
    val deadlines = entries.count { it.task == null }
    val parts = buildList {
        if (open > 0) add(Digits.fa("$open کار") ) else if (done > 0) add("✓ انجام شد")
        if (deadlines > 0) add(Digits.fa("$deadlines مهلت"))
    }
    return parts.joinToString(" · ")
}

/** یک روز در نمای هفته/۳ روز/روز. */
private fun LazyListScope.daySection(
    day: LocalDate, view: CalView, today: LocalDate, entries: List<CalEntry>, holiday: OfficialHoliday?,
    stream: StreamViewModel, nav: Nav, onTitle: () -> Unit,
) {
    val isToday = day == today
    val base = Jalali.formatLong(day).substringBeforeLast(' ')
    val title = if (view == CalView.DAY && isToday) "امروز · $base" else base
    item("d$day") {
        DayCard(
            title = title, count = countText(entries), today = isToday,
            badge = if (isToday && view == CalView.WEEK) "امروز" else null,
            dim = Jalali.weekColumn(day) == 6 && view != CalView.DAY, onTitle = onTitle,
        ) {
            HolidayDetails(holiday)
            if (entries.isEmpty()) {
                Text("کاری نیست", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))
            } else entries.forEach { EntryRow(it, today, stream, nav) }
        }
    }
}

/** «مانده از قبل»: کارت کهربایی جمع‌شده. */
@Composable
private fun OverdueCard(entries: List<CalEntry>, today: LocalDate, stream: StreamViewModel, nav: Nav) {
    var open by rememberSaveable { mutableStateOf(false) }
    DayCard(title = "مانده از قبل", count = Digits.fa("${entries.size} کار"), late = true, onTitle = { open = !open }) {
        if (open) entries.forEach { EntryRow(it, today, stream, nav, withDay = true) }
    }
}

// ───────────────────────── ماه ─────────────────────────

private fun LazyListScope.monthSection(
    anchor: LocalDate, today: LocalDate, entries: List<CalEntry>, byDay: Map<LocalDate, List<app.pocketos.board.domain.CalItem>>,
    holidays: Map<LocalDate, OfficialHoliday>, holidayYears: Map<Int, HolidayYear>,
    rows: (LocalDate) -> List<CalEntry>, stream: StreamViewModel, nav: Nav, onSelect: (LocalDate) -> Unit,
) {
    val tasksInMonth = entries.filter { it.task != null && CalRange.sameJalaliMonth(it.item.day, anchor) }
    val left = tasksInMonth.count { !it.item.done }
    item("sum") {
        Text(
            when {
                tasksInMonth.isEmpty() -> "در این ماه کاری ثبت نشده"
                left > 0 -> Digits.fa("${tasksInMonth.size} کار در این ماه · $left مانده")
                else -> Digits.fa("${tasksInMonth.size} کار در این ماه") + " · همه انجام شده"
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted,
        )
    }
    item("grid") {
        val marks = remember(entries, today) { CalendarLogic.marks(entries.map { it.item }, today) }
        MonthGrid(anchor, today, marks, holidays, onSelect)
    }
    item("legend") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(MaterialTheme.colorScheme.primary, "کار")
            LegendDot(MaterialTheme.board.info, "مهلت پرونده")
            LegendDot(MaterialTheme.board.amber, "مانده")
        }
    }
    val year = Jalali.toJalali(anchor).year
    if (holidayYears[year]?.available == false) item("holidays-unavailable") {
        Text("تعطیلات رسمی این سال در دسترس نیست؛ برای دریافت به اینترنت متصل شوید.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.board.muted)
    }
    item("sel") {
        val dayRows = rows(anchor)
        DayCard(title = Jalali.formatLong(anchor), count = countText(dayRows), today = anchor == today) {
            HolidayDetails(holidays[anchor])
            if (dayRows.isEmpty()) {
                Text("برای این روز چیزی نیست.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))
            } else dayRows.forEach { EntryRow(it, today, stream, nav) }
        }
    }
}

@Composable
private fun HolidayDetails(holiday: OfficialHoliday?) {
    if (holiday == null) return
    holiday.titles.forEach { title ->
        Text("تعطیل رسمی · $title" + if (holiday.estimated) " (برآوردی)" else "",
            color = calendarFridayColor(false), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
    }
}

@Composable
private fun MonthGrid(anchor: LocalDate, today: LocalDate, marks: Map<LocalDate, DayMarks>, holidays: Map<LocalDate, OfficialHoliday>, onSelect: (LocalDate) -> Unit) {
    val weeks = remember(anchor) { CalRange.monthWeeks(anchor) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            WEEKDAY_LETTERS.forEachIndexed { index, letter ->
                Text(letter, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
                    color = if (index == 6) calendarFridayColor(false) else MaterialTheme.board.muted)
            }
        }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { d ->
                    val inMonth = CalRange.sameJalaliMonth(d, anchor)
                    val selected = d == anchor
                    val isToday = inMonth && d == today
                    val friday = Jalali.weekColumn(d) == 6 || holidays.containsKey(d)
                    val selectedColor = calendarSelectionColor()
                    val shape = RoundedCornerShape(12.dp)
                    val m = marks[d]
                    Column(
                        Modifier.weight(1f).height(52.dp).alpha(if (inMonth) 1f else 0.4f).clip(shape)
                            .background(if (isToday) MaterialTheme.colorScheme.primary else if (selected) selectedColor else Color.Transparent)
                            .clickable { onSelect(d) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            Digits.fa(Jalali.toJalali(d).day), fontSize = 16.sp, fontWeight = FontWeight.Medium,
                            color = when {
                                friday -> calendarFridayColor(isToday)
                                isToday -> MaterialTheme.board.accentInk
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Row(Modifier.height(7.dp).padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (m != null) {
                                val on = isToday
                                if (m.task) Dot5(if (on) MaterialTheme.board.accentInk else MaterialTheme.colorScheme.primary)
                                if (m.deadline) Dot5(if (on) MaterialTheme.board.accentInk else MaterialTheme.board.info)
                                if (m.late) Dot5(if (on) MaterialTheme.board.accentInk else MaterialTheme.board.amber)
                                if (m.doneOnly) Dot5(if (on) MaterialTheme.board.accentInk.copy(alpha = 0.6f) else MaterialTheme.board.muted.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun calendarSelectionColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF493A5E) else Color(0xFFEADDF8)

@Composable
private fun calendarFridayColor(onToday: Boolean): Color {
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (onToday) {
        if (darkSurface) Color(0xFF801B28) else Color(0xFFFFE7E8)
    } else {
        if (darkSurface) Color(0xFFFFA4AA) else Color(0xFFAA2031)
    }
}

@Composable
private fun Dot5(color: Color) = Box(Modifier.size(5.dp).clip(CircleShape).background(color))

/** نوار هفتهٔ نمای «روز». */
@Composable
private fun WeekStrip(anchor: LocalDate, today: LocalDate, dots: Map<LocalDate, Dot>, holidays: Map<LocalDate, OfficialHoliday>, onSelect: (LocalDate) -> Unit) {
    val (from, to) = CalRange.of(CalView.WEEK, anchor)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        CalRange.days(from, to).forEach { d ->
            val selected = d == anchor
            val isToday = d == today
            val friday = Jalali.weekColumn(d) == 6 || holidays.containsKey(d)
            val selectedColor = calendarSelectionColor()
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.weight(1f).clip(shape)
                    .background(if (isToday) MaterialTheme.colorScheme.primary else if (selected) selectedColor else Color.Transparent)
                    .clickable { onSelect(d) }.padding(top = 8.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val num = when {
                    friday -> calendarFridayColor(isToday)
                    isToday -> MaterialTheme.board.accentInk
                    else -> MaterialTheme.colorScheme.onSurface
                }
                val letter = if (friday) calendarFridayColor(isToday) else if (isToday) MaterialTheme.board.accentInk else MaterialTheme.board.muted
                Text(WEEKDAY_LETTERS[Jalali.weekColumn(d)], fontSize = 14.sp, color = letter)
                Text(Digits.fa(Jalali.toJalali(d).day), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = num)
                Box(
                    Modifier.padding(top = 2.dp).size(5.dp).clip(CircleShape)
                        .background(if (dots[d] == null) Color.Transparent else if (isToday) MaterialTheme.board.accentInk else MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

// ───────────────────────── جست‌وجو ─────────────────────────

@Composable
private fun SearchResults(
    result: app.pocketos.board.data.repo.SearchResult?,
    today: LocalDate,
    stream: StreamViewModel,
    nav: Nav,
    onOpenDay: (LocalDate) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
        val r = result
        if (r == null) {
            item { EmptyNote("می‌نویسم و می‌گردم…") }
            return@LazyColumn
        }
        val n = r.upcoming.size + r.past.size
        item("found") {
            Text(
                Digits.fa("$n نتیجه") + if (n > 0) " · لمس عنوان روز = رفتن به همان روز" else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted,
            )
        }
        if (n == 0) item("none") { EmptyNote("چیزی پیدا نشد") }
        if (r.upcoming.isNotEmpty()) {
            item("up") { SectionLabel("پیش رو") }
            val byDay = r.upcoming.groupBy { it.item.day }.toSortedMap()
            byDay.forEach { (d, list) -> item("u$d") { ResultDay(d, list, today, stream, nav, onOpenDay) } }
        }
        if (r.past.isNotEmpty()) {
            item("pa") { SectionLabel("گذشته") }
            val byDay = r.past.groupBy { it.item.day }.toSortedMap(compareByDescending { it })
            byDay.forEach { (d, list) -> item("p$d") { ResultDay(d, list, today, stream, nav, onOpenDay) } }
        }
    }
}

@Composable
private fun ResultDay(d: LocalDate, list: List<CalEntry>, today: LocalDate, stream: StreamViewModel, nav: Nav, onOpenDay: (LocalDate) -> Unit) {
    DayCard(title = Jalali.formatLong(d), count = countText(list), today = d == today, onTitle = { onOpenDay(d) }) {
        list.forEach { EntryRow(it, today, stream, nav) }
    }
}

// ───────────────────────── ردیف ─────────────────────────

/** نام متقاضی و پرونده: کم‌رنگ با خط‌زیر نقطه‌چین (لینک)، مثل وب‌اپ. */
@Composable
private fun DottedLink(text: String, onClick: () -> Unit) {
    val color = MaterialTheme.board.muted
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = color,
        modifier = Modifier.clickable(onClick = onClick).drawBehind {
            val y = size.height - 1.dp.toPx()
            drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())))
        },
    )
}

@Composable
private fun EntryRow(entry: CalEntry, today: LocalDate, stream: StreamViewModel, nav: Nav, withDay: Boolean = false) {
    val item = entry.item
    val task = entry.task
    if (task == null) {
        // مهلت پرونده: مربع خط‌چین به‌جای حلقه
        val accent = MaterialTheme.colorScheme.primary
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { item.caseId?.let(nav.case) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(20.dp).drawBehind {
                        drawRoundRect(
                            accent, cornerRadius = CornerRadius(6.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                        )
                    })
                }
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        listOfNotNull("پرونده", item.customerName, if (withDay) app.pocketos.board.domain.DayLabel.of(item.day, today) else null).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!item.day.isAfter(today)) MaterialTheme.board.amber else MaterialTheme.board.muted,
                    )
                }
            }
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.board.line)
        }
        return
    }
    val customerName = item.customerName
    val caseTitle = item.caseTitle
    TaskRow(task, stream, onTag = nav.tag, done = item.done, showDue = withDay) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (customerName != null) DottedLink(customerName) { item.customerId?.let(nav.customer) }
            if (customerName != null && caseTitle != null) Text("·", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
            if (caseTitle != null) DottedLink(caseTitle) { item.caseId?.let(nav.case) }
        }
    }
}
