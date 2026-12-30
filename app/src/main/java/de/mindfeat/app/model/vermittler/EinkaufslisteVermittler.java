
package de.mindfeat.app.model.vermittler;

import de.mindfeat.app.model.datengrundlage.ZentraleDatenbank;
import de.mindfeat.app.model.datengrundlage.dao.EinkaufslistenbeitragDAO;
import de.mindfeat.app.model.datengrundlage.dao.EinkaufslistenelementDAO;
import de.mindfeat.app.model.datengrundlage.dao.ZutatDAO;

import de.mindfeat.app.model.datengrundlage.entitaeten.Einkaufslistenbeitrag;
import de.mindfeat.app.model.datengrundlage.entitaeten.Einkaufslistenelement;
import de.mindfeat.app.model.datengrundlage.entitaeten.RezeptZutat;
import de.mindfeat.app.model.datengrundlage.entitaeten.Zutat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class EinkaufslisteVermittler {

    private final EinkaufslistenelementDAO einkaufslistenelementDAO;
    private final EinkaufslistenbeitragDAO einkaufslistenbeitragDAO;
    private final ZutatDAO zutatDAO;
    private final EssensplanVermittler essensplanVermittler;
    private final ZentraleDatenbank datenbank;

    // Konstruktor bezieht benötigte DAOs aus der zentralen Datenbank
    public EinkaufslisteVermittler(ZentraleDatenbank datenbank) {
        if (datenbank == null) {
            throw new IllegalArgumentException("Eine Datenbank muss gewählt werden.");
        }
        this.datenbank = datenbank;
        einkaufslistenelementDAO = datenbank.einkaufslistenelementDAO();
        einkaufslistenbeitragDAO = datenbank.einkaufslistenbeitragDAO();
        zutatDAO = datenbank.zutatDAO();
        essensplanVermittler = new EssensplanVermittler(datenbank);
    }

    // Die gesamte Einkaufsliste einschließlich Zutaten und Beiträgen abrufen
    public List<EinkaufslistenDetails> alleAbrufen() {
        List<Einkaufslistenelement> elemente =
                einkaufslistenelementDAO.alleAbrufen();
        List<Zutat> zutaten = zutatDAO.alleAbrufen();
        List<Einkaufslistenbeitrag> alleBeitraege =
                einkaufslistenbeitragDAO.alleAbrufen();
        Map<Integer, Zutat> zutatenNachId = new HashMap<>();
        for (Zutat zutat : zutaten) {
            zutatenNachId.put(zutat.getId(), zutat);
        }
        Map<Integer, List<Einkaufslistenbeitrag>> beitraegeNachElementId =
                new HashMap<>();
        for (Einkaufslistenbeitrag beitrag : alleBeitraege) {
            int elementId = beitrag.getEinkaufslistenelementId();
            if (!beitraegeNachElementId.containsKey(elementId)) {
                beitraegeNachElementId.put(elementId, new ArrayList<>());
            }
            beitraegeNachElementId.get(elementId).add(beitrag);
        }
        List<EinkaufslistenDetails> ergebnis = new ArrayList<>();
        for (Einkaufslistenelement element : elemente) {
            Zutat zutat = zutatenNachId.get(element.getZutatId());
            if (zutat == null) { // Ein Element ohne zugehörige Zutat wird nicht als vollständiger Listeneintrag zurückgegeben
                continue;
            }
            List<Einkaufslistenbeitrag> beitraege = beitraegeNachElementId.get(element.getId());
            if (beitraege == null) {
                beitraege = Collections.emptyList();
            }
            ergebnis.add(new EinkaufslistenDetails(element, zutat, beitraege));
        }
        return ergebnis;
    }

    // Ein neues Element manuell zur Einkaufsliste hinzufügen
    public int manuellHinzufuegen(String zutatName, Double menge, String einheit) {
        if (zutatName == null || zutatName.trim().isEmpty()) {
            throw new IllegalArgumentException("Bitte gib einen Namen für das Element an.");
        }
        if (menge != null && (!Double.isFinite(menge) || menge <= 0)) {
            throw new IllegalArgumentException("Bitte gib eine gültige Menge ein.");
        }
        String name = zutatName.trim();
        String einheitBereinigt = einheit == null || einheit.trim().isEmpty()
                ? null : einheit.trim();
        final int[] elementId = new int[1];
        datenbank.runInTransaction(() -> {
            Zutat zutat = zutatDAO.nachNameAbrufen(name);
            if (zutat == null) {
                zutat = new Zutat(name);
                long zutatId = zutatDAO.einfuegen(zutat);
                zutat.setId((int) zutatId);
            }
            Einkaufslistenelement element = elementFinden(zutat.getId(), einheitBereinigt);
            if (element == null) {
                element = new Einkaufslistenelement(zutat.getId(), null, einheitBereinigt, false);
                long id = einkaufslistenelementDAO.einfuegen(element);
                element.setId((int) id);
            } else if (element.isErledigt()) {
                List<Einkaufslistenbeitrag> alteBeitraege = einkaufslistenbeitragDAO.nachEinkaufslistenelementIdAbrufen(element.getId());
                for (Einkaufslistenbeitrag beitrag : alteBeitraege) {
                    einkaufslistenbeitragDAO.loeschen(beitrag);
                }
                element.setMenge(null);
                element.setErledigt(false);
                einkaufslistenelementDAO.aktualisieren(element);
            }
            List<Einkaufslistenbeitrag> manuelleBeitraege = einkaufslistenbeitragDAO.nachElementIdUndEssensplanIdAbrufen(element.getId(), null);
            if (manuelleBeitraege.isEmpty()) {
                Einkaufslistenbeitrag beitrag = new Einkaufslistenbeitrag(element.getId(), null, menge);
                einkaufslistenbeitragDAO.einfuegen(beitrag);
            } else {
                Einkaufslistenbeitrag beitrag = manuelleBeitraege.get(0);
                beitrag.setMenge(mengenAddieren(beitrag.getMenge(), menge));
                einkaufslistenbeitragDAO.aktualisieren(beitrag);
            }
            element.setErledigt(false);
            elementAktualisieren(element.getId());
            elementId[0] = element.getId();
        });
        return elementId[0];
    }

    // Ein Einkaufslistenelement für einen Essensplan anhand der Zutat und einer kompatiblen Einheit suchen
    private Einkaufslistenelement elementFindenFuerEssensplan(int zutatId, String rezeptEinheit, int essensplanId) {
        List<Einkaufslistenelement> elemente = einkaufslistenelementDAO.nachZutatIdAbrufen(zutatId);
        for (Einkaufslistenelement element : elemente) {
            if (umrechnungsfaktorErmitteln(rezeptEinheit, element.getEinheit()) == null) {
                continue;
            }
            List<Einkaufslistenbeitrag> planBeitraege = einkaufslistenbeitragDAO.nachElementIdUndEssensplanIdAbrufen(element.getId(), essensplanId);
            if (!planBeitraege.isEmpty()) {
                return element;
            }
        }
        for (Einkaufslistenelement element : elemente) {
            if (!element.isErledigt() && Objects.equals(rezeptEinheit, element.getEinheit())) {
                return element;
            }
        }
        for (Einkaufslistenelement element : elemente) {
            if (!element.isErledigt() && umrechnungsfaktorErmitteln(rezeptEinheit, element.getEinheit()) != null) {
                return element;
            }
        }
        for (Einkaufslistenelement element : elemente) {
            if (Objects.equals(rezeptEinheit, element.getEinheit())) {
                return element;
            }
        }
        for (Einkaufslistenelement element : elemente) {
            if (umrechnungsfaktorErmitteln(rezeptEinheit, element.getEinheit()) != null) {
                return element;
            }
        }
        return null;
    }

    // Zutaten eines Essensplans vollständig in die Einkaufsliste übernehmen
    public void ausEssensplanHinzufuegen(int essensplanId) {
        pruefeId(essensplanId, "Essensplan-ID");
        EssensplanVermittler.EssensplanDetails essensplanDetails = essensplanVermittler.nachIdMitDetailsAbrufen(essensplanId);
        if (essensplanDetails == null) {
            throw new IllegalArgumentException("Dieser Essensplan existiert nicht.");
        }
        Map<ZutatEinheitSchluessel, Double> benoetigteZutaten = zutatenMengenErmitteln(essensplanDetails);
        datenbank.runInTransaction(() -> {
            List<Einkaufslistenbeitrag> alteBeitraege = einkaufslistenbeitragDAO.nachEssensplanIdAbrufen(essensplanId);
            Set<Integer> betroffeneElemente = new HashSet<>();
            for (Einkaufslistenbeitrag beitrag : alteBeitraege) {
                Einkaufslistenelement element = einkaufslistenelementDAO.nachIdAbrufen(beitrag.getEinkaufslistenelementId());
                if (element == null) {
                    continue;
                }
                boolean weiterhinBenoetigt = false;
                for (ZutatEinheitSchluessel schluessel : benoetigteZutaten.keySet()) {
                    if (schluessel.zutatId == element.getZutatId() && umrechnungsfaktorErmitteln(schluessel.einheit, element.getEinheit()) != null) {
                        weiterhinBenoetigt = true;
                        break;
                    }
                }
                if (!weiterhinBenoetigt) {
                    einkaufslistenbeitragDAO.loeschen(beitrag);
                    betroffeneElemente.add(element.getId());
                }
            }
            Map<Integer, Einkaufslistenelement> elementeNachId = new HashMap<>();
            Map<Integer, Double> neuePlanMengen = new HashMap<>();
            for (Map.Entry<ZutatEinheitSchluessel, Double> eintrag : benoetigteZutaten.entrySet()) {
                ZutatEinheitSchluessel schluessel = eintrag.getKey();
                Einkaufslistenelement element = elementFindenFuerEssensplan(schluessel.zutatId, schluessel.einheit, essensplanId);
                if (element == null) {
                    element = new Einkaufslistenelement(schluessel.zutatId, null, schluessel.einheit, false);
                    long id = einkaufslistenelementDAO.einfuegen(element);
                    element.setId((int) id);
                }
                Double faktor = umrechnungsfaktorErmitteln(schluessel.einheit, element.getEinheit());
                if (faktor == null) {
                    throw new IllegalStateException("Die benötigte Zutatenmenge kann nicht in die " + "Einheit des Einkaufslistenelements " + "umgerechnet werden.");
                }
                double angepassteMenge = eintrag.getValue() * faktor;
                int elementId = element.getId();
                elementeNachId.put(elementId, element);
                if (neuePlanMengen.containsKey(elementId)) {
                    neuePlanMengen.put(elementId, neuePlanMengen.get(elementId) + angepassteMenge);
                } else {
                    neuePlanMengen.put(elementId, angepassteMenge);
                }
            }
            for (Map.Entry<Integer, Double> eintrag : neuePlanMengen.entrySet()) {
                int elementId = eintrag.getKey();
                double neuePlanMenge = eintrag.getValue();
                Einkaufslistenelement element = elementeNachId.get(elementId);
                List<Einkaufslistenbeitrag> vorhandenePlanbeitraege = einkaufslistenbeitragDAO.nachElementIdUndEssensplanIdAbrufen(elementId, essensplanId);
                boolean erledigtBleibt = false;
                if (element.isErledigt()) {
                    if (!vorhandenePlanbeitraege.isEmpty() && Objects.equals(vorhandenePlanbeitraege.get(0).getMenge(), neuePlanMenge)) {
                        erledigtBleibt = true;
                    } else {
                        List<Einkaufslistenbeitrag> elementBeitraege = einkaufslistenbeitragDAO.nachEinkaufslistenelementIdAbrufen(elementId);
                        for (Einkaufslistenbeitrag elementBeitrag : elementBeitraege) {
                            einkaufslistenbeitragDAO.loeschen(elementBeitrag);
                        }
                        element.setMenge(null);
                        element.setErledigt(false);
                    }
                }
                vorhandenePlanbeitraege = einkaufslistenbeitragDAO.nachElementIdUndEssensplanIdAbrufen(elementId, essensplanId);
                if (vorhandenePlanbeitraege.isEmpty()) {
                    Einkaufslistenbeitrag beitrag = new Einkaufslistenbeitrag(elementId, essensplanId, neuePlanMenge);
                    einkaufslistenbeitragDAO.einfuegen(beitrag);
                } else {
                    Einkaufslistenbeitrag beitrag = vorhandenePlanbeitraege.get(0);
                    beitrag.setMenge(neuePlanMenge);
                    einkaufslistenbeitragDAO.aktualisieren(beitrag);
                }
                if (!erledigtBleibt) {
                    element.setErledigt(false);
                }
                einkaufslistenelementDAO.aktualisieren(element);
                betroffeneElemente.add(elementId);
            }
            for (Integer elementId : betroffeneElemente) {
                elementAktualisieren(elementId);
            }
        });
    }

    // Alle Beiträge eines Essensplans aus der Einkaufsliste entfernen
    public void ausEssensplanEntfernen(int essensplanId) {
        pruefeId(essensplanId, "Essensplan-ID");
        datenbank.runInTransaction(() -> ausEssensplanEntfernenIntern(essensplanId));
    }

    // Interne Variante ohne eigenen Transaktionsaufruf (kann innerhalb einer bereits laufenden Transaktion verwendet werden)
    private void ausEssensplanEntfernenIntern(int essensplanId) {
        List<Einkaufslistenbeitrag> beitraege = einkaufslistenbeitragDAO.nachEssensplanIdAbrufen(essensplanId);
        Set<Integer> betroffeneElemente = new HashSet<>();
        for (Einkaufslistenbeitrag beitrag : beitraege) {
            betroffeneElemente.add(beitrag.getEinkaufslistenelementId());
            einkaufslistenbeitragDAO.loeschen(beitrag);
        }
        for (Integer elementId : betroffeneElemente) {
            elementAktualisieren(elementId);
        }
    }

    // Einen Essensplan einschließlich seiner Einkaufslistenbeiträge löschen
    public void essensplanLoeschen(int essensplanId) {
        pruefeId(essensplanId, "Essensplan-ID");
        datenbank.runInTransaction(() -> {
            ausEssensplanEntfernenIntern(essensplanId);
            essensplanVermittler.loeschen(essensplanId);
        });
    }

    // Einen einzelnen Einkaufslistenbeitrag entfernen
    public void beitragEntfernen(int beitragId) {
        pruefeId(beitragId, "Beitrags-ID");
        datenbank.runInTransaction(() -> {
            Einkaufslistenbeitrag beitrag = einkaufslistenbeitragDAO.nachIdAbrufen(beitragId);
            if (beitrag == null) {
                throw new IllegalArgumentException("Dieser Einkaufslistenbeitrag existiert nicht.");
            }
            int elementId = beitrag.getEinkaufslistenelementId();
            einkaufslistenbeitragDAO.loeschen(beitrag);
            elementAktualisieren(elementId);
        });
    }

    // Menge und Einheit eines Einkaufslistenelements manuell anpassen
    public void elementAnpassen(int elementId, Double neueMenge, String neueEinheit) {
        pruefeId(elementId, "Element-ID");
        if (neueMenge != null && (!Double.isFinite(neueMenge) || neueMenge <= 0)) {
            throw new IllegalArgumentException("Die Einkaufsmenge muss größer als 0 sein.");
        }
        String einheitBereinigt = neueEinheit == null || neueEinheit.trim().isEmpty() ? null : neueEinheit.trim();
        datenbank.runInTransaction(() -> {
            Einkaufslistenelement element = einkaufslistenelementDAO.nachIdAbrufen(elementId);
            if (element == null) {
                throw new IllegalArgumentException("Dieses Einkaufslistenelement existiert nicht.");
            }
            List<Einkaufslistenbeitrag> beitraege = einkaufslistenbeitragDAO.nachEinkaufslistenelementIdAbrufen(elementId);
            boolean planbeitraegeVorhanden = false;
            double planmenge = 0;
            boolean planmengeUnbekannt = false;
            for (Einkaufslistenbeitrag beitrag : beitraege) {
                if (beitrag.getEssensplanId() != null) {
                    planbeitraegeVorhanden = true;
                    if (beitrag.getMenge() == null) {
                        planmengeUnbekannt = true;
                    } else {
                        planmenge += beitrag.getMenge();
                    }
                }
            }
            if (planbeitraegeVorhanden && !Objects.equals(element.getEinheit(), einheitBereinigt)) {
                Double umrechnungsfaktor = umrechnungsfaktorErmitteln(element.getEinheit(), einheitBereinigt);
                if (umrechnungsfaktor == null) {
                    throw new IllegalArgumentException("Diese Einheit kann nicht automatisch umgerechnet werden. " + "Bitte verwende eine kompatible Einheit.");
                }
                for (Einkaufslistenbeitrag beitrag : beitraege) {
                    if (beitrag.getMenge() != null) {
                        beitrag.setMenge(beitrag.getMenge() * umrechnungsfaktor);
                        einkaufslistenbeitragDAO.aktualisieren(beitrag);
                    }
                }
                planmenge *= umrechnungsfaktor;
            }
            if (planmengeUnbekannt && neueMenge != null) {
                throw new IllegalArgumentException("Die Gesamtmenge kann nicht angepasst werden, " + "solange eine Planmenge unbekannt ist.");
            }
            List<Einkaufslistenbeitrag> manuelleBeitraege = einkaufslistenbeitragDAO.nachElementIdUndEssensplanIdAbrufen(elementId, null);
            Einkaufslistenbeitrag manuellerBeitrag = manuelleBeitraege.isEmpty() ? null : manuelleBeitraege.get(0);
            Double manuelleMenge;
            if (neueMenge == null) {
                manuelleMenge = null;
            } else {
                manuelleMenge = neueMenge - planmenge;
            }
            if (manuellerBeitrag != null) {
                if (manuelleMenge != null
                        && Math.abs(manuelleMenge) < 0.000001) {
                    einkaufslistenbeitragDAO.loeschen(manuellerBeitrag);
                } else {
                    manuellerBeitrag.setMenge(manuelleMenge);
                    einkaufslistenbeitragDAO.aktualisieren(manuellerBeitrag);
                }
            } else if (manuelleMenge == null || Math.abs(manuelleMenge) >= 0.000001) {
                manuellerBeitrag = new Einkaufslistenbeitrag(elementId, null, manuelleMenge);
                einkaufslistenbeitragDAO.einfuegen(manuellerBeitrag);
            }
            element.setEinheit(einheitBereinigt);
            einkaufslistenelementDAO.aktualisieren(element);
            elementAktualisieren(elementId);
        });
    }

    // Umrechnungsfaktor zwischen kompatiblen Einheiten ermitteln
    private Double umrechnungsfaktorErmitteln(String alteEinheit, String neueEinheit) {
        if (Objects.equals(normalisieren(alteEinheit), normalisieren(neueEinheit))) {
            return 1.0;
        }
        Double alterFaktor = basisFaktorErmitteln(alteEinheit);
        Double neuerFaktor = basisFaktorErmitteln(neueEinheit);
        if (alterFaktor == null || neuerFaktor == null) {
            return null;
        }
        String alteGruppe = einheitengruppeErmitteln(alteEinheit);
        String neueGruppe = einheitengruppeErmitteln(neueEinheit);
        if (!Objects.equals(alteGruppe, neueGruppe)) {
            return null;
        }
        return alterFaktor / neuerFaktor;
    }

    private String normalisieren(String einheit) {
        return einheit == null ? null : einheit.trim().toLowerCase();
    }

    // Faktor zur jeweiligen Basiseinheit
    private Double basisFaktorErmitteln(String einheit) {
        switch (normalisieren(einheit) == null ? "" : normalisieren(einheit)) {
            case "mg":
                return 0.001;
            case "g":
                return 1.0;
            case "kg":
                return 1000.0;
            case "ml":
                return 1.0;
            case "cl":
                return 10.0;
            case "l":
                return 1000.0;
            case "stück":
            case "stueck":
            case "stk":
                return 1.0;
            default:
                return null;
        }
    }

    // Ausgewählte Einheitengruppen bilden
    private String einheitengruppeErmitteln(String einheit) {
        switch (normalisieren(einheit) == null ? "" : normalisieren(einheit)) {
            case "mg":
            case "g":
            case "kg":
                return "masse";
            case "ml":
            case "cl":
            case "l":
                return "volumen";
            case "stück":
            case "stueck":
            case "stk":
                return "stueck";
            default:
                return null;
        }
    }

    // Den Erledigt-Status eines Einkaufslistenelements ändern
    public void erledigtSetzen(int elementId, boolean erledigt) {
        pruefeId(elementId, "Element-ID");
        datenbank.runInTransaction(() -> {
            Einkaufslistenelement element = einkaufslistenelementDAO.nachIdAbrufen(elementId);
            if (element == null) {
                throw new IllegalArgumentException("Dieses Einkaufslistenelement existiert nicht.");
            }
            if (erledigt) {
                element.setErledigt(true);
                einkaufslistenelementDAO.aktualisieren(element);
            } else {
                List<Einkaufslistenbeitrag> alteBeitraege = einkaufslistenbeitragDAO.nachEinkaufslistenelementIdAbrufen(elementId);
                for (Einkaufslistenbeitrag beitrag : alteBeitraege) {
                    einkaufslistenbeitragDAO.loeschen(beitrag);
                }
                element.setErledigt(false);
                element.setMenge(null);
                element.setEinheit(null);
                einkaufslistenelementDAO.aktualisieren(element);
                Einkaufslistenbeitrag leererBeitrag = new Einkaufslistenbeitrag(elementId, null, null);
                einkaufslistenbeitragDAO.einfuegen(leererBeitrag);
            }
        });
    }

    // Ein Einkaufslistenelement vollständig löschen (zugehörige Beiträge werden entfernt)
    public void loeschen(int elementId) {
        pruefeId(elementId, "Element-ID");
        Einkaufslistenelement element = einkaufslistenelementDAO.nachIdAbrufen(elementId);
        if (element == null) {
            throw new IllegalArgumentException("Dieses Einkaufslistenelement existiert nicht.");
        }
        einkaufslistenelementDAO.loeschen(element);
    }

    // Die Zutatenmengen eines Essensplans anhand der Planportionen berechnen
    private Map<ZutatEinheitSchluessel, Double> zutatenMengenErmitteln(EssensplanVermittler.EssensplanDetails essensplanDetails) {
        Map<ZutatEinheitSchluessel, Double> zutatenMengen = new HashMap<>();
        for (EssensplanVermittler.InhaltMitRezept inhaltMitRezept : essensplanDetails.getEintraege()) {
            int planPortionen = inhaltMitRezept.getEintrag().getPortionen();
            int rezeptPortionen = inhaltMitRezept.getEintrag().getRezeptPortionen();
            if (planPortionen < 1 || rezeptPortionen < 1) {
                throw new IllegalStateException("Die Portionsanzahl eines Planeintrags ist ungültig.");
            }
            double faktor = (double) planPortionen / rezeptPortionen;
            for (RezeptZutat rezeptZutat : inhaltMitRezept.getRezeptDetails().getRezeptZutaten()) {
                ZutatEinheitSchluessel schluessel = new ZutatEinheitSchluessel(rezeptZutat.getZutatId(), rezeptZutat.getEinheit());
                double angepassteMenge = rezeptZutat.getMenge() * faktor;
                if (zutatenMengen.containsKey(schluessel)) {
                    zutatenMengen.compute(schluessel, (k, bisherigeMenge) -> mengenAddieren(bisherigeMenge, angepassteMenge));
                } else {
                    zutatenMengen.put(schluessel, angepassteMenge);
                }
            }
        }
        return zutatenMengen;
    }

    // Ein Einkaufslistenelement anhand von Zutat und Einheit suchen
    private Einkaufslistenelement elementFinden(int zutatId, String einheit) {
        List<Einkaufslistenelement> elemente = einkaufslistenelementDAO.nachZutatIdUndEinheitAbrufen(zutatId, einheit);
        if (elemente.isEmpty()) {
            return null;
        }
        return elemente.get(0);
    }

    // Gesamtmenge eines Elements anhand seiner Beiträge neu berechnen (ohne Beiträge wird das Einkaufslistenelement entfernt)
    private void elementAktualisieren(int elementId) {
        Einkaufslistenelement element = einkaufslistenelementDAO.nachIdAbrufen(elementId);
        if (element == null) {
            return;
        }
        List<Einkaufslistenbeitrag> beitraege = einkaufslistenbeitragDAO.nachEinkaufslistenelementIdAbrufen(elementId);
        if (beitraege.isEmpty()) {
            if (!element.isErledigt()) {
                einkaufslistenelementDAO.loeschen(element);
            }
            return;
        }
        double gesamtmenge = 0;
        boolean mengeUnbekannt = false;
        for (Einkaufslistenbeitrag beitrag : beitraege) {
            if (beitrag.getMenge() == null) {
                mengeUnbekannt = true;
            } else {
                gesamtmenge += beitrag.getMenge();
            }
        }
        element.setMenge(mengeUnbekannt ? null : gesamtmenge);
        einkaufslistenelementDAO.aktualisieren(element);
    }

    // Zwei Mengen addieren (null = unbekannte Menge)
    private Double mengenAddieren(Double menge1, Double menge2) {
        if (menge1 == null || menge2 == null) {
            return null;
        }
        return menge1 + menge2;
    }

    private void pruefeId(int id, String bezeichnung) {
        if (id < 1) {
            throw new IllegalArgumentException(bezeichnung + " muss größer als 0 sein.");
        }
    }

    // Objekt zur Zusammenfassung gleicher Zutaten mit gleicher Einheit
    private static class ZutatEinheitSchluessel {
        private final int zutatId;
        private final String einheit;

        private ZutatEinheitSchluessel(int zutatId, String einheit) {
            this.zutatId = zutatId;
            this.einheit = einheit;
        }

        @Override
        public boolean equals(Object objekt) {
            if (this == objekt) {
                return true;
            }
            if (!(objekt instanceof ZutatEinheitSchluessel)) {
                return false;
            }
            ZutatEinheitSchluessel anderer = (ZutatEinheitSchluessel) objekt;
            return zutatId == anderer.zutatId && Objects.equals(einheit, anderer.einheit);
        }
        @Override
        public int hashCode() {
            return Objects.hash(zutatId, einheit);
        }
    }

    // Ergebnisobjekt für ein Einkaufslistenelement mit seinen Details
    public static class EinkaufslistenDetails {
        private final Einkaufslistenelement element;
        private final Zutat zutat;
        private final List<Einkaufslistenbeitrag> beitraege;

        public EinkaufslistenDetails(Einkaufslistenelement element, Zutat zutat, List<Einkaufslistenbeitrag> beitraege) {
            this.element = element;
            this.zutat = zutat;
            this.beitraege = new ArrayList<>(beitraege);
        }

        public Einkaufslistenelement getElement() {
            return element;
        }

        public Zutat getZutat() {
            return zutat;
        }

        public List<Einkaufslistenbeitrag> getBeitraege() {
            return Collections.unmodifiableList(beitraege);
        }
    }
}

