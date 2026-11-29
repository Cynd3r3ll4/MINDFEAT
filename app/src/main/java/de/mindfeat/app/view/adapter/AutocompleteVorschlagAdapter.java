package de.mindfeat.app.view.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;

import de.mindfeat.app.R;

import java.util.List;

public class AutocompleteVorschlagAdapter extends ArrayAdapter<String> {

    private final LayoutInflater inflater;

    public AutocompleteVorschlagAdapter(@NonNull Context context, @NonNull List<String> vorschlaege) {
        super(context, R.layout.autocomplete_vorschlag, vorschlaege);
        inflater = LayoutInflater.from(context);
    }

    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        return vorschlagAnsichtErstellen(position, convertView, parent);
    }

    @NonNull
    @Override
    public View getDropDownView(int position, View convertView, @NonNull ViewGroup parent) {
        return vorschlagAnsichtErstellen(position, convertView, parent);
    }

    private View vorschlagAnsichtErstellen(int position, View convertView, ViewGroup parent) {
        View ansicht = convertView;
        if (ansicht == null) {
            ansicht = inflater.inflate(R.layout.autocomplete_vorschlag, parent, false);
        }
        TextView text = ansicht.findViewById(R.id.tvAutocompleteVorschlag);
        text.setText(getItem(position));
        return ansicht;
    }
}
