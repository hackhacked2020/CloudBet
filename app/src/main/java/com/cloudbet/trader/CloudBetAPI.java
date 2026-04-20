package com.cloudbet.trader;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class CloudBetAPI {
    
    private static final String TAG = "CloudBetAPI";
    private static final String API_BASE = "https://sports-api.cloudbet.com";
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    
    private Context context;
    private OkHttpClient client;
    private SharedPreferences prefs;
    private String apiKey;
    private String currency;
    
    public interface BalanceCallback {
        void onSuccess(double balance);
        void onError(String error);
    }
    
    public interface BetCallback {
        void onSuccess(String eventName, double odds, long stake);
        void onPriceTooHigh(double marketPrice);
        void onMarketSuspended();
        void onError(String error);
        void onDuplicate();
    }
    
    public interface EventsCallback {
        void onSuccess(JSONArray data);
        void onError(String error);
    }
    
    public CloudBetAPI(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences("CloudBetPrefs", Context.MODE_PRIVATE);
        this.apiKey = prefs.getString("api_key", "");
        this.currency = prefs.getString("currency", "SHIB");
        
        this.client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();
    }
    
    public void updateCredentials() {
        this.apiKey = prefs.getString("api_key", "");
        this.currency = prefs.getString("currency", "SHIB");
    }
    
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isEmpty();
    }
    
    public boolean isBetAlreadyPlaced(String eventId, String marketUrl, double odds) {
        String historyJson = prefs.getString("bets_history", "[]");
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        
        try {
            JSONArray betsArray = new JSONArray(historyJson);
            for (int i = 0; i < betsArray.length(); i++) {
                JSONObject bet = betsArray.getJSONObject(i);
                
                // Vérifier la date
                long timestamp = bet.optLong("timestamp", 0);
                String betDate = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(timestamp));
                
                if (!betDate.equals(today)) continue;
                
                // Vérifier eventId et marketUrl
                if (bet.getString("event_id").equals(eventId) && 
                    bet.getString("market_url").equals(marketUrl)) {
                    
                    String status = bet.optString("status", "");
                    if (status.equals("ACCEPTED") || status.equals("PLACED") || 
                        status.equals("PROCESSED") || status.equals("PENDING_ACCEPTANCE")) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error checking duplicate bet: " + e.getMessage());
        }
        return false;
    }
    
    // Get Account Balance
    public void getBalance(BalanceCallback callback) {
        if (!isConfigured()) {
            callback.onError("API non configurée");
            return;
        }
        
        String url = API_BASE + "/pub/v1/account/currencies/" + currency + "/balance";
        
        Request request = new Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        String jsonData = response.body().string();
                        JSONObject json = new JSONObject(jsonData);
                        double balance = json.optDouble("amount", 0);
                        callback.onSuccess(balance);
                    } catch (Exception e) {
                        callback.onError("Erreur parsing: " + e.getMessage());
                    }
                } else {
                    callback.onError("HTTP Error: " + response.code());
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onError("Réseau: " + e.getMessage());
            }
        });
    }
    
    // Get Soccer Competitions
    public void getCompetitions(EventsCallback callback) {
        if (!isConfigured()) {
            callback.onError("API non configurée");
            return;
        }
        
        String url = API_BASE + "/pub/v2/odds/sports/soccer";
        
        Request request = new Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        String jsonData = response.body().string();
                        JSONObject root = new JSONObject(jsonData);
                        JSONArray competitions = new JSONArray();
                        
                        if (root.has("categories")) {
                            JSONArray categories = root.getJSONArray("categories");
                            for (int i = 0; i < categories.length(); i++) {
                                JSONObject category = categories.getJSONObject(i);
                                if (category.has("competitions")) {
                                    JSONArray comps = category.getJSONArray("competitions");
                                    for (int j = 0; j < comps.length(); j++) {
                                        JSONObject comp = comps.getJSONObject(j);
                                        if (comp.optInt("eventCount", 0) > 0) {
                                            JSONObject competition = new JSONObject();
                                            competition.put("key", comp.getString("key"));
                                            competition.put("name", comp.getString("name"));
                                            competition.put("eventCount", comp.optInt("eventCount", 0));
                                            competitions.put(competition);
                                        }
                                    }
                                }
                            }
                        }
                        
                        callback.onSuccess(competitions);
                        
                    } catch (Exception e) {
                        Log.e(TAG, "Error parsing competitions", e);
                        callback.onError("Erreur parsing: " + e.getMessage());
                    }
                } else {
                    callback.onError("HTTP Error: " + response.code());
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onError("Réseau: " + e.getMessage());
            }
        });
    }
    
    // Get Events for Competition
    public void getCompetitionEvents(String competitionKey, EventsCallback callback) {
        if (!isConfigured()) {
            callback.onError("API non configurée");
            return;
        }
        
        String url = API_BASE + "/pub/v2/odds/competitions/" + competitionKey;
        
        Request request = new Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        String jsonData = response.body().string();
                        JSONObject root = new JSONObject(jsonData);
                        JSONArray events = root.optJSONArray("events");
                        if (events == null) events = new JSONArray();
                        
                        JSONArray tradingEvents = new JSONArray();
                        for (int i = 0; i < events.length(); i++) {
                            JSONObject event = events.getJSONObject(i);
                            String status = event.optString("status", "");
                            String eventName = event.optString("name", "");
                            String cutoffTime = event.optString("cutoffTime", "");
                            
                            boolean isRealMatch = eventName.contains(" v ") || eventName.contains(" vs ");
                            
                            boolean isFuture = false;
                            try {
                                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                                sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
                                Date cutoff = sdf.parse(cutoffTime);
                                isFuture = cutoff.after(new Date());
                            } catch (Exception e) {
                                isFuture = false;
                            }
                            
                            if ("TRADING".equals(status) && isRealMatch && isFuture) {
                                tradingEvents.put(event);
                            }
                        }
                        
                        callback.onSuccess(tradingEvents);
                        
                    } catch (Exception e) {
                        Log.e(TAG, "Error parsing competition events", e);
                        callback.onError("Erreur parsing: " + e.getMessage());
                    }
                } else {
                    callback.onError("HTTP Error: " + response.code());
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onError("Réseau: " + e.getMessage());
            }
        });
    }
    
    // Get Event Details
    public void getEventDetails(String eventId, EventsCallback callback) {
        if (!isConfigured()) {
            callback.onError("API non configurée");
            return;
        }
        
        String url = API_BASE + "/pub/v2/odds/events/" + eventId;
        
        Request request = new Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        String jsonData = response.body().string();
                        JSONObject eventObject = new JSONObject(jsonData);
                        
                        JSONArray resultArray = new JSONArray();
                        if (eventObject.has("markets")) {
                            resultArray.put(eventObject);
                        }
                        callback.onSuccess(resultArray);
                        
                    } catch (Exception e) {
                        Log.e(TAG, "Error parsing event details", e);
                        callback.onError("Erreur parsing: " + e.getMessage());
                    }
                } else {
                    callback.onError("HTTP Error: " + response.code());
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onError("Réseau: " + e.getMessage());
            }
        });
    }
    
    // Get Fresh Odds
    public void getFreshOdds(String eventId, EventsCallback callback) {
        getEventDetails(eventId, callback);
    }
    
    // Place a Bet with automatic retry
    public void placeBetWithRetry(String eventId, String eventName, String marketUrl,
                                   String outcome, double odds, long stake, 
                                   BetCallback callback, int maxRetries) {
        placeBet(eventId, eventName, marketUrl, outcome, odds, stake, new BetCallback() {
            @Override
            public void onSuccess(String name, double placedOdds, long placedStake) {
                callback.onSuccess(name, placedOdds, placedStake);
            }
            
            @Override
            public void onPriceTooHigh(double marketPrice) {
                if (maxRetries > 0) {
                    Log.d(TAG, "Retrying with market price: " + marketPrice);
                    placeBetWithRetry(eventId, eventName, marketUrl, outcome, 
                                     marketPrice, stake, callback, maxRetries - 1);
                } else {
                    callback.onError("Prix trop élevé après retentatives");
                }
            }
            
            @Override
            public void onMarketSuspended() {
                callback.onMarketSuspended();
            }
            
            @Override
            public void onError(String error) {
                callback.onError(error);
            }
            
            @Override
            public void onDuplicate() {
                callback.onDuplicate();
            }
        });
    }
    
    // Place a Bet
    private void placeBet(String eventId, String eventName, String marketUrl, 
                         String outcome, double odds, long stake, BetCallback callback) {
        if (!isConfigured()) {
            callback.onError("API non configurée");
            return;
        }
        
        if (isBetAlreadyPlaced(eventId, marketUrl, odds)) {
            callback.onDuplicate();
            return;
        }
        
        String uuid = UUID.randomUUID().toString();
        
        JSONObject betData = new JSONObject();
        try {
            betData.put("acceptPriceChange", "ANY");
            betData.put("currency", currency);
            betData.put("eventId", eventId);
            betData.put("marketUrl", marketUrl);
            betData.put("price", String.valueOf(odds));
            betData.put("referenceId", uuid);
            betData.put("stake", String.valueOf(stake));
        } catch (Exception e) {
            callback.onError("Erreur construction JSON");
            return;
        }
        
        Log.d(TAG, "Placing bet: " + betData.toString());
        
        RequestBody body = RequestBody.create(JSON, betData.toString());
        
        Request request = new Request.Builder()
            .url(API_BASE + "/pub/v3/bets/place")
            .header("X-API-Key", apiKey)
            .header("Content-Type", "application/json")
            .post(body)
            .build();
        
        final String finalEventName = eventName;
        final String finalEventId = eventId;
        final long finalStake = stake;
        final double finalOdds = odds;
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String jsonData = response.body().string();
                Log.d(TAG, "Bet response: " + jsonData);
                
                if (response.isSuccessful()) {
                    try {
                        JSONObject json = new JSONObject(jsonData);
                        String status = json.optString("status", "ERROR");
                        
                        if (status.equals("PROCESSED") || status.equals("ACCEPTED") || 
                            status.equals("PLACED") || status.equals("PENDING_ACCEPTANCE")) {
                            
                            double finalPrice = json.optDouble("price", finalOdds);
                            saveBetToHistory(finalEventId, finalEventName, marketUrl, finalPrice, finalStake, status);
                            callback.onSuccess(finalEventName, finalPrice, finalStake);
                            
                        } else if (status.equals("PRICE_ABOVE_MARKET")) {
                            double marketPrice = json.optDouble("price", 0);
                            if (marketPrice > 0) {
                                callback.onPriceTooHigh(marketPrice);
                            } else {
                                callback.onError("Cote trop élevée");
                            }
                        } else if (status.equals("MARKET_SUSPENDED")) {
                            saveBetToHistory(finalEventId, finalEventName, marketUrl, finalOdds, finalStake, "REJECTED_SUSPENDED");
                            callback.onMarketSuspended();
                        } else {
                            String error = json.optString("message", "Unknown error");
                            saveBetToHistory(finalEventId, finalEventName, marketUrl, finalOdds, finalStake, "REJECTED_" + status);
                            callback.onError(error);
                        }
                    } catch (Exception e) {
                        callback.onError("Erreur parsing: " + e.getMessage());
                    }
                } else {
                    callback.onError("HTTP Error: " + response.code());
                }
            }
            
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onError("Réseau: " + e.getMessage());
            }
        });
    }
    
    private void saveBetToHistory(String eventId, String eventName, String marketUrl, 
                                   double odds, long stake, String status) {
        String historyJson = prefs.getString("bets_history", "[]");
        try {
            JSONArray betsArray = new JSONArray(historyJson);
            JSONObject newBet = new JSONObject();
            newBet.put("timestamp", System.currentTimeMillis());
            newBet.put("event_id", eventId);
            newBet.put("event_name", eventName);
            newBet.put("market_url", marketUrl);
            newBet.put("odds", odds);
            newBet.put("stake", stake);
            newBet.put("status", status);
            betsArray.put(newBet);
            prefs.edit().putString("bets_history", betsArray.toString()).apply();
            
            Log.d(TAG, "Bet saved: " + eventName + " - " + status);
        } catch (Exception e) {
            Log.e(TAG, "Error saving bet: " + e.getMessage());
        }
    }
}