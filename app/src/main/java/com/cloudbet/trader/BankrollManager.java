package com.cloudbet.trader;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BankrollManager {
    
    private static final String TAG = "BankrollManager";
    private SharedPreferences prefs;
    private String currency;
    private static final int API_MIN_STAKE = 15215;
    
    public BankrollManager(Context context) {
        this.prefs = context.getSharedPreferences("CloudBetPrefs", Context.MODE_PRIVATE);
        this.currency = prefs.getString("currency", "SHIB");
    }
    
    public void updateCredentials() {
        this.currency = prefs.getString("currency", "SHIB");
    }
    
    // Obtenir ou initialiser la bankroll initiale du jour
    public long getInitialBankroll(double currentBalance) {
        String today = getTodayDate();
        String initialKey = "initial_bankroll_" + today;
        
        if (prefs.contains(initialKey)) {
            String saved = prefs.getString(initialKey, "0");
            try {
                long savedBankroll = Long.parseLong(saved);
                
                // Vérification de cohérence
                long totalStaked = getTotalStaked();
                if (totalStaked > 0 && savedBankroll < totalStaked) {
                    // Fichier corrompu, recalculer
                    prefs.edit().remove(initialKey).apply();
                    prefs.edit().putString(initialKey, String.valueOf((long) currentBalance)).apply();
                    return (long) currentBalance;
                }
                
                return savedBankroll;
            } catch (NumberFormatException e) {
                prefs.edit().putString(initialKey, String.valueOf((long) currentBalance)).apply();
                return (long) currentBalance;
            }
        } else {
            prefs.edit().putString(initialKey, String.valueOf((long) currentBalance)).apply();
            return (long) currentBalance;
        }
    }
    
    // Calculer le budget par pari
    public long calculateBudgetPerBet(double currentBalance, int maxBets) {
        long initialBankroll = getInitialBankroll(currentBalance);
        long availableBankroll = (long) (initialBankroll * 0.9);
        long budgetPerBet = availableBankroll / maxBets;
        
        if (budgetPerBet < API_MIN_STAKE) {
            budgetPerBet = API_MIN_STAKE;
        }
        
        return budgetPerBet;
    }
    
    // Obtenir le total misé aujourd'hui (ACCEPTED uniquement)
    public long getTotalStaked() {
        String historyJson = prefs.getString("bets_history", "[]");
        String today = getTodayDate();
        long total = 0;
        
        try {
            JSONArray betsArray = new JSONArray(historyJson);
            for (int i = 0; i < betsArray.length(); i++) {
                JSONObject bet = betsArray.getJSONObject(i);
                
                long timestamp = bet.optLong("timestamp", 0);
                String betDate = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(timestamp));
                
                if (!betDate.equals(today)) continue;
                
                String status = bet.optString("status", "");
                if (status.equals("ACCEPTED") || status.equals("PLACED") || 
                    status.equals("PROCESSED") || status.equals("PENDING_ACCEPTANCE")) {
                    total += bet.optLong("stake", 0);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error calculating total staked: " + e.getMessage());
        }
        
        return total;
    }
    
    // Obtenir le nombre de paris acceptés aujourd'hui
    public int getAcceptedBetsCount() {
        String historyJson = prefs.getString("bets_history", "[]");
        String today = getTodayDate();
        int count = 0;
        
        try {
            JSONArray betsArray = new JSONArray(historyJson);
            for (int i = 0; i < betsArray.length(); i++) {
                JSONObject bet = betsArray.getJSONObject(i);
                
                long timestamp = bet.optLong("timestamp", 0);
                String betDate = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(timestamp));
                
                if (!betDate.equals(today)) continue;
                
                String status = bet.optString("status", "");
                if (status.equals("ACCEPTED") || status.equals("PLACED") || 
                    status.equals("PROCESSED") || status.equals("PENDING_ACCEPTANCE")) {
                    count++;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error counting accepted bets: " + e.getMessage());
        }
        
        return count;
    }
    
    // Obtenir le nombre de paris rejetés aujourd'hui
    public int getRejectedBetsCount() {
        String historyJson = prefs.getString("bets_history", "[]");
        String today = getTodayDate();
        int count = 0;
        
        try {
            JSONArray betsArray = new JSONArray(historyJson);
            for (int i = 0; i < betsArray.length(); i++) {
                JSONObject bet = betsArray.getJSONObject(i);
                
                long timestamp = bet.optLong("timestamp", 0);
                String betDate = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(timestamp));
                
                if (!betDate.equals(today)) continue;
                
                String status = bet.optString("status", "");
                if (status.startsWith("REJECTED")) {
                    count++;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error counting rejected bets: " + e.getMessage());
        }
        
        return count;
    }
    
    // Obtenir la liste des paris du jour
    public List<BetHistoryItem> getTodayBets() {
        List<BetHistoryItem> bets = new ArrayList<>();
        String historyJson = prefs.getString("bets_history", "[]");
        String today = getTodayDate();
        
        try {
            JSONArray betsArray = new JSONArray(historyJson);
            for (int i = 0; i < betsArray.length(); i++) {
                JSONObject bet = betsArray.getJSONObject(i);
                
                long timestamp = bet.optLong("timestamp", 0);
                String betDate = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(timestamp));
                
                if (!betDate.equals(today)) continue;
                
                BetHistoryItem item = new BetHistoryItem();
                item.timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(timestamp));
                item.eventId = bet.optString("event_id", "");
                item.eventName = bet.optString("event_name", "");
                item.marketUrl = bet.optString("market_url", "");
                item.odds = bet.optDouble("odds", 0);
                item.stake = bet.optLong("stake", 0);
                item.status = bet.optString("status", "");
                
                bets.add(item);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting today bets: " + e.getMessage());
        }
        
        return bets;
    }
    
    // Statistiques complètes
    public void getBankrollStats(StatsCallback callback) {
        try {
            String historyJson = prefs.getString("bets_history", "[]");
            JSONArray betsArray = new JSONArray(historyJson);
            
            int totalBets = 0;
            int wonBets = 0;
            double totalProfit = 0;
            
            for (int i = 0; i < betsArray.length(); i++) {
                JSONObject bet = betsArray.getJSONObject(i);
                String status = bet.optString("status", "");
                totalBets++;
                
                if (status.equals("WON") || status.equals("PROCESSED")) {
                    wonBets++;
                    double profit = bet.optDouble("profit", 0);
                    totalProfit += profit;
                }
            }
            
            double winRate = totalBets > 0 ? (double) wonBets / totalBets * 100 : 0;
            
            if (callback != null) {
                callback.onSuccess(totalBets, totalProfit, winRate);
            }
            
        } catch (Exception e) {
            if (callback != null) {
                callback.onError(e.getMessage());
            }
        }
    }
    
    private String getTodayDate() {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
    }
    
    public void resetTodayState() {
        String today = getTodayDate();
        String initialKey = "initial_bankroll_" + today;
        prefs.edit().remove(initialKey).apply();
    }
    
    // Classes
    public static class BetHistoryItem {
        public String timestamp;
        public String eventId;
        public String eventName;
        public String marketUrl;
        public double odds;
        public long stake;
        public String status;
    }
    
    public interface StatsCallback {
        void onSuccess(int totalBets, double totalProfit, double winRate);
        void onError(String error);
    }
    
    public static class ProfitInfo {
        public double profit;
        public double roi;
        
        public ProfitInfo(double profit, double roi) {
            this.profit = profit;
            this.roi = roi;
        }
    }
}