package de.mindfeat.app.model.datengrundlage.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;

import java.util.List;

@Dao
public interface EssensplanDAO {

    // CRUD-Operationen

    // Einen neuen Essensplan in der Datenbank speichern
    @Insert
    long einfuegen(Essensplan essensplan);

    // Einen vorhandenen Essensplan aktualisieren
    @Update
    int aktualisieren(Essensplan essensplan);

    // Einen vorhandenen Essensplan löschen
    @Delete
    int loeschen(Essensplan essensplan);

    // Alle gespeicherten Essenspläne nach Startdatum absteigend abrufen
    @Query("SELECT * FROM essensplaene ORDER BY startDatum DESC, id DESC")
    List<Essensplan> alleAbrufen();

    // Essenspläne abrufen, deren Enddatum vor dem angegebenen Stichtag liegt
    @Query("SELECT * FROM essensplaene WHERE endDatum < :stichtag")
    List<Essensplan> vorEnddatumAbrufen(String stichtag);

    // Einen Essensplan anhand seiner ID abrufen
    @Query("SELECT * FROM essensplaene WHERE id = :id")
    Essensplan nachIdAbrufen(int id);

    // Startdatum des zuerst gespeicherten Essensplans abrufen
    @Query("SELECT startDatum FROM essensplaene ORDER BY id ASC LIMIT 1")
    String erstesStartdatumAbrufen();
}
