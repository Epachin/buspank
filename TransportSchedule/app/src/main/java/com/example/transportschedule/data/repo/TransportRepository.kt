package com.example.transportschedule.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.example.transportschedule.data.local.*
import com.example.transportschedule.data.remote.ScheduleApi
import com.example.transportschedule.data.remote.ScheduleDto
import com.example.transportschedule.domain.ScheduleUtils
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class SyncResult(val message: String) {
    ONLINE("Расписание обновлено с сервера"),
    OFFLINE_CACHE("Нет связи с сервером, используется сохранённое расписание"),
    OFFLINE_SEED("Нет связи с сервером, загружено встроенное расписание"),
    FAILED("Не удалось загрузить расписание")
}

class TransportRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val api: ScheduleApi
) {
    private val dao = db.transportDao()

    fun searchStops(q: String, mask: Int) = dao.searchStops(q.trim(), mask)
    fun searchRoutes(q: String, mask: Int) = dao.searchRoutes(q.trim(), mask)
    fun stop(id: Int) = dao.stop(id)
    fun route(id: Int) = dao.route(id)
    fun routeStops(routeId: Int) = dao.routeStops(routeId)
    fun tripsForStop(stopId: Int) = dao.tripsForStop(stopId)

    fun favoriteStops(userId: Long) = dao.favoriteStops(userId)
    fun favoriteRoutes(userId: Long) = dao.favoriteRoutes(userId)
    fun isFavorite(userId: Long, type: String, id: Int) =
        dao.favoriteCount(userId, type, id)

    suspend fun setFavorite(userId: Long, type: String, id: Int, favorite: Boolean) {
        if (favorite) dao.addFavorite(FavoriteEntity(userId, type, id))
        else dao.removeFavorite(userId, type, id)
    }

    /** Загрузка расписания: сеть -> кэш (Room) -> встроенный файл assets/schedule.json. */
    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        try {
            save(api.getSchedule())
            SyncResult.ONLINE
        } catch (e: Exception) {
            if (dao.stopCount() > 0) {
                SyncResult.OFFLINE_CACHE
            } else {
                try {
                    save(loadSeed())
                    SyncResult.OFFLINE_SEED
                } catch (e2: Exception) {
                    SyncResult.FAILED
                }
            }
        }
    }

    private fun loadSeed(): ScheduleDto =
        context.assets.open("schedule.json").bufferedReader().use {
            Gson().fromJson(it, ScheduleDto::class.java)
        }

    private suspend fun save(dto: ScheduleDto) {
        val stops = (dto.stops ?: emptyList()).map { StopEntity(it.id, it.name, it.district ?: "") }
        val routes = (dto.routes ?: emptyList())
        val routeEntities = routes.map { RouteEntity(it.id, it.number, it.type, it.name) }
        val routeStops = routes.flatMap { r ->
            (r.stopIds ?: emptyList()).mapIndexed { index, stopId -> RouteStopEntity(r.id, index, stopId) }
        }
        val trips = (dto.trips ?: emptyList()).flatMap { t ->
            (t.times ?: emptyList()).mapNotNull { ScheduleUtils.parseMinutes(it) }
                .map { TripEntity(routeId = t.routeId, stopId = t.stopId, minutes = it, days = ScheduleUtils.maskOf(t.days)) }
        }
        if (stops.isEmpty()) throw IllegalStateException("Пустое расписание")
        db.withTransaction {
            dao.clearTrips(); dao.clearRouteStops(); dao.clearRoutes(); dao.clearStops()
            dao.insertStops(stops)
            dao.insertRoutes(routeEntities)
            dao.insertRouteStops(routeStops)
            dao.insertTrips(trips)
        }
    }
}
