package app.pocketos.board.ui.warehouse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pocketos.board.ui.common.EmptyNote
import app.pocketos.board.ui.stream.StreamOverlays
import app.pocketos.board.ui.stream.StreamViewModel
import app.pocketos.board.ui.stream.TaskRow
import app.pocketos.board.ui.stream.rememberOverlayState
import app.pocketos.board.ui.theme.board

/** فهرست کارهای باز بدون تاریخ در همهٔ مقصدها؛ تاریخ‌دار شدن، کار را از انبار خارج می‌کند. */
@Composable
fun WarehouseScreen(onBack: () -> Unit, onOpenTag: (String) -> Unit, vm: StreamViewModel = hiltViewModel()) {
    val tasks by vm.unscheduledTasks.collectAsStateWithLifecycle()
    val overlays = rememberOverlayState()
    StreamOverlays(vm, overlays)
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
    ) {
        item { TextButton(onBack) { Text("‹ بازگشت") } }
        item { Text("انبار", style = MaterialTheme.typography.titleLarge) }
        item { Text("کارهای بدون تاریخ؛ برای زمان‌بندی از منوی کار استفاده کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted) }
        if (tasks.isEmpty()) item { EmptyNote("کار بدون تاریخی در انبار نیست.") }
        items(tasks, key = { it.task.id }) { row ->
            TaskRow(row.task, vm, onTag = onOpenTag) {
                val destination = listOfNotNull(row.customerName, row.caseTitle).joinToString(" › ").ifEmpty { "صندوق ورودی" }
                Text(destination, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.board.muted)
            }
        }
    }
}
