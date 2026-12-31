package de.mindfeat.app.view.activities;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import de.mindfeat.app.R;
import de.mindfeat.app.controller.StatistikController;
import de.mindfeat.app.model.datengrundlage.ZentraleDatenbank;
import de.mindfeat.app.model.datengrundlage.dao.InhaltEssensplanDAO;
import de.mindfeat.app.model.vermittler.StatistikVermittler;
import de.mindfeat.app.view.helfer.BildHelfer;

public class StatistikActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "statistik_einstellungen";
    private static final String KEY_STARTDATUM = "erstes_statistik_startdatum";
    private static final String KEY_SNAPSHOT_PREFIX = "snapshot_";
    private TextView tvJahresTitel;
    private TextView tvPlatz1;
    private TextView tvPlatz2;
    private TextView tvPlatz3;
    private TextView tvHinweis;
    private ImageView ivErstesBild;
    private View cardErsterPlatz;
    private StatistikController statistikController;
    private ExecutorService datenbankExecutor;
    private SharedPreferences einstellungen;
    private final DateTimeFormatter datumsFormat =
            DateTimeFormatter.ofPattern("dd.MM.yyyy");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_statistik);
        ansichtenInitialisieren();
        datenverbindungEinrichten();
        navigationEinrichten();
        fenstereinschuebeEinrichten();
        statistikLaden();
    }

    // UI-Elemente initialisieren
    private void ansichtenInitialisieren() {
        tvJahresTitel = findViewById(R.id.tvStatistikJahresTitel);
        tvPlatz1 = findViewById(R.id.tvStatistikPlatz1);
        tvPlatz2 = findViewById(R.id.tvStatistikPlatz2);
        tvPlatz3 = findViewById(R.id.tvStatistikPlatz3);
        tvHinweis = findViewById(R.id.tvStatistikHinweis);
        ivErstesBild = findViewById(R.id.ivStatistikErstesBild);
        cardErsterPlatz = findViewById(R.id.cardStatistikErsterPlatz);
    }

    // Verbindung zwischen Activity, Controller und Datenbank herstellen
    private void datenverbindungEinrichten() {
        datenbankExecutor = Executors.newSingleThreadExecutor();
        ZentraleDatenbank datenbank = ZentraleDatenbank.getInstance(getApplicationContext());
        StatistikVermittler statistikVermittler = new StatistikVermittler(datenbank);
        statistikController = new StatistikController(statistikVermittler, datenbankExecutor, this::runOnUiThread);
        einstellungen = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    }

    // Navigation über die Kopfzeile
    private void navigationEinrichten() {
        findViewById(R.id.btnStatistikStartseite).setOnClickListener(v -> finish());
        findViewById(R.id.btnStatistikZurueck).setOnClickListener(v -> finish());
    }

    // Statistikbeginn laden oder erstmals festlegen
    private void statistikLaden() {
        String gespeichertesStartdatum = einstellungen.getString(KEY_STARTDATUM, null);
        if (gespeichertesStartdatum != null) {
            statistikZeitraumLaden(gespeichertesStartdatum);
            return;
        }
        statistikController.erstesStartdatumAbrufen(new StatistikController.Callback<>() {
                    @Override
                    public void beiErfolg(String startdatum) {
                        if (!activityIstAktiv()) {
                            return;
                        }
                        if (startdatum == null) {
                            hinweisAnzeigen(getString(R.string.statistik_erstes_jahr_hinweis));
                            return;
                        }
                        einstellungen.edit().putString(KEY_STARTDATUM, startdatum).apply();
                        statistikZeitraumLaden(startdatum);
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        statistikFehlerAnzeigen();
                    }
                }
        );
    }

    // Temporäre Vorschau: Top 3 aller bisher geplanten Rezepte anzeigen → über onCreate() anstelle von statistikLaden()
    private void statistikVorschauLaden() {

        LocalDate startDatum = LocalDate.of(1900, 1, 1);
        LocalDate endDatum = LocalDate.now().plusDays(1);

        statistikController.top3Abrufen(
                startDatum,
                endDatum,
                new StatistikController.Callback<>() {

                    @Override
                    public void beiErfolg(List<InhaltEssensplanDAO.TopRezept> ergebnis) {
                        if (!activityIstAktiv()) {
                            return;
                        }

                        List<StatistikRezept> rezepte =
                                statistikRezepteUmwandeln(ergebnis);

                        statistikAnzeigen(rezepte);
                    }

                    @Override
                    public void beiFehler(Exception exception) {
                        statistikFehlerAnzeigen();
                    }
                }
        );
    }

    // Den aktuellen Statistikzeitraum bestimmen
    private void statistikZeitraumLaden(String startdatum) {
        statistikController.zeitraumErmitteln(startdatum, LocalDate.now(), new StatistikController.Callback<>() {
                    @Override
                    public void beiErfolg(StatistikVermittler.StatistikZeitraum zeitraum) {
                        if (!activityIstAktiv()) {
                            return;
                        }
                        if (zeitraum == null) {
                            hinweisAnzeigen(getString(R.string.statistik_erstes_jahr_hinweis));
                            return;
                        }
                        if (!zeitraum.isRueckblickAktiv()) {
                            String naechsterTermin = zeitraum.getNaechsteStatistik().format(datumsFormat);
                            hinweisAnzeigen(getString(R.string.statistik_naechste_auswertung, naechsterTermin));
                            return;
                        }
                        rueckblickLaden(zeitraum);
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        statistikFehlerAnzeigen();
                    }
                }
        );
    }

    // Rückblick laden oder bereits gespeicherten Rückblick anzeigen
    private void rueckblickLaden(StatistikVermittler.StatistikZeitraum zeitraum) {
        String snapshotSchluessel = KEY_SNAPSHOT_PREFIX + zeitraum.getStartDatum();
        String gespeicherterSnapshot = einstellungen.getString(snapshotSchluessel, null);
        if (gespeicherterSnapshot != null) {
            try {
                List<StatistikRezept> rezepte = snapshotAuslesen(gespeicherterSnapshot);
                statistikAnzeigen(rezepte);
                return;
            } catch (JSONException exception) {
                // Bei einem fehlerhaften Snapshot wird die Statistik neu ermittelt
            }
        }
        statistikController.top3Abrufen(zeitraum.getStartDatum(), zeitraum.getEndDatum(), new StatistikController.Callback<>() {
                    @Override
                    public void beiErfolg(List<InhaltEssensplanDAO.TopRezept> ergebnis) {
                        if (!activityIstAktiv()) {
                            return;
                        }
                        List<StatistikRezept> rezepte = statistikRezepteUmwandeln(ergebnis);
                        snapshotSpeichern(snapshotSchluessel, rezepte);
                        statistikAnzeigen(rezepte);
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        statistikFehlerAnzeigen();
                    }
                }
        );
    }

    // Datenbankergebnis in die Anzeige-Daten übertragen
    private List<StatistikRezept> statistikRezepteUmwandeln(List<InhaltEssensplanDAO.TopRezept> ergebnis) {
        List<StatistikRezept> rezepte = new ArrayList<>();
        if (ergebnis == null) {
            return rezepte;
        }
        for (InhaltEssensplanDAO.TopRezept rezept : ergebnis) {
            rezepte.add(new StatistikRezept(rezept.titel, rezept.bildPfad, rezept.anzahl));
        }
        return rezepte;
    }

    // Statistik-Snapshot dauerhaft speichern
    private void snapshotSpeichern(String schluessel, List<StatistikRezept> rezepte) {
        JSONArray jsonArray = new JSONArray();
        try {
            for (StatistikRezept rezept : rezepte) {
                JSONObject objekt = new JSONObject();
                objekt.put("titel", rezept.titel);
                objekt.put("bildPfad", rezept.bildPfad);
                objekt.put("anzahl", rezept.anzahl);
                jsonArray.put(objekt);
            }
            einstellungen.edit().putString(schluessel, jsonArray.toString()).apply();
        } catch (JSONException exception) {
            // Die aktuelle Anzeige funktioniert auch ohne gespeicherten Snapshot
        }
    }

    // Gespeicherten Statistik-Snapshot auslesen
    private List<StatistikRezept> snapshotAuslesen(String snapshot) throws JSONException {
        List<StatistikRezept> rezepte = new ArrayList<>();
        JSONArray jsonArray = new JSONArray(snapshot);
        for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject objekt = jsonArray.getJSONObject(i);
            rezepte.add(new StatistikRezept(objekt.getString("titel"), objekt.isNull("bildPfad") ? null : objekt.getString("bildPfad"), objekt.getInt("anzahl")));
        }
        return rezepte;
    }

    // Statistik auf dem Bildschirm darstellen
    private void statistikAnzeigen(List<StatistikRezept> rezepte) {
        if (rezepte == null || rezepte.isEmpty()) {
            hinweisAnzeigen(getString(R.string.statistik_keine_gerichte));
            return;
        }
        tvHinweis.setVisibility(View.GONE);
        tvJahresTitel.setVisibility(View.VISIBLE);
        StatistikRezept ersterPlatz = rezepte.get(0);
        cardErsterPlatz.setVisibility(View.VISIBLE);
        tvPlatz1.setVisibility(View.VISIBLE);
        tvPlatz1.setText(getString(R.string.statistik_gericht_haeufigkeit, ersterPlatz.titel, ersterPlatz.anzahl));
        bildFuerErstenPlatzLaden(ersterPlatz.bildPfad);
        if (rezepte.size() >= 2) {
            tvPlatz2.setVisibility(View.VISIBLE);
            tvPlatz2.setText(getString(R.string.statistik_gericht_haeufigkeit, rezepte.get(1).titel, rezepte.get(1).anzahl));
        }
        if (rezepte.size() >= 3) {
            tvPlatz3.setVisibility(View.VISIBLE);
            tvPlatz3.setText(getString(R.string.statistik_gericht_haeufigkeit, rezepte.get(2).titel, rezepte.get(2).anzahl));
        }
    }

    // Bild des ersten Platzes laden
    private void bildFuerErstenPlatzLaden(String bildPfad) {
        Bitmap bitmap = BildHelfer.skaliertLaden(bildPfad, 1000, 600);
        if (bitmap != null) {
            ivErstesBild.setImageBitmap(bitmap);
        } else {
            ivErstesBild.setImageResource(android.R.drawable.ic_menu_gallery);
        }
    }

    // Hinweis anzeigen und Statistikbereiche ausblenden
    private void hinweisAnzeigen(String hinweis) {
        tvJahresTitel.setVisibility(View.GONE);
        cardErsterPlatz.setVisibility(View.GONE);
        tvPlatz1.setVisibility(View.GONE);
        tvPlatz2.setVisibility(View.GONE);
        tvPlatz3.setVisibility(View.GONE);
        tvHinweis.setText(hinweis);
        tvHinweis.setVisibility(View.VISIBLE);
    }

    private void statistikFehlerAnzeigen() {
        if (!activityIstAktiv()) {
            return;
        }
        Toast.makeText(this, R.string.statistik_fehler_laden, Toast.LENGTH_LONG).show();
    }

    // Berücksichtigung der Systemleisten bei Edge-to-Edge
    private void fenstereinschuebeEinrichten() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.statistik), (v, insets) -> {
                    Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                    return insets;
                }
        );
    }

    private boolean activityIstAktiv() {
        return !isFinishing() && !isDestroyed();
    }

    @Override
    protected void onDestroy() {
        if (datenbankExecutor != null) {
            datenbankExecutor.shutdown();
        }
        super.onDestroy();
    }

    // Lokales Darstellungsmodell für ein Statistikgericht
    private static class StatistikRezept {

        private final String titel;
        private final String bildPfad;
        private final int anzahl;

        private StatistikRezept(String titel, String bildPfad, int anzahl) {
            this.titel = titel;
            this.bildPfad = bildPfad;
            this.anzahl = anzahl;
        }
    }
}
