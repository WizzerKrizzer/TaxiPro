package com.taxipro.data.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.google.gson.GsonBuilder
import com.taxipro.data.db.AppDatabase
import com.taxipro.data.db.Ride
import com.taxipro.data.db.Shift
import com.taxipro.data.db.Tariff
import com.taxipro.data.db.TariffExpense
import com.taxipro.data.db.Zone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class TaxiProBackup(
    val version: Int = 2,
    val createdAt: Long = System.currentTimeMillis(),
    val rides: List<Ride> = emptyList(),
    val shifts: List<Shift> = emptyList(),
    val tariffs: List<Tariff> = emptyList(),
    val tariffExpenses: List<TariffExpense> = emptyList(),
    val zones: List<Zone> = emptyList(),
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

        require(backup.version in 1..2) { "Unsupported backup version" }

        val db = AppDatabase.getInstance(context)
        db.withTransaction {
            db.rideDao().deleteAll()
            db.shiftDao().deleteAll()
            db.tariffExpenseDao().deleteAll()
            db.tariffDao().deleteAll()
            db.zoneDao().deleteAll()

            backup.zones.forEach { db.zoneDao().insertZone(it) }
            backup.tariffs.forEach { db.tariffDao().upsert(it) }
            backup.tariffExpenses.forEach { db.tariffExpenseDao().upsert(it) }
            backup.shifts.forEach { db.shiftDao().insertShift(it) }
            backup.rides.forEach { db.rideDao().insertRide(it) }
        }
    }
}
