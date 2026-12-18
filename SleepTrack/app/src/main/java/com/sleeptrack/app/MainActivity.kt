package com.sleeptrack.app

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class SleepViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = SleepDb.get(app).dao()

    val entries = dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(hours: Float, quality: Int) = viewModelScope.launch {
        dao.insert(SleepEntry(date = LocalDate.now().toEpochDay(), hours = hours, quality = quality))
        refreshWidget()
    }

    fun remove(entry: SleepEntry) = viewModelScope.launch {
        dao.delete(entry)
        refreshWidget()
    }

    private suspend fun refreshWidget() {
        SleepWidget().updateAll(getApplication<Application>())
    }
}

class MainActivity : ComponentActivity() {
    private val vm: SleepViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { SleepApp(vm) } }
    }
}

@Composable
fun SleepApp(vm: SleepViewModel) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    var hours by remember { mutableFloatStateOf(7.5f) }
    var quality by remember { mutableIntStateOf(3) }
    val stats = weekStats(entries)
    val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

    Scaffold { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("SleepTrack", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ore dormite: ${hours.fmt1()} h", style = MaterialTheme.typography.titleMedium)
                        Slider(value = hours, onValueChange = { hours = it }, valueRange = 0f..14f, steps = 27)
                        Text("Qualità del sonno", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..5).forEach { q ->
                                FilterChip(selected = quality == q, onClick = { quality = q }, label = { Text("$q") })
                            }
                        }
                        Button(onClick = { vm.add(hours, quality) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Salva notte")
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Media settimanale (7 giorni)", style = MaterialTheme.typography.titleMedium)
                        if (stats.avgHours == null) {
                            Text("Nessuna registrazione negli ultimi 7 giorni")
                        } else {
                            Text(
                                "${stats.avgHours.fmt1()} h  ·  qualità ${stats.avgQuality!!.fmt1()}/5  ·  ${stats.nights} notti",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ultimi 7 giorni (linea tratteggiata = 8 h)", style = MaterialTheme.typography.titleMedium)
                        WeekChart(entries)
                    }
                }
            }
            item { Text("Storico", style = MaterialTheme.typography.titleMedium) }
            items(entries, key = { it.id }) { e ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${LocalDate.ofEpochDay(e.date).format(dateFmt)}  ·  ${e.hours.fmt1()} h  ·  qualità ${e.quality}/5",
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { vm.remove(e) }) { Text("Elimina") }
                    }
                }
            }
        }
    }
}

@Composable
fun WeekChart(entries: List<SleepEntry>) {
    val today = LocalDate.now().toEpochDay()
    val days = (today - 6..today).toList()
    val totals = days.map { d -> entries.filter { it.date == d }.sumOf { it.hours.toDouble() }.toFloat() }
    val barColor = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.tertiary
    val maxH = 12f

    Column {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val slot = size.width / 7f
            val barW = slot * 0.6f
            totals.forEachIndexed { i, t ->
                val h = (t.coerceAtMost(maxH) / maxH) * size.height
                drawRect(
                    color = barColor,
                    topLeft = Offset(i * slot + (slot - barW) / 2f, size.height - h),
                    size = Size(barW, h)
                )
            }
            val goalY = size.height - (8f / maxH) * size.height
            drawLine(
                color = goalColor,
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f))
            )
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEachIndexed { i, d ->
                val label = LocalDate.ofEpochDay(d).dayOfWeek
                    .getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())
                val v = if (totals[i] > 0f) totals[i].fmt1() else "–"
                Text(
                    "$label\n$v",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp
                )
            }
        }
    }
}
