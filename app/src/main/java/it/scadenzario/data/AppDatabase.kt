package it.scadenzario.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun daLocalDate(data: LocalDate?): Long? = data?.toEpochDay()

    @TypeConverter
    fun aLocalDate(giorni: Long?): LocalDate? = giorni?.let(LocalDate::ofEpochDay)
}

// TODO fase 2: cifrare il database con SQLCipher (vedi documento di progetto).
@Database(entities = [Scadenza::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scadenzaDao(): ScadenzaDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "scadenzario.db").build()
    }
}
