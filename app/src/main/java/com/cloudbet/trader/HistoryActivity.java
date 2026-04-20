package com.cloudbet.trader;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

// ==================== HistoryActivity ====================
public class HistoryActivity extends AppCompatActivity {
    
    private LinearLayout historyContainer;
    private ScrollView scrollHistory;
    private MaterialButton btnClearHistory;
    private TextView tvEmptyHistory;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.history);
        
        initUI();
        setupToolbar();
        loadHistory();
    }
    
    private void initUI() {
        historyContainer = findViewById(R.id.history_container);
        scrollHistory = findViewById(R.id.scroll_history);
        btnClearHistory = findViewById(R.id.btn_clear_history);
        tvEmptyHistory = findViewById(R.id.tv_empty_history);
        
        btnClearHistory.setOnClickListener(v -> confirmClearHistory());
    }
    
    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Historique");
        }
    }
    
    private void loadHistory() {
        historyContainer.removeAllViews();
        
        String historyJson = getSharedPreferences("CloudBetPrefs", MODE_PRIVATE)
            .getString("bets_history", "[]");
        
        try {
            JSONArray betsArray = new JSONArray(historyJson);
            
            if (betsArray.length() == 0) {
                tvEmptyHistory.setVisibility(View.VISIBLE);
                btnClearHistory.setEnabled(false);
                return;
            }
            
            tvEmptyHistory.setVisibility(View.GONE);
            btnClearHistory.setEnabled(true);
            
            // Reverse order (newest first)
            for (int i = betsArray.length() - 1; i >= 0; i--) {
                JSONObject bet = betsArray.getJSONObject(i);
                addBetCard(bet);
            }
            
        } catch (Exception e) {
            tvEmptyHistory.setVisibility(View.VISIBLE);
            Toast.makeText(this, "Erreur chargement historique", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void addBetCard(JSONObject bet) throws Exception {
        View card = getLayoutInflater().inflate(R.layout.bet_item, null);
        
        TextView tvDate = card.findViewById(R.id.tv_date);
        TextView tvEvent = card.findViewById(R.id.tv_event);
        TextView tvMarket = card.findViewById(R.id.tv_market);
        TextView tvOdds = card.findViewById(R.id.tv_odds);
        TextView tvStake = card.findViewById(R.id.tv_stake);
        TextView tvStatus = card.findViewById(R.id.tv_status);
        View statusIndicator = card.findViewById(R.id.status_indicator);
        
        long timestamp = bet.getLong("timestamp");
        String dateStr = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).format(new Date(timestamp));
        tvDate.setText(dateStr);
        
        tvEvent.setText(bet.getString("event_name"));
        
        String marketUrl = bet.getString("market_url");
        String marketDisplay = marketUrl.length() > 30 ? marketUrl.substring(0, 27) + "..." : marketUrl;
        tvMarket.setText(marketDisplay);
        
        double odds = bet.getDouble("odds");
        tvOdds.setText(String.format(Locale.US, "%.2f", odds));
        
        long stake = bet.getLong("stake");
        tvStake.setText(String.format(Locale.US, "%d SHIB", stake));
        
        String status = bet.getString("status");
        tvStatus.setText(status);
        
        if (status.equals("ACCEPTED") || status.equals("PLACED")) {
            tvStatus.setTextColor(getColor(R.color.success));
            statusIndicator.setBackgroundColor(getColor(R.color.success));
        } else if (status.contains("REJECTED")) {
            tvStatus.setTextColor(getColor(R.color.error));
            statusIndicator.setBackgroundColor(getColor(R.color.error));
        } else {
            tvStatus.setTextColor(getColor(R.color.warning));
            statusIndicator.setBackgroundColor(getColor(R.color.warning));
        }
        
        historyContainer.addView(card);
    }
    
    private void confirmClearHistory() {
        new AlertDialog.Builder(this)
            .setTitle("Effacer l'historique")
            .setMessage("Voulez-vous vraiment effacer tout l'historique des paris ?")
            .setPositiveButton("Oui", (dialog, which) -> clearHistory())
            .setNegativeButton("Non", null)
            .show();
    }
    
    private void clearHistory() {
        getSharedPreferences("CloudBetPrefs", MODE_PRIVATE)
            .edit()
            .putString("bets_history", "[]")
            .apply();
        
        loadHistory();
        Toast.makeText(this, "Historique effacé", Toast.LENGTH_SHORT).show();
    }
    
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}