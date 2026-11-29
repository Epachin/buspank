package com.example.transportschedule.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.transportschedule.data.local.StopEntity
import com.example.transportschedule.domain.Departure
import com.example.transportschedule.domain.ScheduleUtils

/**
 * Кастомный компонент №1: карточка рейса с динамическим обратным отсчётом.
 * Цвет плавно меняется по мере приближения отправления, а при отправлении
 * менее чем через 3 минуты рядом с таймером мигает индикатор.
 */
@Composable
fun DepartureCard(departure: Departure, modifier: Modifier = Modifier) {
    val trip = departure.trip
    val seconds = departure.secondsLeft
    val urgency = when {
        seconds < 180 -> 0
        seconds < 600 -> 1
        else -> 2
    }
    val target = when (urgency) {
        0 -> Color(0xFFD32F2F)
        1 -> Color(0xFFF9A825)
        else -> Color(0xFF2E7D32)
    }
    val color by animateColorAsState(target, tween(500), label = "urgencyColor")
    val transition = rememberInfiniteTransition(label = "blink")
    val blink by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "blinkValue"
    )

    Card(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(color),
                contentAlignment = Alignment.Center
            ) {
                Text(trip.number, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${ScheduleUtils.typeLabel(trip.type)} · ${trip.routeName}",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    "Отправление в ${ScheduleUtils.formatTime(trip.minutes)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (urgency == 0) {
                    Box(Modifier.size(8.dp).alpha(blink).background(color, CircleShape))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    ScheduleUtils.formatCountdown(seconds),
                    color = color,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Кастомный компонент №2: линия маршрута с остановками и анимированным индикатором прогресса.
 * Участок линии до выбранной остановки закрашивается плавно, выбранная остановка пульсирует.
 */
@Composable
fun RouteLine(
    stops: List<StopEntity>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onOpenStop: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        stops.forEachIndexed { index, stop ->
            RouteLineRow(
                name = stop.name,
                district = stop.district,
                index = index,
                last = stops.lastIndex,
                selectedIndex = selectedIndex,
                onClick = { onSelect(index) },
                onOpen = { onOpenStop(stop.id) }
            )
        }
    }
}

@Composable
private fun RouteLineRow(
    name: String,
    district: String,
    index: Int,
    last: Int,
    selectedIndex: Int,
    onClick: () -> Unit,
    onOpen: () -> Unit
) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.outlineVariant
    val selected = index == selectedIndex

    val above by animateColorAsState(if (index <= selectedIndex) active else inactive, tween(400), label = "above")
    val below by animateColorAsState(if (index < selectedIndex) active else inactive, tween(400), label = "below")
    val dot by animateColorAsState(if (index <= selectedIndex) active else MaterialTheme.colorScheme.outline, tween(400), label = "dot")

    val pulse = rememberInfiniteTransition(label = "pulse")
    val radius by pulse.animateFloat(
        initialValue = 7f,
        targetValue = 11f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "radius"
    )

    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clickable(onClick = onClick)
    ) {
        Canvas(Modifier.width(36.dp).fillMaxHeight()) {
            val cx = size.width / 2
            val cy = 24.dp.toPx()
            val stroke = 4.dp.toPx()
            if (index > 0) drawLine(above, Offset(cx, 0f), Offset(cx, cy), stroke)
            if (index < last) drawLine(below, Offset(cx, cy), Offset(cx, size.height), stroke)
            val r = if (selected) radius.dp.toPx() else 7.dp.toPx()
            drawCircle(dot, r, Offset(cx, cy))
        }
        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
            if (district.isNotBlank()) {
                Text(district, style = MaterialTheme.typography.bodySmall)
            }
            if (selected) {
                TextButton(onClick = onOpen) { Text("Расписание остановки") }
            }
        }
    }
}

/** Универсальная карточка списка (остановка или маршрут). */
@Composable
fun InfoCard(
    title: String,
    subtitle: String,
    badge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(badge, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
