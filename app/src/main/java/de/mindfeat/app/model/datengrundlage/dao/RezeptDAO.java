package de.mindfeat.app.model.datengrundlage.dao;


import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;

import java.util.List;

@Dao
public interface RezeptDAO {

    // CRUD-Operationen

    // Ein neues Rezept in der Datenbank speichern (long, weil Room standardmäßig long für IDs nutzt)
    @Insert
    long einfuegen(Rezept rezept);

    // Ein vorhandenes Rezept aktualisieren
    @Update
    int aktualisieren(Rezept rezept);

    // Ein Rezept aus der Datenbank löschen
    @Delete
    int loeschen(Rezept rezept);

    // Nur vollständige Rezepte mit mindestens einer Zutat abrufen
    @Query("SELECT r.* FROM rezepte r " +
            "WHERE EXISTS (" +
            "SELECT 1 FROM rezept_zutaten rz " +
            "WHERE rz.rezeptId = r.id" +
            ") ORDER BY r.titel COLLATE NOCASE ASC")
    List<Rezept> alleAbrufen();

    // Nur vollständige Rezepte anhand von Titel, Kategorie oder Zutat suchen
    @Query("SELECT DISTINCT rezepte.* FROM rezepte " +
            "WHERE (" +
            "titel LIKE '%' || :suchtext || '%' COLLATE NOCASE " +
            "OR id IN (" +
            "SELECT rk.rezeptId FROM rezept_kategorien rk " +
            "INNER JOIN kategorien k ON k.id = rk.kategorieId " +
            "WHERE k.name LIKE '%' || :suchtext || '%' COLLATE NOCASE" +
            ") " +
            "OR id IN (" +
            "SELECT rz.rezeptId FROM rezept_zutaten rz " +
            "INNER JOIN zutaten z ON z.id = rz.zutatId " +
            "WHERE z.name LIKE '%' || :suchtext || '%' COLLATE NOCASE" +
            ")" +
            ") " +
            "AND EXISTS (" +
            "SELECT 1 FROM rezept_zutaten rz2 " +
            "WHERE rz2.rezeptId = rezepte.id" +
            ") " +
            "ORDER BY titel COLLATE NOCASE ASC")
    List<Rezept> nachSuchtextAbrufen(String suchtext);

    // Alle Rezepte und freien Essenseinträge für den Essensplan abrufen
    @Query("SELECT * FROM rezepte ORDER BY titel COLLATE NOCASE ASC")
    List<Rezept> alleFuerEssensplanAbrufen();


    // Rezepte und freie Essenseinträge anhand des Titels suchen
    @Query("SELECT * FROM rezepte " +
            "WHERE titel LIKE '%' || :suchtext || '%' COLLATE NOCASE " +
            "ORDER BY titel COLLATE NOCASE ASC")
    List<Rezept> fuerEssensplanNachSuchtextAbrufen(String suchtext);


    // Ein vollständiges Rezept anhand seines exakten Titels finden
    @Query("SELECT r.* FROM rezepte r " +
            "WHERE r.titel = :titel COLLATE NOCASE " +
            "AND EXISTS (" +
            "SELECT 1 FROM rezept_zutaten rz " +
            "WHERE rz.rezeptId = r.id" +
            ") LIMIT 1")
    Rezept nachTitelMitZutatenAbrufen(String titel);


    // Einen freien Eintrag anhand seines exakten Titels finden
    @Query("SELECT r.* FROM rezepte r " +
            "WHERE r.titel = :titel COLLATE NOCASE " +
            "AND NOT EXISTS (" +
            "SELECT 1 FROM rezept_zutaten rz " +
            "WHERE rz.rezeptId = r.id" +
            ") LIMIT 1")
    Rezept nachTitelOhneZutatenAbrufen(String titel);

    // Ein Rezept anhand seiner ID abrufen
    @Query("SELECT * FROM rezepte WHERE id = :id")
    Rezept nachIdAbrufen(int id);
}
