package com.example.transportschedule.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.transportschedule.AppContainer
import com.example.transportschedule.domain.ScheduleUtils
import com.example.transportschedule.viewmodel.*

@Composable
inline fun <reified VM : ViewModel> rememberVm(key: String? = null, crossinline build: () -> VM): VM =
    viewModel(
        key = key,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = build() as T
        }
    )

// ======================= 1. Вход / регистрация =======================
@Composable
fun AuthScreen(container: AppContainer, onAuthenticated: () -> Unit) {
    val vm = rememberVm { AuthViewModel(container.authRepo, container.session) }
    val s by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(s.done) { if (s.done) onAuthenticated() }

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Расписание транспорта", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            if (s.isRegister) "Регистрация" else "Вход в аккаунт",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(24.dp))

        if (s.isRegister) {
            OutlinedTextField(
                value = s.name, onValueChange = vm::onName,
                label = { Text("Имя") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
        OutlinedTextField(
            value = s.email, onValueChange = vm::onEmail,
            label = { Text("Электронная почта") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = s.password, onValueChange = vm::onPassword,
            label = { Text("Пароль") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            supportingText = {
                if (s.isRegister) Text("Не менее 8 символов, буквы и цифры")
            },
            modifier = Modifier.fillMaxWidth()
        )
        s.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = vm::submit, enabled = !s.loading, modifier = Modifier.fillMaxWidth()) {
            Text(if (s.isRegister) "Зарегистрироваться" else "Войти")
        }
        TextButton(onClick = vm::toggleMode) {
            Text(if (s.isRegister) "Уже есть аккаунт? Войти" else "Нет аккаунта? Зарегистрироваться")
        }
    }
}

// ======================= 2. Главная =======================
@Composable
fun HomeScreen(container: AppContainer, onStop: (Int) -> Unit, onRoute: (Int) -> Unit) {
    val vm = rememberVm { HomeViewModel(container.transportRepo) }
    val query by vm.query.collectAsStateWithLifecycle()
    val stops by vm.stops.collectAsStateWithLifecycle()
    val routes by vm.routes.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = query, onValueChange = vm::onQuery,
            placeholder = { Text("Остановка или номер маршрута") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Показаны остановки и маршруты, работающие сегодня",
            Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall
        )
        message?.let {
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = vm::dismissMessage) { Text("OK") }
                }
            }
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item { Text("Остановки", style = MaterialTheme.typography.titleLarge) }
            if (stops.isEmpty()) item { Text("Ничего не найдено") }
            items(stops, key = { "s${it.id}" }) {
                InfoCard(it.name, it.district, null, onClick = { onStop(it.id) })
            }
            item { Spacer(Modifier.height(4.dp)); Text("Маршруты", style = MaterialTheme.typography.titleLarge) }
            if (routes.isEmpty()) item { Text("Ничего не найдено") }
            items(routes, key = { "r${it.id}" }) {
                InfoCard(
                    it.name, ScheduleUtils.typeLabel(it.type), it.number,
                    onClick = { onRoute(it.id) }
                )
            }
        }
    }
}

// ======================= 3. Расписание остановки =======================
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StopScreen(container: AppContainer, stopId: Int, onBack: () -> Unit, onRoute: (Int) -> Unit) {
    val vm = rememberVm(key = "stop$stopId") {
        StopViewModel(container.transportRepo, container.session, stopId)
    }
    val stop by vm.stop.collectAsStateWithLifecycle()
    val departures by vm.departures.collectAsStateWithLifecycle()
    val timetable by vm.timetable.collectAsStateWithLifecycle()
    val routesAtStop by vm.routesAtStop.collectAsStateWithLifecycle()
    val selected by vm.selectedRoute.collectAsStateWithLifecycle()
    val day by vm.selectedDay.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val fav by vm.isFavorite.collectAsStateWithLifecycle()
    val isToday = day == today

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stop?.name ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = vm::toggleFavorite) {
                        Icon(
                            Icons.Default.Favorite, contentDescription = "Избранное",
                            tint = if (fav) Color(0xFFE53935) else LocalContentColor.current.copy(alpha = 0.4f)
                        )
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            // выбор дня недели; точка отмечает сегодняшний день
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp)
            ) {
                items((1..7).toList()) { d ->
                    FilterChip(
                        selected = d == day, onClick = { vm.selectDay(d) },
                        label = { Text(ScheduleUtils.dayShort(d) + if (d == today) " •" else "") }
                    )
                }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selected == null, onClick = { vm.selectRoute(null) },
                        label = { Text("Все маршруты") }
                    )
                }
                items(routesAtStop, key = { it.first }) { (id, number) ->
                    FilterChip(
                        selected = selected == id, onClick = { vm.selectRoute(id) },
                        label = { Text(number) }
                    )
                }
            }
            if (isToday) {
                if (departures.isEmpty()) {
                    Text(
                        if (timetable.isEmpty()) "Сегодня рейсов нет" else "На сегодня рейсов больше нет",
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge
                    )
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    items(departures, key = { "${it.trip.routeId}-${it.trip.minutes}" }) { d ->
                        DepartureCard(d, Modifier.clickable { onRoute(d.trip.routeId) })
                    }
                }
            } else {
                if (timetable.isEmpty()) {
                    Text(
                        "В этот день рейсов нет",
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge
                    )
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    items(timetable, key = { it.routeId }) { row ->
                        Card(Modifier.fillMaxWidth().clickable { onRoute(row.routeId) }) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    "${row.number} · ${row.routeName}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    row.minutes.forEach {
                                        Text(ScheduleUtils.formatTime(it), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ======================= 4. Маршрут =======================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteScreen(container: AppContainer, routeId: Int, onBack: () -> Unit, onOpenStop: (Int) -> Unit) {
    val vm = rememberVm(key = "route$routeId") {
        RouteViewModel(container.transportRepo, container.session, routeId)
    }
    val route by vm.route.collectAsStateWithLifecycle()
    val stops by vm.stops.collectAsStateWithLifecycle()
    val selected by vm.selectedIndex.collectAsStateWithLifecycle()
    val fav by vm.isFavorite.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(route?.let { "${it.number} · ${it.name}" } ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = vm::toggleFavorite) {
                        Icon(
                            Icons.Default.Favorite, contentDescription = "Избранное",
                            tint = if (fav) Color(0xFFE53935) else LocalContentColor.current.copy(alpha = 0.4f)
                        )
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp)) {
            route?.let {
                Text(ScheduleUtils.typeLabel(it.type), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                if (selected < 0) "Нажмите на остановку, чтобы отметить, где вы садитесь"
                else "До конечной: ${stops.lastIndex - selected} ост.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))
            RouteLine(stops, selected, onSelect = vm::select, onOpenStop = onOpenStop)
        }
    }
}

// ======================= 5. Избранное =======================
@Composable
fun FavoritesScreen(container: AppContainer, onStop: (Int) -> Unit, onRoute: (Int) -> Unit) {
    val vm = rememberVm { FavoritesViewModel(container.transportRepo, container.session) }
    val stops by vm.stops.collectAsStateWithLifecycle()
    val routes by vm.routes.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        item { Text("Избранное", style = MaterialTheme.typography.headlineSmall) }
        if (stops.isEmpty() && routes.isEmpty()) {
            item { Text("Пока пусто. Нажмите ♥ на экране остановки или маршрута.") }
        }
        if (stops.isNotEmpty()) item { Text("Остановки", style = MaterialTheme.typography.titleMedium) }
        items(stops, key = { "s${it.id}" }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InfoCard(it.name, it.district, null, onClick = { onStop(it.id) }, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.removeStop(it.id) }) { Text("Убрать") }
            }
        }
        if (routes.isNotEmpty()) item { Text("Маршруты", style = MaterialTheme.typography.titleMedium) }
        items(routes, key = { "r${it.id}" }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InfoCard(
                    it.name, ScheduleUtils.typeLabel(it.type), it.number,
                    onClick = { onRoute(it.id) }, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { vm.removeRoute(it.id) }) { Text("Убрать") }
            }
        }
    }
}

// ======================= 6. Настройки и профиль =======================
@Composable
fun SettingsScreen(container: AppContainer, onLogout: () -> Unit) {
    val vm = rememberVm { SettingsViewModel(container.transportRepo, container.session) }
    val name by vm.userName.collectAsStateWithLifecycle()
    val dark by vm.darkTheme.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Настройки", style = MaterialTheme.typography.headlineSmall)
        Text("Вы вошли как: $name", style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Тёмная тема", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = dark, onCheckedChange = vm::setDark)
        }
        Button(onClick = vm::refresh, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
            Text(if (loading) "Загрузка…" else "Обновить расписание")
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        OutlinedButton(
            onClick = { vm.logout(); onLogout() },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Выйти из аккаунта") }
    }
}
