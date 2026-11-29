package de.mindfeat.app.view.helfer;

import android.content.Context;
import android.widget.AutoCompleteTextView;

import androidx.core.content.ContextCompat;

import de.mindfeat.app.R;

public class AutocompleteHelfer {

    private AutocompleteHelfer() {
        // Hilfsklasse, keine Instanz erforderlich
    }

    // Einheitliches Design für alle Autocomplete-Popups
    public static void dropdownEinrichten(AutoCompleteTextView feld) {
        Context context = feld.getContext();
        feld.setDropDownBackgroundDrawable(ContextCompat.getDrawable(context, R.drawable.bg_autocomplete_vorschlag));
    }
}
