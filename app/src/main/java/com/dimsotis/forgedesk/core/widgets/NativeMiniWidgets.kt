package com.dimsotis.forgedesk.core.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimsotis.forgedesk.data.NativeWidgetItem
import com.dimsotis.forgedesk.data.NativeWidgetKind
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

/**
 * Built-in zero-IPC Compose mini-widgets rendered directly inside ForgeDesk
 * (zero wakeups, instant frame time, full dark/light frosted look).
 */
@Composable
fun NativeMiniWidgetCard(
    item: NativeWidgetItem,
    ru: Boolean,
    quickNote: String,
    onUpdateNote: (String) -> Unit,
    onResizeHeight: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingNote by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Black.copy(alpha = 0.34f),
        modifier = modifier
            .fillMaxWidth()
            .height(item.heightDp.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            when (item.kind) {
                NativeWidgetKind.CLOCK -> ClockMiniContent(ru)
                NativeWidgetKind.CALENDAR -> CalendarMiniContent(ru)
                NativeWidgetKind.NOTES -> NotesMiniContent(
                    ru = ru,
                    text = quickNote,
                    onClick = { editingNote = true },
                )
                NativeWidgetKind.STACK -> {
                    val stackState = rememberPagerState(initialPage = 0, pageCount = { 3 })
                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(state = stackState, modifier = Modifier.fillMaxSize()) { page ->
                            when (page) {
                                0 -> ClockMiniContent(ru)
                                1 -> CalendarMiniContent(ru)
                                else -> NotesMiniContent(ru = ru, text = quickNote, onClick = { editingNote = true })
                            }
                        }
                        Row(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            repeat(3) { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(if (stackState.currentPage == idx) 6.dp else 4.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (stackState.currentPage == idx) 0.95f else 0.4f))
                                )
                            }
                        }
                    }
                }
            }

            // Compact top-right resize / remove overlay controls
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MiniControlDot(Icons.Rounded.Remove) {
                    onResizeHeight((item.heightDp - 24).coerceAtLeast(76))
                }
                MiniControlDot(Icons.Rounded.Add) {
                    onResizeHeight((item.heightDp + 24).coerceAtMost(240))
                }
                MiniControlDot(Icons.Rounded.Close) { onRemove() }
            }
        }
    }

    if (editingNote) {
        var draft by remember { mutableStateOf(quickNote) }
        AlertDialog(
            onDismissRequest = { editingNote = false },
            title = { Text(if (ru) "Быстрая заметка" else "Quick note") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 3,
                    maxLines = 6,
                    placeholder = { Text(if (ru) "Напишите заметку..." else "Type a note...") },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateNote(draft)
                        editingNote = false
                    }
                ) {
                    Text(if (ru) "Сохранить" else "Save", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingNote = false }) {
                    Text(if (ru) "Отмена" else "Cancel", maxLines = 1, softWrap = false)
                }
            },
        )
    }
}

@Composable
private fun MiniControlDot(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
    }
}

@Composable
private fun ClockMiniContent(ru: Boolean) {
    val locale = remember(ru) { if (ru) Locale.forLanguageTag("ru") else Locale.ENGLISH }
    var time by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    LaunchedEffect(locale) {
        val tf = SimpleDateFormat("HH:mm", locale)
        val df = SimpleDateFormat("EEEE, d MMMM yyyy", locale)
        while (true) {
            val now = Date()
            time = tf.format(now)
            date = df.format(now).replaceFirstChar { it.uppercase(locale) }
            delay(15_000L)
        }
    }
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
        Text(time, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Light)
        Text(date, color = Color.White.copy(alpha = 0.86f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CalendarMiniContent(ru: Boolean) {
    val locale = remember(ru) { if (ru) Locale.forLanguageTag("ru") else Locale.ENGLISH }
    val cal = remember { Calendar.getInstance() }
    val monthTitle = remember(locale) {
        SimpleDateFormat("LLLL yyyy", locale).format(cal.time).replaceFirstChar { it.uppercase(locale) }
    }
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val days = remember { (1..cal.getActualMaximum(Calendar.DAY_OF_MONTH)).toList() }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(monthTitle, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        // Compact 2-week / scrollable-free preview around today
        val startIdx = (today - 7).coerceAtLeast(1)
        val slice = days.filter { it in startIdx..(startIdx + 13) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            slice.take(7).forEach { d ->
                DayBadge(d, d == today)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            slice.drop(7).take(7).forEach { d ->
                DayBadge(d, d == today)
            }
        }
    }
}

@Composable
private fun DayBadge(day: Int, isToday: Boolean) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.toString(),
            fontSize = 11.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun NotesMiniContent(
    ru: Boolean,
    text: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            Text(
                if (ru) "Быстрая заметка" else "Quick note",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            )
        }
        Text(
            text = text.ifBlank { if (ru) "Нажмите, чтобы записать..." else "Tap to jot something down..." },
            color = Color.White.copy(alpha = if (text.isBlank()) 0.6f else 0.92f),
            fontSize = 12.sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
