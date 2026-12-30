package de.mindfeat.app.model.vermittler;

import de.mindfeat.app.model.datengrundlage.ZentraleDatenbank;
import de.mindfeat.app.model.datengrundlage.dao.EssensplanDAO;
import de.mindfeat.app.model.datengrundlage.dao.InhaltEssensplanDAO;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class StatistikVermittler {

    private static final long STATISTIK_TAGE = 365;

    private final EssensplanDAO essensplanDAO;
    private final InhaltEssensplanDAO inhaltEssensplanDAO;

    public StatistikVermittler(ZentraleDatenbank datenbank) {
        if (datenbank == null) {
            throw new IllegalArgumentException(
                    "Eine Datenbank muss gewählt werden.");
        }

        essensplanDAO = datenbank.essensplanDAO();
        inhaltEssensplanDAO = datenbank.inhaltEssensplanDAO();
    }

    // Startdatum des zuerst gespeicherten Essensplans abrufen
    public String erstesStartdatumAbrufen() {
        return essensplanDAO.erstesStartdatumAbrufen();
    }

    // Den aktuellen Statistikzeitraum bestimmen
    public StatistikZeitraum zeitraumErmitteln(
            String erstesStartdatum,
            LocalDate heute) {

        if (erstesStartdatum == null || erstesStartdatum.trim().isEmpty()) {
            return null;
        }

        if (heute == null) {
            throw new IllegalArgumentException(
                    "Das aktuelle Datum darf nicht null sein.");
        }

        LocalDate statistikBeginn = LocalDate.parse(erstesStartdatum);

        long vergangeneTage = ChronoUnit.DAYS.between(
                statistikBeginn, heute);

        if (vergangeneTage < 0) {
            vergangeneTage = 0;
        }

        long abgeschlosseneZeitraeume =
                vergangeneTage / STATISTIK_TAGE;

        LocalDate letzterZeitraumEnde = statistikBeginn.plusDays(
                abgeschlosseneZeitraeume * STATISTIK_TAGE);

        // Nach Ablauf von 365 Tagen ist der Rückblick einen Monat sichtbar.
        if (abgeschlosseneZeitraeume > 0
                && heute.isBefore(letzterZeitraumEnde.plusMonths(1))) {

            LocalDate rueckblickBeginn = letzterZeitraumEnde.minusDays(
                    STATISTIK_TAGE);

            return new StatistikZeitraum(
                    true,
                    rueckblickBeginn,
                    letzterZeitraumEnde,
                    letzterZeitraumEnde
            );
        }

        // Außerhalb des Rückblickmonats läuft der nächste Zeitraum.
        LocalDate aktuellerBeginn = letzterZeitraumEnde;
        LocalDate aktuellesEnde = aktuellerBeginn.plusDays(STATISTIK_TAGE);

        return new StatistikZeitraum(
                false,
                aktuellerBeginn,
                aktuellesEnde,
                aktuellesEnde
        );
    }

    // Top 3 eines abgeschlossenen Statistikzeitraums abrufen
    public List<InhaltEssensplanDAO.TopRezept> top3Abrufen(
            LocalDate startDatum,
            LocalDate endDatum) {

        if (startDatum == null || endDatum == null
                || !startDatum.isBefore(endDatum)) {
            throw new IllegalArgumentException(
                    "Der Statistikzeitraum ist ungültig.");
        }

        return inhaltEssensplanDAO.top3GerichteAbrufen(
                startDatum.toString(),
                endDatum.toString()
        );
    }

    // Informationen zum aktuellen Statistikzeitraum
    public static class StatistikZeitraum {

        private final boolean rueckblickAktiv;
        private final LocalDate startDatum;
        private final LocalDate endDatum;
        private final LocalDate naechsteStatistik;

        public StatistikZeitraum(boolean rueckblickAktiv, LocalDate startDatum, LocalDate endDatum, LocalDate naechsteStatistik) {
            this.rueckblickAktiv = rueckblickAktiv;
            this.startDatum = startDatum;
            this.endDatum = endDatum;
            this.naechsteStatistik = naechsteStatistik;
        }

        public boolean isRueckblickAktiv() {
            return rueckblickAktiv;
        }

        public LocalDate getStartDatum() {
            return startDatum;
        }

        public LocalDate getEndDatum() {
            return endDatum;
        }

        public LocalDate getNaechsteStatistik() {
            return naechsteStatistik;
        }
    }
}
