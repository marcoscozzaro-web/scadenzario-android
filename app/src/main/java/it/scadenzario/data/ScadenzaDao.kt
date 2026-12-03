package it.scadenzario.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScadenzaDao {
    @Query("SELECT * FROM scadenze ORDER BY stato ASC, dataScadenza ASC")
    fun osservaTutte(): Flow<List<Scadenza>>

    @Query("SELECT * FROM scadenze WHERE id = :id")
    fun osserva(id: Long): Flow<Scadenza?>

    @Query("SELECT * FROM scadenze WHERE id = :id")
    suspend fun trova(id: Long): Scadenza?

    @Insert
    suspend fun inserisci(scadenza: Scadenza): Long

    @Update
    suspend fun aggiorna(scadenza: Scadenza)

    @Delete
    suspend fun elimina(scadenza: Scadenza)
}
