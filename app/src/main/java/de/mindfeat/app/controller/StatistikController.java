package de.mindfeat.app.controller;

import de.mindfeat.app.model.datengrundlage.dao.InhaltEssensplanDAO;
import de.mindfeat.app.model.vermittler.StatistikVermittler;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Executor;

public class StatistikController {

    private final StatistikVermittler statistikVermittler;
    private final Executor hintergrundExecutor;
    private final Executor rueckgabeExecutor;

    public StatistikController(StatistikVermittler statistikVermittler, Executor hintergrundExecutor, Executor rueckgabeExecutor) {
        if (statistikVermittler == null) {
            throw new IllegalArgumentException("Der Statistikvermittler darf nicht null sein.");
        }
        if (hintergrundExecutor == null || rueckgabeExecutor == null) {
            throw new IllegalArgumentException("Die Executor dürfen nicht null sein.");
        }
        this.statistikVermittler = statistikVermittler;
        this.hintergrundExecutor = hintergrundExecutor;
        this.rueckgabeExecutor = rueckgabeExecutor;
    }

    public void erstesStartdatumAbrufen(Callback<String> callback) {
        ausfuehren(statistikVermittler::erstesStartdatumAbrufen, callback);
    }

    public void zeitraumErmitteln(String erstesStartdatum, LocalDate heute, Callback<StatistikVermittler.StatistikZeitraum> callback) {
        ausfuehren(() -> statistikVermittler.zeitraumErmitteln(erstesStartdatum, heute), callback);
    }

    public void top3Abrufen(LocalDate startDatum, LocalDate endDatum, Callback<List<InhaltEssensplanDAO.TopRezept>> callback) {
        ausfuehren(() -> statistikVermittler.top3Abrufen(startDatum, endDatum), callback);
    }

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
    public interface Callback<T> {
        void beiErfolg(T ergebnis);
        void beiFehler(Exception exception);
    }
    private interface Operation<T> {
        T ausfuehren();
    }
}
