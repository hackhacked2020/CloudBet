package com.cloudbet.trader;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

public class StrategySpinnerAdapter extends ArrayAdapter<StrategyActivity.Strategy> {
    
    private final StrategyActivity.Strategy[] strategies;
    private final LayoutInflater inflater;
    
    public StrategySpinnerAdapter(Context context, StrategyActivity.Strategy[] strategies) {
        super(context, android.R.layout.simple_spinner_item, strategies);
        this.strategies = strategies;
        this.inflater = LayoutInflater.from(context);
        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    }
    
    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        if (convertView == null) {
            convertView = inflater.inflate(android.R.layout.simple_spinner_item, parent, false);
        }
        
        TextView textView = convertView.findViewById(android.R.id.text1);
        StrategyActivity.Strategy strategy = strategies[position];
        textView.setText(strategy.name + " (" + strategy.minOdds + " - " + strategy.maxOdds + ")");
        
        return convertView;
    }
    
    @Override
    public View getDropDownView(int position, View convertView, @NonNull ViewGroup parent) {
        if (convertView == null) {
            convertView = inflater.inflate(android.R.layout.simple_spinner_dropdown_item, parent, false);
        }
        
        TextView textView = convertView.findViewById(android.R.id.text1);
        StrategyActivity.Strategy strategy = strategies[position];
        textView.setText(strategy.name + " (" + strategy.minOdds + " - " + strategy.maxOdds + ")");
        textView.setTextColor(ContextCompat.getColor(getContext(), android.R.color.primary_text_light));
        
        return convertView;
    }
}