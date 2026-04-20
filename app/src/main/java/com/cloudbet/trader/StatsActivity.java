package com.cloudbet.trader;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

// ==================== StatsActivity ====================
public class StatsActivity extends AppCompatActivity {
    
    private TextView tvTotalBets, tvSuccessRate, tvRoi, tvNetProfit;
    private TextView tvAcceptedBets, tvRejectedBets, tvAverageOdds;
    
    private java.text.DecimalFormat df = new java.text.DecimalFormat("#.##");
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.stats);
        
        initUI();
        setupToolbar();
        loadStats();
    }
    
    private void initUI() {
        tvTotalBets = findViewById(R.id.tv_total_bets);
        tvSuccessRate = findViewById(R.id.tv_success_rate);
        tvRoi = findViewById(R.id.tv_roi);
        tvNetProfit = findViewById(R.id.tv_net_profit);
        tvAcceptedBets = findViewById(R.id.tv_accepted_bets);
        tvRejectedBets = findViewById(R.id.tv_rejected_bets);
        tvAverageOdds = findViewById(R.id.tv_average_odds);
    }
    
    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Statistiques");
        }
    }
    
    private void loadStats() {
        String historyJson = getSharedPreferences("CloudBetPrefs", MODE_PRIVATE)
            .getString("bets_history", "[]");
        
        String currency = getSharedPreferences("CloudBetPrefs", MODE_PRIVATE)
            .getString("currency", "SHIB");
        
        String initialBankrollKey = "initial_bankroll_" + getTodayDate();
        String initialBankrollStr = getSharedPreferences("CloudBetPrefs", MODE_PRIVATE)
            .getString(initialBankrollKey, "0");
        
        try {
            JSONArray betsArray = new JSONArray(historyJson);
            
            int totalBets = betsArray.length();
            int acceptedBets = 0;
            int rejectedBets = 0;
            double totalOdds = 0;
            int oddsCount = 0;
            
            for (int i = 0; i < betsArray.length(); i++) {
                JSONObject bet = betsArray.getJSONObject(i);
                String status = bet.getString("status");
                
                if (status.equals("ACCEPTED") || status.equals("PLACED")) {
                    acceptedBets++;
                    totalOdds += bet.getDouble("odds");
                    oddsCount++;
                } else if (status.contains("REJECTED")) {
                    rejectedBets++;
                }
            }
            
            double successRate = totalBets > 0 ? (double) acceptedBets / totalBets * 100 : 0;
            double averageOdds = oddsCount > 0 ? totalOdds / oddsCount : 0;
            
            tvTotalBets.setText(String.valueOf(totalBets));
            tvAcceptedBets.setText(String.valueOf(acceptedBets));
            tvRejectedBets.setText(String.valueOf(rejectedBets));
            tvSuccessRate.setText(df.format(successRate) + "%");
            tvAverageOdds.setText(df.format(averageOdds));
            
            // Calculate ROI and Profit
            calculateFinancialStats(initialBankrollStr, currency);
            
        } catch (Exception e) {
            setDefaultValues();
        }
    }
    
    private void calculateFinancialStats(String initialBankrollStr, String currency) {
        // This would require current balance from API
        // For now, show placeholder
        tvNetProfit.setText("0 " + currency);
        tvRoi.setText("0%");
    }
    
    private void setDefaultValues() {
        tvTotalBets.setText("0");
        tvAcceptedBets.setText("0");
        tvRejectedBets.setText("0");
        tvSuccessRate.setText("0%");
        tvAverageOdds.setText("0");
        tvNetProfit.setText("0 SHIB");
        tvRoi.setText("0%");
    }
    
    private String getTodayDate() {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
    }
    
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}