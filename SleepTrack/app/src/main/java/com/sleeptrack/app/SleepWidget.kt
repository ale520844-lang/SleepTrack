package com.sleeptrack.app

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

class SleepWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val list = SleepDb.get(context).dao().allOnce()
        val last = list.firstOrNull()
        val stats = weekStats(list)
        provideContent { WidgetContent(context, last, stats) }
    }
}

class SleepWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SleepWidget()
}

@Composable
private fun WidgetContent(context: Context, last: SleepEntry?, stats: WeekStats) {
    val white = ColorProvider(Color.White)
    val soft = ColorProvider(Color(0xFFB8BCD9))
    val gold = ColorProvider(Color(0xFFFFD54F))
    val launchIntent = Intent(context, MainActivity::class.java)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(0xFF1B1F3B)))
            .cornerRadius(16.dp)
            .padding(12.dp)
            .clickable(actionStartActivity(launchIntent)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("SleepTrack", style = TextStyle(color = gold, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        Spacer(GlanceModifier.height(6.dp))
        Text("Ultima notte", style = TextStyle(color = soft, fontSize = 11.sp))
        Text(
            if (last == null) "Nessun dato" else "${last.hours.fmt1()} h  ·  qualità ${last.quality}/5",
            style = TextStyle(color = white, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(GlanceModifier.height(6.dp))
        Text("Media 7 giorni", style = TextStyle(color = soft, fontSize = 11.sp))
        Text(
            if (stats.avgHours == null) "–" else "${stats.avgHours.fmt1()} h  ·  qualità ${stats.avgQuality!!.fmt1()}/5",
            style = TextStyle(color = white, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        )
    }
}
