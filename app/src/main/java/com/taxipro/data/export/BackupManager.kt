package com.taxipro.data.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.google.gson.GsonBuilder
import com.taxipro.data.db.AppDatabase
import com.taxipro.data.db.Ride
import com.taxipro.data.db.Shift
import com.taxipro.data.db.ShiftPauseSession
import com.taxipro.data.db.Tariff
import com.taxipro.data.db.TariffExpense
import com.taxipro.data.db.Zone
import com.taxipro.data.db.ZoneWaitSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class TaxiProBackup(
    val version: Int = 3,
    val createdAt: Long = System.currentTimeMillis(),
    val rides: List<Ride>? = emptyList(),
    val shifts: List<Shift>? = emptyList(),
    val tariffs: List<Tariff>? = emptyList(),
    val tariffExpenses: List<TariffExpense>? = emptyList(),
    val zones: List<Zone>? = emptyList(),
    val zoneWaitSessions: List<ZoneWaitSession>? = emptyList(),
    val shiftPauseSessions: List<ShiftPauseSession>? = emptyList(),
)

class BackupManager(private val context: Context) {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    suspend fun createBackup(): Uri = withContext(Dispatchers.IO) {
        val db = AppDatabase.getInstance(context)
        val backup = TaxiProBackup(
            rides = db.rideDao().getAllRidesOnce(),
            shifts = db.shiftDao().getAllShiftsOnce(),
            tariffs = db.tariffDao().getAll().first(),
            tariffExpenses = db.tariffExpenseDao().getAll().first(),
            zones = db.zoneDao().getAllZonesOnce(),
            zoneWaitSessions = db.zoneWaitDao().getAllSessionsOnce(),
            shiftPauseSessions = db.shiftPauseDao().getAllSessions().first(),
        )
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val file = File(context.cacheDir, "TaxiPro_Backup_${sdf.format(Date())}.taxipro")
        file.writeText(gson.toJson(backup))
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun restoreBackup(uri: Uri) = withContext(Dispatchers.IO) {
        val json = context.contentResolver.openInputStream(uri)
            ?.bufferedReader()
            ?.readText()
            ?: error("Cannot open backup file")

        val backup = gson.fromJson(json, TaxiProBackup::class.java)
            ?: error("Invalid backup format")

        require(backup.version in 1..3) { "Unsupported backup version" }

        val db = AppDatabase.getInstance(context)
        db.withTransaction {
            db.rideDao().deleteAll()
            db.zoneWaitDao().deleteAll()
            db.shiftPauseDao().deleteAll()
            db.shiftDao().deleteAll()
            db.tariffExpenseDao().deleteAll()
            db.tariffDao().deleteAll()
            db.zoneDao().deleteAll()

            backup.zones.orEmpty().forEach { db.zoneDao().insertZone(it) }
            backup.tariffs.orEmpty().forEach { db.tariffDao().upsert(it) }
            backup.tariffExpenses.orEmpty().forEach { db.tariffExpenseDao().upsert(it) }
            backup.shifts.orEmpty().forEach { db.shiftDao().insertShift(it) }
            backup.rides.orEmpty().forEach { db.rideDao().insertRide(it) }
            backup.zoneWaitSessions.orEmpty().forEach { db.zoneWaitDao().insertSession(it) }
            backup.shiftPauseSessions.orEmpty().forEach { db.shiftPauseDao().insertSession(it) }
        }
    }
}
