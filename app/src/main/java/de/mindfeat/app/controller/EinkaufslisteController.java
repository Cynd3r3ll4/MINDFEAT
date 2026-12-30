package de.mindfeat.app.controller;

import android.content.SharedPreferences;

import de.mindfeat.app.model.vermittler.EinkaufslisteVermittler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

public class EinkaufslisteController {

    private static final String SCHLUESSEL_ERLEDIGTE_REIHENFOLGE = "erledigte_einkaufslistenelemente";
    private static final int MAX_ERLEDIGTE_EINTRAEGE = 20;
    private final EinkaufslisteVermittler einkaufslisteVermittler;
    private final Executor hintergrundExecutor;
    private final Executor rueckgabeExecutor;
    private final SharedPreferences sharedPreferences;

    public EinkaufslisteController(EinkaufslisteVermittler einkaufslisteVermittler, Executor hintergrundExecutor, Executor rueckgabeExecutor, SharedPreferences sharedPreferences) {
        if (einkaufslisteVermittler == null || hintergrundExecutor == null || rueckgabeExecutor == null || sharedPreferences == null) {
            throw new IllegalArgumentException("Vermittler, Executoren und SharedPreferences müssen angegeben werden.");
        }
        this.einkaufslisteVermittler = einkaufslisteVermittler;
        this.hintergrundExecutor = hintergrundExecutor;
        this.rueckgabeExecutor = rueckgabeExecutor;
        this.sharedPreferences = sharedPreferences;
    }

    // Die gesamte Einkaufsliste mit Zutaten und Beiträgen abrufen
    public void alleAbrufen(Callback<List<EinkaufslisteVermittler.EinkaufslistenDetails>> callback) {
        ausfuehren(() -> {
            List<EinkaufslisteVermittler.EinkaufslistenDetails> alleElemente = einkaufslisteVermittler.alleAbrufen();
            return reihenfolgeAnwenden(alleElemente);
        }, callback);
    }

    // Ein Element manuell zur Einkaufsliste hinzufügen
    public void manuellHinzufuegen(String zutatName, Double menge, String einheit, Callback<Integer> callback) {
        ausfuehren(() -> einkaufslisteVermittler.manuellHinzufuegen(zutatName, menge, einheit), callback);
    }

    // Zutaten eines Essensplans in die Einkaufsliste übernehmen
    public void ausEssensplanHinzufuegen(int essensplanId, Callback<Void> callback) {
        ausfuehren(() -> {einkaufslisteVermittler.ausEssensplanHinzufuegen(essensplanId);return null;}, callback);
    }

    // Alle Beiträge eines Essensplans aus der Einkaufsliste entfernen
    public void ausEssensplanEntfernen(int essensplanId, Callback<Void> callback) {
        ausfuehren(() -> {einkaufslisteVermittler.ausEssensplanEntfernen(essensplanId);return null;}, callback);
    }

    // Einen Essensplan einschließlich seiner Einkaufslistenbeiträge löschen
    public void essensplanLoeschen(int essensplanId, Callback<Void> callback) {
        ausfuehren(() -> {einkaufslisteVermittler.essensplanLoeschen(essensplanId);return null;}, callback);
    }

    // Einen einzelnen Einkaufslistenbeitrag entfernen
    public void beitragEntfernen(int beitragId, Callback<Void> callback) {
        ausfuehren(() -> {einkaufslisteVermittler.beitragEntfernen(beitragId);return null;}, callback);
    }

    // Den Erledigt-Status eines Einkaufslistenelements ändern
    public void erledigtSetzen(int elementId, boolean erledigt, Callback<Void> callback) {
        ausfuehren(() -> {
            einkaufslisteVermittler.erledigtSetzen(elementId, erledigt);
            if (erledigt) {
                erledigteIdVorneEinfuegen(elementId);
            } else {
                erledigteIdEntfernen(elementId);
            }
            return null;
        }, callback);
    }

    // Ein Einkaufslistenelement einschließlich seiner Beiträge löschen
    public void loeschen(int elementId, Callback<Void> callback) {
        ausfuehren(() -> {einkaufslisteVermittler.loeschen(elementId);return null;}, callback);
    }

    // Führt eine Operation im Hintergrund aus und gibt das Ergebnis zurück
    private <T> void ausfuehren(Operation<T> operation, Callback<T> callback) {
        if (callback == null) {
            throw new IllegalArgumentException("Ein Callback muss angegeben werden.");
        }
        hintergrundExecutor.execute(() -> {
            T ergebnis = null;
            Exception fehler = null;
            try {
                ergebnis = operation.ausfuehren();
            } catch (Exception exception) {
                fehler = exception;
            }
            final T rueckgabe = ergebnis;
            final Exception rueckgabeFehler = fehler;
            rueckgabeExecutor.execute(() -> {
                if (rueckgabeFehler == null) {
                    callback.beiErfolg(rueckgabe);
                } else {
                    callback.beiFehler(rueckgabeFehler);
                }
            });
        });
    }

    // Callback für Ergebnisse und Fehler
    public interface Callback<T> {

        void beiErfolg(T ergebnis);
        void beiFehler(Exception exception);
    }

    // Funktionale Schnittstelle für die auszuführende Operation
    private interface Operation<T> {

        T ausfuehren();
    }

    // Die gespeicherten IDs in ihrer Reihenfolge auslesen
    private List<Integer> erledigteIdsAbrufen() {
        String gespeicherteIds = sharedPreferences.getString(
                SCHLUESSEL_ERLEDIGTE_REIHENFOLGE, ""
        );

        List<Integer> ids = new ArrayList<>();

        if (gespeicherteIds == null || gespeicherteIds.isEmpty()) {
            return ids;
        }

        Set<Integer> bereitsEnthalten = new HashSet<>();

        String[] teile = gespeicherteIds.split(",");

        for (String teil : teile) {
            try {
                int id = Integer.parseInt(teil.trim());

                if (id > 0 && bereitsEnthalten.add(id)) {
                    ids.add(id);
                }

            } catch (NumberFormatException ignored) {
                // Ungültige gespeicherte Einträge werden übersprungen.
            }
        }

        return ids;
    }


    // Die Reihenfolge der IDs dauerhaft speichern
    private void erledigteIdsSpeichern(List<Integer> ids) {
        StringBuilder gespeicherteIds = new StringBuilder();

        for (Integer id : ids) {
            if (gespeicherteIds.length() > 0) {
                gespeicherteIds.append(",");
            }

            gespeicherteIds.append(id);
        }

        sharedPreferences.edit()
                .putString(
                        SCHLUESSEL_ERLEDIGTE_REIHENFOLGE,
                        gespeicherteIds.toString()
                )
                .apply();
    }


    // Einen neu erledigten Eintrag an den Anfang setzen
    private void erledigteIdVorneEinfuegen(int elementId) {
        List<Integer> ids = erledigteIdsAbrufen();

        ids.remove(Integer.valueOf(elementId));
        ids.add(0, elementId);

        while (ids.size() > MAX_ERLEDIGTE_EINTRAEGE) {
            ids.remove(ids.size() - 1);
        }

        erledigteIdsSpeichern(ids);
    }


    // Einen wieder geöffneten Eintrag aus der Erledigt-Reihenfolge entfernen
    private void erledigteIdEntfernen(int elementId) {
        List<Integer> ids = erledigteIdsAbrufen();

        ids.remove(Integer.valueOf(elementId));

        erledigteIdsSpeichern(ids);
    }


    // Die gespeicherte Reihenfolge mit dem aktuellen Datenbankbestand abgleichen
    private List<EinkaufslisteVermittler.EinkaufslistenDetails> reihenfolgeAnwenden(List<EinkaufslisteVermittler.EinkaufslistenDetails> alleElemente) {
        List<EinkaufslisteVermittler.EinkaufslistenDetails> offeneElemente = new ArrayList<>();
        Map<Integer, EinkaufslisteVermittler.EinkaufslistenDetails> erledigteElemente = new HashMap<>();
        for (EinkaufslisteVermittler.EinkaufslistenDetails details : alleElemente) {
            if (details.getElement().isErledigt()) {
                erledigteElemente.put(details.getElement().getId(), details);
            } else {
                offeneElemente.add(details);
            }
        }
        List<Integer> gespeicherteIds = erledigteIdsAbrufen();
        List<Integer> bereinigteIds = new ArrayList<>();
        Set<Integer> bereitsEnthalten = new HashSet<>();
        for (Integer id : gespeicherteIds) {
            if (erledigteElemente.containsKey(id) && bereitsEnthalten.add(id)) {
                bereinigteIds.add(id);
            }
        }
        List<Integer> fehlendeIds = new ArrayList<>(erledigteElemente.keySet());
        Collections.sort(fehlendeIds, Comparator.reverseOrder());
        for (Integer id : fehlendeIds) {
            if (bereitsEnthalten.add(id)) {
                bereinigteIds.add(id);
            }
        }
        if (bereinigteIds.size() > MAX_ERLEDIGTE_EINTRAEGE) {
            bereinigteIds = new ArrayList<>(bereinigteIds.subList(0, MAX_ERLEDIGTE_EINTRAEGE));
        }
        erledigteIdsSpeichern(bereinigteIds);
        List<EinkaufslisteVermittler.EinkaufslistenDetails> ergebnis = new ArrayList<>(offeneElemente);
        for (Integer id : bereinigteIds) {
            ergebnis.add(erledigteElemente.get(id));
        }
        return ergebnis;
    }

    // Menge und Einheit eines Einkaufslistenelements anpassen
    public void elementAnpassen(int elementId, Double neueMenge, String neueEinheit, Callback<Void> callback) {
        ausfuehren(() -> {
            einkaufslisteVermittler.elementAnpassen(elementId, neueMenge, neueEinheit);
            return null;
        }, callback);
    }
}
