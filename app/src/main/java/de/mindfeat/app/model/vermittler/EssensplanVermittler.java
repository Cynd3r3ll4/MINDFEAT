package de.mindfeat.app.model.vermittler;

import de.mindfeat.app.model.datengrundlage.ZentraleDatenbank;
import de.mindfeat.app.model.datengrundlage.dao.EssensplanDAO;
import de.mindfeat.app.model.datengrundlage.dao.InhaltEssensplanDAO;
import de.mindfeat.app.model.datengrundlage.entitaeten.Essensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.InhaltEssensplan;
import de.mindfeat.app.model.datengrundlage.entitaeten.Rezept;
import de.mindfeat.app.model.datengrundlage.entitaeten.RezeptKategorie;
import de.mindfeat.app.model.datengrundlage.entitaeten.RezeptZutat;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class EssensplanVermittler {

    private final EssensplanDAO essensplanDAO;
    private final InhaltEssensplanDAO inhaltEssensplanDAO;
    private final RezeptVermittler rezeptVermittler;
    private final ZentraleDatenbank datenbank;

    public EssensplanVermittler(ZentraleDatenbank datenbank) {
        if (datenbank == null) {
            throw new IllegalArgumentException("Eine Datenbank muss gewählt werden.");
        }
        this.datenbank = datenbank;
        this.essensplanDAO = datenbank.essensplanDAO();
        this.inhaltEssensplanDAO = datenbank.inhaltEssensplanDAO();
        this.rezeptVermittler = new RezeptVermittler(datenbank);
    }

    // Rezepte und freie Einträge für die Essensplan-Erstellung suchen
    public List<Rezept> essensplanEintraegeAbrufen(String suchtext) {
        return rezeptVermittler.essensplanEintraegeAbrufen(suchtext);
    }

    // Einen neuen Essensplan vollständig anlegen
    public long anlegen(Essensplan essensplan) {
        if (essensplan == null) {
            throw new IllegalArgumentException("Ein Essensplan muss ausgewählt sein.");
        }
        long id = essensplanDAO.einfuegen(essensplan);
        essensplan.setId((int) id);
        return id;
    }

    // Standardportionen für mehrere Essenseinträge anhand ihrer Titel ermitteln
    public Map<String, Integer> standardPortionenFuerTitelAbrufen(List<String> titel) {
        Map<String, Integer> ergebnis = new HashMap<>();
        if (titel == null) {
            return ergebnis;
        }
        for (String einzelnerTitel : titel) {
            if (einzelnerTitel == null || einzelnerTitel.trim().isEmpty()) {
                continue;
            }
            String bereinigterTitel = einzelnerTitel.trim();
            String schluessel = bereinigterTitel.toLowerCase(Locale.ROOT);
            Rezept rezept = rezeptVermittler.nachTitelMitZutatenAbrufen(bereinigterTitel);
            int portionen = rezept != null ? rezept.getPortionen() : 1;
            ergebnis.put(schluessel, portionen);
        }
        return ergebnis;
    }

    // Essensplan einschließlich aller Tages-Einträge speichern
    public long anlegenMitEintraegen(Essensplan essensplan, List<EintragAngabe> eintraege) {
        if (essensplan == null) {
            throw new IllegalArgumentException(
                    "Ein Essensplan muss ausgewählt sein.");
        }
        final long[] essensplanId = {0};
        datenbank.runInTransaction(() -> {
            essensplanId[0] = anlegen(essensplan);
            if (eintraege == null) {
                return;
            }
            for (EintragAngabe angabe : eintraege) {
                if (angabe == null) {
                    throw new IllegalArgumentException(
                            "Ein Essenseintrag darf nicht null sein.");
                }
                int rezeptId;
                if (angabe.getRezeptId() != null) {
                    rezeptId = angabe.getRezeptId();
                } else {
                    Rezept rezept = rezeptVermittler.freienEintragNachTitelAbrufenOderAnlegen(angabe.getTitel());
                    rezeptId = rezept.getId();
                }
                RezeptVermittler.RezeptDetails rezeptDetails = rezeptVermittler.nachIdMitDetailsAbrufen(rezeptId);
                if (rezeptDetails == null) {
                    throw new IllegalArgumentException("Das ausgewählte Rezept existiert nicht.");
                }
                int standardPortionen = rezeptDetails.getRezept().getPortionen();
                int portionen = angabe.getPortionen() != null ? angabe.getPortionen() : standardPortionen;
                InhaltEssensplan neuerEintrag = new InhaltEssensplan((int) essensplanId[0], rezeptId, angabe.getDatum(), portionen, standardPortionen);
                inhaltEssensplanDAO.einfuegen(neuerEintrag);
            }
        });
        return essensplanId[0];
    }

    // Einen vorhandenen Plan bearbeiten
    public void bearbeiten(Essensplan essensplan) {
        if (essensplan == null) {
            throw new IllegalArgumentException("Ein Essensplan muss ausgewählt sein.");
        }
        if (essensplan.getId() < 1
                || essensplanDAO.nachIdAbrufen(essensplan.getId()) == null) {
            throw new IllegalArgumentException("Dieser Essensplan existiert nicht.");
        }
        LocalDate startDatum = parseDatum(essensplan.getStartDatum());
        LocalDate endDatum = parseDatum(essensplan.getEndDatum());
        List<InhaltEssensplan> eintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplan.getId());
        for (InhaltEssensplan eintrag : eintraege) {
            LocalDate eintragsDatum = parseDatum(eintrag.getDatum());
            if (eintragsDatum.isBefore(startDatum)
                    || eintragsDatum.isAfter(endDatum)) {
                throw new IllegalArgumentException(
                        "Der Zeitraum kann nicht geändert werden, da dadurch bestehende Essenseinträge außerhalb des Plan-Zeitraums liegen würden.");
            }
        }
        essensplanDAO.aktualisieren(essensplan);
    }

    // Einen vorhandenen Essensplan einschließlich seiner Einträge bearbeiten
    public void bearbeitenMitEintraegen(Essensplan essensplan, List<EintragAngabe> neueEintraege) {
        if (essensplan == null) {
            throw new IllegalArgumentException("Ein Essensplan muss ausgewählt sein.");
        }
        int essensplanId = essensplan.getId();
        if (essensplanId < 1 || essensplanDAO.nachIdAbrufen(essensplanId) == null) {
            throw new IllegalArgumentException("Dieser Essensplan existiert nicht.");
        }
        LocalDate startDatum = parseDatum(essensplan.getStartDatum());
        LocalDate endDatum = parseDatum(essensplan.getEndDatum());
        datenbank.runInTransaction(() -> {
            List<InhaltEssensplan> alteEintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId);
            Map<String, ArrayDeque<InhaltEssensplan>> alteEintraegeNachSchluessel = new HashMap<>();
            for (InhaltEssensplan eintrag : alteEintraege) {
                String schluessel = eintrag.getDatum() + "#" + eintrag.getRezeptId();
                alteEintraegeNachSchluessel.computeIfAbsent(schluessel, key -> new ArrayDeque<>()).addLast(eintrag);
            }
            List<InhaltEssensplan> zuSpeicherndeEintraege = new ArrayList<>();
            if (neueEintraege != null) {
                for (EintragAngabe angabe : neueEintraege) {
                    if (angabe == null) {
                        throw new IllegalArgumentException("Ein Essenseintrag darf nicht null sein.");
                    }
                    LocalDate eintragsDatum = parseDatum(angabe.getDatum());
                    if (eintragsDatum.isBefore(startDatum) || eintragsDatum.isAfter(endDatum)) {
                        throw new IllegalArgumentException("Ein Essenseintrag liegt außerhalb des Plan-Zeitraums.");
                    }
                    int rezeptId;
                    if (angabe.getRezeptId() != null) {
                        rezeptId = angabe.getRezeptId();
                    } else {
                        Rezept rezept = rezeptVermittler.freienEintragNachTitelAbrufenOderAnlegen(angabe.getTitel());
                        rezeptId = rezept.getId();
                    }
                    String schluessel = angabe.getDatum() + "#" + rezeptId;
                    ArrayDeque<InhaltEssensplan> passendeAlteintraege = alteEintraegeNachSchluessel.get(schluessel);
                    if (passendeAlteintraege != null && !passendeAlteintraege.isEmpty()) {
                        InhaltEssensplan bestehenderEintrag = passendeAlteintraege.removeFirst();
                        if (angabe.getPortionen() != null) {
                            bestehenderEintrag.setPortionen(angabe.getPortionen());
                        }
                        zuSpeicherndeEintraege.add(bestehenderEintrag);
                    } else {
                        RezeptVermittler.RezeptDetails rezeptDetails = rezeptVermittler.nachIdMitDetailsAbrufen(rezeptId);
                        if (rezeptDetails == null) {
                            throw new IllegalArgumentException("Das ausgewählte Rezept existiert nicht.");
                        }
                        int standardPortionen = rezeptDetails.getRezept().getPortionen();
                        int portionen = angabe.getPortionen() != null ? angabe.getPortionen() : standardPortionen;
                        InhaltEssensplan neuerEintrag = new InhaltEssensplan(essensplanId, rezeptId, angabe.getDatum(), portionen, standardPortionen);
                        zuSpeicherndeEintraege.add(neuerEintrag);
                    }
                }
            }
            essensplanDAO.aktualisieren(essensplan);
            for (InhaltEssensplan eintrag : zuSpeicherndeEintraege) {
                if (eintrag.getId() == 0) {
                    inhaltEssensplanDAO.einfuegen(eintrag);
                } else {
                    inhaltEssensplanDAO.aktualisieren(eintrag);
                }
            }
            for (ArrayDeque<InhaltEssensplan> verbleibendeEintraege : alteEintraegeNachSchluessel.values()) {
                while (!verbleibendeEintraege.isEmpty()) {
                    InhaltEssensplan zuEntfernenderEintrag = verbleibendeEintraege.removeFirst();
                    inhaltEssensplanDAO.loeschen(zuEntfernenderEintrag);
                }
            }
        });
    }

    //Liste aller gespeicherten Pläne
    public List<Essensplan> alleAbrufen() {
        return essensplanDAO.alleAbrufen();
    }

    // Essenspläne abrufen, deren Enddatum vor dem Stichtag liegt
    public List<Essensplan> abgelaufeneAbrufen(String stichtag) {
        if (stichtag == null || stichtag.trim().isEmpty()) {
            throw new IllegalArgumentException("Ein gültiger Stichtag muss angegeben werden.");
        }
        try {
            LocalDate.parse(stichtag);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Der Stichtag ist ungültig.", exception);
        }
        return essensplanDAO.vorEnddatumAbrufen(stichtag);
    }

    // Einen Plan inkl. Mahlzeiten und Rezeptdetails aufrufen
    public EssensplanDetails nachIdMitDetailsAbrufen(int essensplanId) {
        pruefeId(essensplanId, "Essensplan-ID");
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        if (essensplan == null) {
            return null;
        }
        List<InhaltEssensplan> eintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId);
        List<InhaltMitRezept> eintraegeMitRezept = new ArrayList<>();
        for (InhaltEssensplan eintrag : eintraege) {
            RezeptVermittler.RezeptDetails rezeptDetails = rezeptVermittler.nachIdMitDetailsAbrufen(eintrag.getRezeptId());
            if (rezeptDetails != null) {
                eintraegeMitRezept.add(new InhaltMitRezept(eintrag, rezeptDetails));
            }
        }
        return new EssensplanDetails(essensplan, eintraegeMitRezept);
    }

    // EIn Rezept an einem bestimmten Datum dem Plan hinzufügen
    public long inhaltHinzufuegen(int essensplanId, int rezeptId, String datum) {
        pruefeId(essensplanId, "Essensplan-ID");
        pruefeId(rezeptId, "Rezept-ID");
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        if (essensplan == null) {
            throw new IllegalArgumentException("Dieser Essensplan existiert nicht.");
        }
        RezeptVermittler.RezeptDetails rezeptDetails = rezeptVermittler.nachIdMitDetailsAbrufen(rezeptId);
        if (rezeptDetails == null) {
            throw new IllegalArgumentException("Dieses Rezept existiert nicht.");
        }
        LocalDate eintragsDatum = parseDatum(datum);
        LocalDate startDatum = parseDatum(essensplan.getStartDatum());
        LocalDate endDatum = parseDatum(essensplan.getEndDatum());
        if (eintragsDatum.isBefore(startDatum)
                || eintragsDatum.isAfter(endDatum)) {
            throw new IllegalArgumentException("Das Datum liegt außerhalb des Essensplanzeitraums.");
        }
        int portionen = rezeptDetails.getRezept().getPortionen();
        InhaltEssensplan inhaltEssensplan = new InhaltEssensplan(essensplanId, rezeptId, datum, portionen, portionen);
        return inhaltEssensplanDAO.einfuegen(inhaltEssensplan);
    }

    // Einen einzelnen Essensplan-Eintrag entfernen
    public void inhaltEntfernen(int eintragId) {
        pruefeId(eintragId, "Eintrags-ID");
        InhaltEssensplan eintrag = inhaltEssensplanDAO.nachIdAbrufen(eintragId);
        if (eintrag == null) {
            throw new IllegalArgumentException("Dieser Essensplaneintrag existiert nicht.");
        }
        inhaltEssensplanDAO.loeschen(eintrag);
    }

    // Einen Essensplan inkl. seiner Einträge löschen
    public void loeschen(int essensplanId) {
        pruefeId(essensplanId, "Essensplan-ID");
        Essensplan essensplan = essensplanDAO.nachIdAbrufen(essensplanId);
        if (essensplan == null) {
            throw new IllegalArgumentException("Dieser Essensplan existiert nicht.");
        }
        essensplanDAO.loeschen(essensplan);
    }

    // Einen Vorschlag für den gesamten Essensplan ermitteln (Default: random, ergänzt durch Kategorie-Filter + Nachhaltigkeit)
    public List<RezeptVermittler.RezeptDetails> vorschlaegeErmitteln(int essensplanId, List<Integer> kategorieIds, boolean nachhaltigkeitAktiviert) {
        pruefeId(essensplanId, "Essensplan-ID");
        if (essensplanDAO.nachIdAbrufen(essensplanId) == null) {
            throw new IllegalArgumentException("Dieser Essensplan existiert nicht.");
        }
        Set<Integer> ausgewaehlteKategorien = new HashSet<>();
        if (kategorieIds != null) {
            for (Integer kategorieId : kategorieIds) {
                if (kategorieId == null || kategorieId < 1) {
                    throw new IllegalArgumentException("Eine gültige Kategorie muss ausgewählt sein.");
                }
                ausgewaehlteKategorien.add(kategorieId);
            }
        }
        Set<Integer> bereitsVerwendeteZutaten = new HashSet<>();
        if (nachhaltigkeitAktiviert) {
            List<InhaltEssensplan> vorhandeneEintraege = inhaltEssensplanDAO.nachEssensplanIdAbrufen(essensplanId);
            for (InhaltEssensplan eintrag : vorhandeneEintraege) {
                RezeptVermittler.RezeptDetails details = rezeptVermittler.nachIdMitDetailsAbrufen(eintrag.getRezeptId());
                if (details == null) {
                    continue;
                }
                for (RezeptZutat rezeptZutat : details.getRezeptZutaten()) {
                    bereitsVerwendeteZutaten.add(rezeptZutat.getZutatId());
                }
            }
        }
        List<RezeptVermittler.RezeptDetails> vorschlaege = new ArrayList<>();
        List<Rezept> alleRezepte = rezeptVermittler.alleAbrufen();
        for (Rezept rezept : alleRezepte) {
            RezeptVermittler.RezeptDetails details = rezeptVermittler.nachIdMitDetailsAbrufen(rezept.getId());
            if (details == null) {
                continue;
            }
            boolean kategorieErfuellt = ausgewaehlteKategorien.isEmpty()
                            || hatEineKategorie(details, ausgewaehlteKategorien);
            boolean nachhaltigkeitErfuellt = !nachhaltigkeitAktiviert
                            || hatGemeinsameZutat(details, bereitsVerwendeteZutaten);
            if (kategorieErfuellt && nachhaltigkeitErfuellt) {
                vorschlaege.add(details);
            }
        }
        Collections.shuffle(vorschlaege);
        return vorschlaege;
    }

    // Einen Vorschlag für ein einzelnes Rezept machen
    public RezeptVermittler.RezeptDetails zufaelligenVorschlagErmitteln(int essensplanId, List<Integer> kategorieIds, boolean nachhaltigkeitAktiviert) {
        List<RezeptVermittler.RezeptDetails> vorschlaege = vorschlaegeErmitteln(essensplanId, kategorieIds, nachhaltigkeitAktiviert);
        if (vorschlaege.isEmpty()) {
            return null;
        }
        return vorschlaege.get(0);
    }

    // Vorschläge für den gesamten Zeitraum anhand der unabhängigen Blöcke generieren
    public List<List<String>> vorschlaegeFuerZeitraumErmitteln(List<List<Integer>> kategorienProBlock, List<Boolean> nachhaltigkeitProBlock, List<List<String>> vorhandeneTitelProTag) {
        return vorschlaegeInternErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelProTag, null);
    }


    // Vorschläge für einen einzelnen Tag anhand der unabhängigen Blöcke generieren
    public List<List<String>> vorschlaegeFuerTagErmitteln(List<List<Integer>> kategorienProBlock, List<Boolean> nachhaltigkeitProBlock, List<String> vorhandeneTitelAmTag, List<String> alleVorhandenenTitel) {
        List<List<String>> vorhandeneTitelProTag = new ArrayList<>();
        vorhandeneTitelProTag.add(vorhandeneTitelAmTag == null ? new ArrayList<>() : new ArrayList<>(vorhandeneTitelAmTag));
        List<List<String>> ergebnis = vorschlaegeInternErmitteln(kategorienProBlock, nachhaltigkeitProBlock, vorhandeneTitelProTag, alleVorhandenenTitel);
        return ergebnis;
    }

    // Gemeinsame Vorschlagslogik für Zeitraum- und Tagesgenerierung
    private List<List<String>> vorschlaegeInternErmitteln(List<List<Integer>> kategorienProBlock, List<Boolean> nachhaltigkeitProBlock, List<List<String>> vorhandeneTitelProTag, List<String> nachhaltigkeitsStartTitel) {
        if (kategorienProBlock == null || nachhaltigkeitProBlock == null || vorhandeneTitelProTag == null || kategorienProBlock.size() != nachhaltigkeitProBlock.size()) {
            throw new IllegalArgumentException("Die Vorschlagskriterien sind unvollständig.");
        }
        int blockAnzahl = kategorienProBlock.size();
        List<RezeptVermittler.RezeptDetails> alleRezeptDetails = new ArrayList<>();
        for (Rezept rezept : rezeptVermittler.alleAbrufen()) {
            RezeptVermittler.RezeptDetails details = rezeptVermittler.nachIdMitDetailsAbrufen(rezept.getId());
            if (details != null) {
                alleRezeptDetails.add(details);
            }
        }
        java.util.Map<String, RezeptVermittler.RezeptDetails> rezepteNachTitel = new java.util.HashMap<>();
        for (RezeptVermittler.RezeptDetails details : alleRezeptDetails) {
            String titel = details.getRezept().getTitel();
            if (titel != null) {
                rezepteNachTitel.put(titel.trim().toLowerCase(java.util.Locale.ROOT), details);
            }
        }
        List<List<String>> ergebnis = new ArrayList<>();
        for (List<String> vorhandeneTitel : vorhandeneTitelProTag) {
            List<String> tagesErgebnis = new ArrayList<>();
            if (vorhandeneTitel != null) {
                for (String titel : vorhandeneTitel) {
                    tagesErgebnis.add(titel == null ? "" : titel.trim());
                }
            }
            while (tagesErgebnis.size() < blockAnzahl) {
                tagesErgebnis.add("");
            }
            ergebnis.add(tagesErgebnis);
        }
        for (int blockIndex = 0; blockIndex < blockAnzahl; blockIndex++) {
            List<Integer> kategorien = kategorienProBlock.get(blockIndex);
            boolean nachhaltigkeitAktiv = Boolean.TRUE.equals(nachhaltigkeitProBlock.get(blockIndex));
            Set<Integer> verwendeteZutaten = new HashSet<>();
            if (nachhaltigkeitAktiv && nachhaltigkeitsStartTitel != null) {
                for (String titel : nachhaltigkeitsStartTitel) {
                    if (titel == null || titel.trim().isEmpty()) {
                        continue;
                    }
                    RezeptVermittler.RezeptDetails vorhandenesRezept = rezepteNachTitel.get(titel.trim().toLowerCase(java.util.Locale.ROOT));

                    if (vorhandenesRezept != null) {
                        zutatenZumPoolHinzufuegen(vorhandenesRezept, verwendeteZutaten);
                    }
                }
            }
            boolean blockAbgebrochen = false;
            for (int tagIndex = 0; tagIndex < ergebnis.size(); tagIndex++) {
                List<String> tagesErgebnis = ergebnis.get(tagIndex);
                String vorhandenerTitel = tagesErgebnis.get(blockIndex);
                if (vorhandenerTitel != null && !vorhandenerTitel.trim().isEmpty()) {
                    if (nachhaltigkeitAktiv && nachhaltigkeitsStartTitel == null) {
                        RezeptVermittler.RezeptDetails vorhandenesRezept = rezepteNachTitel.get(vorhandenerTitel.trim().toLowerCase(java.util.Locale.ROOT));
                        if (vorhandenesRezept != null) {
                            zutatenZumPoolHinzufuegen(vorhandenesRezept, verwendeteZutaten);
                        }
                    }
                    continue;
                }
                if (blockAbgebrochen) {
                    continue;
                }
                Set<Integer> ausgewaehlteKategorien = new HashSet<>();
                if (kategorien != null) {
                    for (Integer kategorieId : kategorien) {
                        if (kategorieId != null && kategorieId > 0) {
                            ausgewaehlteKategorien.add(kategorieId);
                        }
                    }
                }
                List<RezeptVermittler.RezeptDetails> passendeRezepte = new ArrayList<>();
                for (RezeptVermittler.RezeptDetails rezeptDetails : alleRezeptDetails) {
                    boolean kategorieErfuellt = ausgewaehlteKategorien.isEmpty() || hatEineKategorie(rezeptDetails, ausgewaehlteKategorien);
                    if (kategorieErfuellt) {
                        passendeRezepte.add(rezeptDetails);
                    }
                }
                if (passendeRezepte.isEmpty()) {
                    blockAbgebrochen = true;
                    continue;
                }
                RezeptVermittler.RezeptDetails ausgewaehltesRezept;
                if (nachhaltigkeitAktiv) {
                    ausgewaehltesRezept = nachhaltigenZufallsvorschlagErmitteln(passendeRezepte, verwendeteZutaten);
                } else {
                    ausgewaehltesRezept = zufaelligenVorschlagAuswaehlen(passendeRezepte);
                }
                if (ausgewaehltesRezept != null) {
                    tagesErgebnis.set(blockIndex, ausgewaehltesRezept.getRezept().getTitel());
                    if (nachhaltigkeitAktiv) {
                        zutatenZumPoolHinzufuegen(ausgewaehltesRezept, verwendeteZutaten);
                    }
                } else {
                    blockAbgebrochen = true;
                }
            }
        }
        return ergebnis;
    }

    // Einen zufälligen Vorschlag aus einer Liste auswählen
    private RezeptVermittler.RezeptDetails zufaelligenVorschlagAuswaehlen(List<RezeptVermittler.RezeptDetails> rezepte) {
        if (rezepte == null || rezepte.isEmpty()) {
            return null;
        }
        return rezepte.get(ThreadLocalRandom.current().nextInt(rezepte.size()));
    }

    // Nachhaltigen Vorschlag bevorzugen, aber andere Rezepte nicht ausschließen
    private RezeptVermittler.RezeptDetails nachhaltigenZufallsvorschlagErmitteln(List<RezeptVermittler.RezeptDetails> rezepte, Set<Integer> verwendeteZutaten) {
        if (rezepte == null || rezepte.isEmpty()) {
            return null;
        }
        if (verwendeteZutaten == null || verwendeteZutaten.isEmpty()) {
            return zufaelligenVorschlagAuswaehlen(rezepte);
        }
        int gesamtGewicht = 0;
        List<Integer> gewichte = new ArrayList<>();
        for (RezeptVermittler.RezeptDetails rezept : rezepte) {
            int ueberschneidungen = gemeinsameZutatenZaehlen(rezept, verwendeteZutaten);
            // Ohne Überschneidung: Gewicht 1
            // Mit Überschneidung: Gewicht 3, 5 oder maximal 7
            int gewicht = 1 + Math.min(ueberschneidungen, 3) * 2;
            gewichte.add(gewicht);
            gesamtGewicht += gewicht;
        }
        int zufallswert = ThreadLocalRandom.current().nextInt(gesamtGewicht);
        for (int i = 0; i < rezepte.size(); i++) {
            zufallswert -= gewichte.get(i);
            if (zufallswert < 0) {
                return rezepte.get(i);
            }
        }
        return rezepte.get(rezepte.size() - 1);
    }

    // Anzahl unterschiedlicher gemeinsamer Zutaten ermitteln
    private int gemeinsameZutatenZaehlen(RezeptVermittler.RezeptDetails rezeptDetails, Set<Integer> verwendeteZutaten) {
        Set<Integer> gemeinsameZutaten = new HashSet<>();
        for (RezeptZutat rezeptZutat : rezeptDetails.getRezeptZutaten()) {
            if (verwendeteZutaten.contains(rezeptZutat.getZutatId())) {
                gemeinsameZutaten.add(rezeptZutat.getZutatId());
            }
        }
        return gemeinsameZutaten.size();
    }

    // Zutaten eines Rezepts zum Zutatenpool eines Blocks hinzufügen
    private void zutatenZumPoolHinzufuegen(RezeptVermittler.RezeptDetails rezeptDetails, Set<Integer> verwendeteZutaten) {
        for (RezeptZutat rezeptZutat : rezeptDetails.getRezeptZutaten()) {
            verwendeteZutaten.add(rezeptZutat.getZutatId());
        }
    }

    // Ein Rezept mit min. einer Kategorie (mehrere werden mit ODER verknüpft)
    private boolean hatEineKategorie(RezeptVermittler.RezeptDetails rezeptDetails, Set<Integer> kategorieIds) {
        for (RezeptKategorie rezeptKategorie
                : rezeptDetails.getRezeptKategorien()) {
            if (kategorieIds.contains(rezeptKategorie.getKategorieId())) {
                return true;
            }
        }
        return false;
    }

    // Ein Rezept mit min. einer bereits verwendeten Zutat
    private boolean hatGemeinsameZutat(RezeptVermittler.RezeptDetails rezeptDetails, Set<Integer> verwendeteZutaten) {
        for (RezeptZutat rezeptZutat : rezeptDetails.getRezeptZutaten()) {
            if (verwendeteZutaten.contains(rezeptZutat.getZutatId())) {
                return true;
            }
        }
        return false;
    }


    private LocalDate parseDatum(String datum) {
        try {
            return LocalDate.parse(datum);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new IllegalArgumentException("Das Datum muss im Format JJJJ-MM-TT angegeben werden.", e);
        }
    }

    private void pruefeId(int id, String bezeichnung) {
        if (id < 1) {
            throw new IllegalArgumentException(bezeichnung + " muss größer als 0 sein.");
        }
    }

    // Eingabedaten eines einzelnen Essensplan-Tages
    public static class EintragAngabe {

        private final String datum;
        private final Integer rezeptId;
        private final String titel;
        private final Integer portionen;

        public EintragAngabe(String datum, Integer rezeptId, String titel) {
            this(datum, rezeptId, titel, null);
        }

        public EintragAngabe(String datum, Integer rezeptId, String titel, Integer portionen) {
            if (datum == null || datum.trim().isEmpty()) {
                throw new IllegalArgumentException("Ein Datum muss angegeben werden.");
            }
            LocalDate.parse(datum);
            if (rezeptId != null && rezeptId < 1) {
                throw new IllegalArgumentException("Die Rezept-ID muss größer als 0 sein.");
            }
            if (rezeptId == null && (titel == null || titel.trim().isEmpty())) {
                throw new IllegalArgumentException("Ein Rezept oder eine freie Bezeichnung muss angegeben werden.");
            }
            if (portionen != null && portionen < 1) {
                throw new IllegalArgumentException("Die Anzahl der Portionen muss mindestens 1 sein.");
            }
            this.datum = datum;
            this.rezeptId = rezeptId;
            this.titel = titel == null ? null : titel.trim();
            this.portionen = portionen;
        }
        public String getDatum() {
            return datum;
        }
        public Integer getRezeptId() {
            return rezeptId;
        }
        public String getTitel() {
            return titel;
        }
        public Integer getPortionen() {
            return portionen;
        }
    }

    // Objekt für einen Essensplan inkl. Rezeptdetails
    public static class EssensplanDetails {
        private final Essensplan essensplan;
        private final List<InhaltMitRezept> eintraege;

        public EssensplanDetails(Essensplan essensplan, List<InhaltMitRezept> eintraege) {
            this.essensplan = essensplan;
            this.eintraege = new ArrayList<>(eintraege);
        }

        public Essensplan getEssensplan() {
            return essensplan;
        }

        public List<InhaltMitRezept> getEintraege() {
            return Collections.unmodifiableList(eintraege);
        }
    }

    // Ein Plan-Eintrag mit vollständigen Rezept-Details
    public static class InhaltMitRezept {
        private final InhaltEssensplan eintrag;
        private final RezeptVermittler.RezeptDetails rezeptDetails;

        public InhaltMitRezept(InhaltEssensplan eintrag, RezeptVermittler.RezeptDetails rezeptDetails) {
            this.eintrag = eintrag;
            this.rezeptDetails = rezeptDetails;
        }

        public InhaltEssensplan getEintrag() {
            return eintrag;
        }

        public RezeptVermittler.RezeptDetails getRezeptDetails() {
            return rezeptDetails;
        }
    }

    // Die Anzahl der Portionen eines Essensplaneintrags ändern
    public void portionenAendern(int eintragId, int portionen) {
        pruefeId(eintragId, "Eintrags-ID");
        if (portionen < 1) {
            throw new IllegalArgumentException("Die Anzahl der Portionen muss mindestens 1 sein.");
        }
        InhaltEssensplan eintrag = inhaltEssensplanDAO.nachIdAbrufen(eintragId);
        if (eintrag == null) {
            throw new IllegalArgumentException("Dieser Essensplaneintrag existiert nicht.");
        }
        eintrag.setPortionen(portionen);
        inhaltEssensplanDAO.aktualisieren(eintrag);
    }
}
