package eu.dns3d.epfcockpit.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    // `endedAt > 0` filtert in-progress-Trips raus: der TripCoordinator legt
    // bei erstem Telemetrie-Sample eine Placeholder-Row an (endedAt=0) damit
    // der LocationCollector die Row-ID für die Foreign-Key-Verknüpfung der
    // Waypoints hat. Finalisiert wird sie erst beim Disconnect mit dem echten
    // endedAt — vorher gehört der Trip nicht in die History-UI.
    @Query("SELECT * FROM trips WHERE endedAt > 0 ORDER BY endedAt DESC")
    fun observeAll(): Flow<List<Trip>>

    /** Abgeschlossene Fahrten, die der Web-Server noch nicht quittiert hat. */
    @Query("SELECT * FROM trips WHERE endedAt > 0 AND syncedAt = 0 ORDER BY endedAt ASC")
    suspend fun getUnsynced(): List<Trip>

    @Query("UPDATE trips SET syncedAt = :at WHERE id = :id")
    suspend fun markSynced(id: Long, at: Long)

    /** Anderer Server (URL geändert): alles gilt wieder als nicht synchronisiert. */
    @Query("UPDATE trips SET syncedAt = 0")
    suspend fun resetSynced()

    @Insert
    suspend fun insert(trip: Trip): Long

    @Update
    suspend fun update(trip: Trip)

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun delete(id: Long)

    /** Alle abgeschlossenen Fahrten löschen — die laufende (endedAt ≤ 0) bleibt. */
    @Query("DELETE FROM trips WHERE endedAt > 0")
    suspend fun clear()

    /**
     * Cleanup für abgebrochene Trips (App-Crash mit-mit-Trip, Force-Stop usw.):
     * löscht alle Placeholder-Rows ohne nennenswerte Strecke. Wird beim
     * Coordinator-Startup einmal aufgerufen. Cascade entfernt auch die Locations.
     */
    @Query("DELETE FROM trips WHERE endedAt <= 0 AND distanceKm < :minDistanceKm")
    suspend fun deleteOrphans(minDistanceKm: Float)

    /** Zwischenstände von Fahrten, deren Prozess vor dem Finalisieren starb (siehe [asCheckpoint]). */
    @Query("SELECT * FROM trips WHERE endedAt < 0")
    suspend fun interruptedTrips(): List<Trip>

    // --- TripLocation ----------------------------------------------------------
    // GPS-Waypoints werden per FK an [Trip.id] gehängt. CASCADE-Delete in der
    // Entity sorgt dafür, dass die Waypoints beim Trip-Delete automatisch
    // verschwinden — wir müssen keinen extra Cleanup aufrufen.

    @Insert
    suspend fun insertLocation(location: TripLocation): Long

    /** Waypoints außerhalb des Fahrt-Fensters verwerfen (Standzeit vor/nach der Fahrt). */
    @Query("DELETE FROM trip_locations WHERE tripRowId = :tripRowId AND (ts < :from OR ts > :to)")
    suspend fun trimLocations(tripRowId: Long, from: Long, to: Long)

    @Query("SELECT * FROM trip_locations WHERE tripRowId = :tripRowId ORDER BY ts ASC")
    suspend fun locationsForTrip(tripRowId: Long): List<TripLocation>
}
