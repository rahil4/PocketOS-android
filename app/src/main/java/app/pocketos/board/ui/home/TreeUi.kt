package app.pocketos.board.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.pocketos.board.R
import app.pocketos.board.data.repo.TreeRepository
import app.pocketos.board.data.repo.TreeSummary
import app.pocketos.board.domain.Digits
import app.pocketos.board.ui.theme.board
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import kotlin.math.roundToInt
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TreeViewModel @Inject constructor(private val repo: TreeRepository, private val clock: Clock) : ViewModel() {
    private val tick = MutableStateFlow(0)
    val state: StateFlow<TreeSummary?> = tick.flatMapLatest { repo.observe(LocalDate.now(clock)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** با بازگشت به برنامه (شاید هفته یا ماه عوض شده) دوباره حساب می‌شود. */
    fun refresh() { tick.value++ }
}

/** نمای فشردهٔ پیشرفت هفتگی و آمار ماه و فصل. */
@Composable
fun GrowthCard(vm: TreeViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val sum = s ?: return
    val shape = RoundedCornerShape(24.dp)
    val planned = sum.weekPlanned
    Column(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.board.line, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("مسیر امروز", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.board.muted)
                Text("یک قدم جلوتر", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("کارهای کوچک، پیشرفت‌های ماندگار", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
            }
            Image(painterResource(R.drawable.illustration_growth), contentDescription = null, modifier = Modifier.size(64.dp))
        }
        HorizontalDivider(color = MaterialTheme.board.line)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("پیشرفت این هفته", style = MaterialTheme.typography.bodyMedium)
                if (planned == 0) {
                    Text("برای این هفته کاری نیست", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
                } else {
                    val progress = (sum.week.cur.toFloat() / planned).coerceIn(0f, 1f)
                    Text(Digits.fa("${(progress * 100).roundToInt()}٪"), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (planned > 0) {
                val progress = (sum.week.cur.toFloat() / planned).coerceIn(0f, 1f)
                val track = MaterialTheme.board.slate
                val indicator = MaterialTheme.colorScheme.primary
                Canvas(Modifier.size(52.dp).progressSemantics(progress)) {
                    val stroke = 6.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawCircle(track, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
                    if (progress > 0f) drawArc(indicator, startAngle = -90f, sweepAngle = 360f * progress,
                        useCenter = false, topLeft = Offset(inset, inset), size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.board.line)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            PeriodStat("این ماه", sum.month.cur)
            PeriodStat(sum.seasonName, sum.season.cur)
        }
    }
}

@Composable
private fun PeriodStat(title: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
        Text(Digits.fa("$count"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}
