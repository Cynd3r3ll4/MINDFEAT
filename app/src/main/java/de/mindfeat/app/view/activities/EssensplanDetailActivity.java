package de.mindfeat.app.view.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import de.mindfeat.app.MainActivity;
import de.mindfeat.app.R;
import de.mindfeat.app.controller.EssensplanController;
import de.mindfeat.app.model.datengrundlage.ZentraleDatenbank;
import de.mindfeat.app.model.vermittler.EssensplanVermittler;

public class EssensplanDetailActivity extends AppCompatActivity {

    public static final String EXTRA_ESSENSPLAN_ID = "essensplan_id";
    private TextView tvZeitraum;
    private TextView tvDauer;
    private LinearLayout layoutTagesEintraege;
    private EssensplanController essensplanController;
    private java.util.concurrent.ExecutorService datenbankExecutor;
    private final DateTimeFormatter datumsFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY);
    private PopupWindow essensplanAktionsPopup;
    private FrameLayout layoutLoeschDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_essensplan_detail);
        ansichtenInitialisieren();
        datenverbindungEinrichten();
        navigationEinrichten();
        fenstereinschuebeEinrichten();
        ImageButton btnEssensplanDetailAktionen = findViewById(R.id.btnEssensplanDetailAktionen);
        btnEssensplanDetailAktionen.setOnClickListener(v -> {
            if (essensplanAktionsPopup != null && essensplanAktionsPopup.isShowing()) {
                essensplanAktionsPopup.dismiss();
            } else {
                zeigeEssensplanAktionsmenue(btnEssensplanDetailAktionen);
            }
        });
    }

    // Verknüpfung der UI-Elemente
    private void ansichtenInitialisieren() {
        tvZeitraum = findViewById(R.id.tvEssensplanDetailZeitraum);
        tvDauer = findViewById(R.id.tvEssensplanDetailDauer);
        layoutTagesEintraege = findViewById(R.id.layoutEssensplanDetailTage);
        layoutTagesEintraege.setClipChildren(false);
        layoutTagesEintraege.setClipToPadding(false);
        layoutLoeschDialog = findViewById(R.id.layoutEssensplanLoeschDialog);
    }

    // Verbindung zwischen Activity, Controller und Datenbank herstellen
    private void datenverbindungEinrichten() {
        datenbankExecutor = java.util.concurrent.Executors.newSingleThreadExecutor();
        ZentraleDatenbank datenbank = ZentraleDatenbank.getInstance(getApplicationContext());
        EssensplanVermittler essensplanVermittler = new EssensplanVermittler(datenbank);
        essensplanController = new EssensplanController(essensplanVermittler, datenbankExecutor, this::runOnUiThread);
    }

    // Essensplan-ID aus dem Intent lesen und Details laden
    private void essensplanDetailsLaden() {
        int essensplanId = getIntent().getIntExtra(EXTRA_ESSENSPLAN_ID, -1);
        if (essensplanId < 1) {
            Toast.makeText(this, "Der ausgewählte Essensplan konnte nicht geöffnet werden.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        essensplanController.nachIdMitDetailsAbrufen(essensplanId, new EssensplanController.Callback<>() {
                    @Override
                    public void beiErfolg(EssensplanVermittler.EssensplanDetails details) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (details == null || details.getEssensplan() == null) {
                            Toast.makeText(EssensplanDetailActivity.this, "Der Essensplan wurde nicht gefunden.", Toast.LENGTH_LONG).show();
                            finish();
                            return;
                        }
                        essensplanAnzeigen(details);
                    }
                    @Override
                    public void beiFehler(Exception exception) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(EssensplanDetailActivity.this, "Der Essensplan konnte nicht geladen werden.", Toast.LENGTH_LONG).show();
                        finish();
                    }
                }
        );
    }

    // Zeitraum, Dauer und Tagesinhalte anzeigen
    private void essensplanAnzeigen(EssensplanVermittler.EssensplanDetails details) {
        LocalDate startDatum;
        LocalDate endDatum;
        try {
            startDatum = LocalDate.parse(details.getEssensplan().getStartDatum());
            endDatum = LocalDate.parse(details.getEssensplan().getEndDatum());
        } catch (Exception exception) {
            Toast.makeText(this, "Der gespeicherte Zeitraum ist ungültig.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        tvZeitraum.setText(zeitraumFormatieren(startDatum, endDatum));
        tvDauer.setText(dauerFormatieren(startDatum, endDatum));
        Map<String, List<String>> eintraegeNachDatum = eintraegeNachDatumGruppieren(details);
        tagesEintraegeErstellen(startDatum, endDatum, eintraegeNachDatum);
    }

    // Datumsbereich formatieren
    private String zeitraumFormatieren(LocalDate startDatum, LocalDate endDatum) {
        String start = startDatum.format(datumsFormat);
        String ende = endDatum.format(datumsFormat);
        if (startDatum.equals(endDatum)) {
            return start;
        }
        return start + "\n– " + ende;
    }

    // Tagesanzahl und Wochentagsbereich anzeigen
    private String dauerFormatieren(LocalDate startDatum, LocalDate endDatum) {
        long anzahlTage = ChronoUnit.DAYS.between(startDatum, endDatum) + 1;
        String dauer = getResources().getQuantityString(R.plurals.essensplan_dauer_tage, (int) anzahlTage, anzahlTage);
        String startKuerzel = wochentagsKuerzelErmitteln(startDatum);
        if (startDatum.equals(endDatum)) {
            return dauer + ": " + startKuerzel;
        }
        String endeKuerzel = wochentagsKuerzelErmitteln(endDatum);
        return dauer + ": " + startKuerzel + " – " + endeKuerzel;
    }

    private void zeigeEssensplanAktionsmenue(View anker) {
        View popupView = LayoutInflater.from(this).inflate(R.layout.popup_rezept_aktionen, null, false);
        PopupWindow popupWindow = new PopupWindow(popupView, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popupWindow.setBackgroundDrawable(getDrawable(R.drawable.bg_popup_aktionen));
        popupWindow.setOutsideTouchable(true);
        popupWindow.setTouchable(true);
        float dichte = getResources().getDisplayMetrics().density;
        popupWindow.setElevation(8 * dichte);
        popupWindow.setOnDismissListener(() -> essensplanAktionsPopup = null);
        popupView.findViewById(R.id.zeileBearbeiten).setOnClickListener(v -> {
            popupWindow.dismiss();
            int essensplanId = getIntent().getIntExtra(EXTRA_ESSENSPLAN_ID, -1);
            if (essensplanId < 1) {
                Toast.makeText(this, "Der Essensplan konnte nicht bearbeitet werden.", Toast.LENGTH_LONG).show();
                return;
            }
            Intent intent = new Intent(EssensplanDetailActivity.this, EssensplanErstellenActivity.class);
            intent.putExtra(EXTRA_ESSENSPLAN_ID, essensplanId);
            startActivity(intent);
        });
        popupView.findViewById(R.id.zeileLoeschen).setOnClickListener(v -> {
            popupWindow.dismiss();
            essensplanLoeschenBestaetigen();
        });
        essensplanAktionsPopup = popupWindow;
        popupWindow.showAsDropDown(anker, 0, 0, Gravity.END);
    }

    // Löschdialog anzeigen und Schaltflächen verbinden
    private void essensplanLoeschenBestaetigen() {
        layoutLoeschDialog.setVisibility(View.VISIBLE);
        layoutLoeschDialog.findViewById(R.id.btnAbbrechen).setOnClickListener(v ->
                        layoutLoeschDialog.setVisibility(View.GONE));
        layoutLoeschDialog.findViewById(R.id.btnLoeschen).setOnClickListener(v -> essensplanLoeschenAusfuehren());
    }

    // Essensplan über den Controller löschen
    private void essensplanLoeschenAusfuehren() {
        int essensplanId = getIntent().getIntExtra(EXTRA_ESSENSPLAN_ID, -1);
        if (essensplanId < 1) {
            Toast.makeText(this, R.string.essensplan_fehler_loeschen, Toast.LENGTH_LONG).show();
            return;
        }
        layoutLoeschDialog.findViewById(R.id.btnLoeschen).setEnabled(false);
        essensplanController.loeschen(essensplanId, new EssensplanController.Callback<>() {
            @Override
            public void beiErfolg(Void ergebnis) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(EssensplanDetailActivity.this, R.string.essensplan_erfolgreich_geloescht, Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void beiFehler(Exception exception) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                layoutLoeschDialog.findViewById(R.id.btnLoeschen).setEnabled(true);
                Toast.makeText(EssensplanDetailActivity.this, R.string.essensplan_fehler_loeschen, Toast.LENGTH_LONG).show();
            }
        });
    }

    // Rezeptnamen anhand des gespeicherten Eintragsdatums gruppieren
    private Map<String, List<String>> eintraegeNachDatumGruppieren(EssensplanVermittler.EssensplanDetails details) {
        Map<String, List<String>> eintraegeNachDatum = new HashMap<>();
        for (EssensplanVermittler.InhaltMitRezept inhaltMitRezept : details.getEintraege()) {
            if (inhaltMitRezept == null
                    || inhaltMitRezept.getEintrag() == null
                    || inhaltMitRezept.getRezeptDetails() == null
                    || inhaltMitRezept.getRezeptDetails().getRezept() == null) {
                continue;
            }
            String datum = inhaltMitRezept.getEintrag().getDatum();
            String titel = inhaltMitRezept.getRezeptDetails().getRezept().getTitel();
            if (datum == null || titel == null || titel.trim().isEmpty()) {
                continue;
            }
            eintraegeNachDatum.computeIfAbsent(datum, key -> new ArrayList<>()).add(titel.trim());
        }
        return eintraegeNachDatum;
    }

    // Für jeden Kalendertag eine nicht editierbare Tageszeile erzeugen
    private void tagesEintraegeErstellen(LocalDate startDatum, LocalDate endDatum, Map<String, List<String>> eintraegeNachDatum) {
        layoutTagesEintraege.removeAllViews();
        LocalDate datum = startDatum;
        while (!datum.isAfter(endDatum)) {
            List<String> rezepte = eintraegeNachDatum.get(datum.toString());
            tagesEintragHinzufuegen(datum, rezepte);
            datum = datum.plusDays(1);
        }
    }

    // Eine Tageszeile mit Wochentagskürzel und Rezeptnamen erstellen
    private void tagesEintragHinzufuegen(LocalDate datum, List<String> rezepte) {
        LinearLayout zeile = new LinearLayout(this);
        zeile.setOrientation(LinearLayout.HORIZONTAL);
        zeile.setGravity(Gravity.CENTER_VERTICAL);
        zeile.setPadding(0, dpZuPixel(6), 0, dpZuPixel(6));
        zeile.setClipChildren(false);
        zeile.setClipToPadding(false);
        LinearLayout.LayoutParams zeilenParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zeile.setLayoutParams(zeilenParams);
        FrameLayout tagAnsicht = (FrameLayout) LayoutInflater.from(this).inflate(R.layout.dynamische_buttons, zeile, false);
        TextView tagText = tagAnsicht.findViewById(R.id.tvSchrittNummer);
        tagText.setText(wochentagsKuerzelErmitteln(datum));
        LinearLayout.LayoutParams tagParams = new LinearLayout.LayoutParams(dpZuPixel(44), dpZuPixel(44));
        tagParams.setMargins(0, 0, dpZuPixel(12), 0);
        tagAnsicht.setLayoutParams(tagParams);
        zeile.addView(tagAnsicht);
        String rezeptText = "–";
        if (rezepte != null && !rezepte.isEmpty()) {
            rezeptText = android.text.TextUtils.join(", ", rezepte);
        }
        TextView rezeptAnzeige = new TextView(this);
        rezeptAnzeige.setText(rezeptText);
        rezeptAnzeige.setTextAppearance(R.style.TextAppearance_Mindfeat_DetailText);
        rezeptAnzeige.setGravity(Gravity.CENTER_VERTICAL);
        rezeptAnzeige.setPadding(dpZuPixel(4), dpZuPixel(10), dpZuPixel(4), dpZuPixel(10));
        LinearLayout.LayoutParams rezeptParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rezeptParams.setMargins(dpZuPixel(2), dpZuPixel(4), dpZuPixel(2), dpZuPixel(4));
        rezeptAnzeige.setLayoutParams(rezeptParams);
        zeile.addView(rezeptAnzeige);
        layoutTagesEintraege.addView(zeile);
    }

    // Wochentagskürzel exakt wie in der Erstellungsansicht bestimmen
    private String wochentagsKuerzelErmitteln(LocalDate datum) {
        switch (datum.getDayOfWeek()) {
            case MONDAY:
                return "Mo";
            case TUESDAY:
                return "Di";
            case WEDNESDAY:
                return "Mi";
            case THURSDAY:
                return "Do";
            case FRIDAY:
                return "Fr";
            case SATURDAY:
                return "Sa";
            case SUNDAY:
                return "So";
            default:
                return "";
        }
    }

    // Navigation zur Startseite und zurück
    private void navigationEinrichten() {
        findViewById(R.id.btnEssensplanDetailZurueck).setOnClickListener(v -> finish());
        findViewById(R.id.btnEssensplanDetailStartseite).setOnClickListener(v -> {
            Intent intent = new Intent(EssensplanDetailActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });
    }

    // Berücksichtigung der Systemleisten bei Edge-to-Edge
    private void fenstereinschuebeEinrichten() {
        View root = findViewById(R.id.essensplanDetail);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private int dpZuPixel(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (essensplanController != null) {
            essensplanDetailsLaden();
        }
    }

    @Override
    protected void onDestroy() {
        if (datenbankExecutor != null) {
            datenbankExecutor.shutdown();
        }
        super.onDestroy();
    }
}
