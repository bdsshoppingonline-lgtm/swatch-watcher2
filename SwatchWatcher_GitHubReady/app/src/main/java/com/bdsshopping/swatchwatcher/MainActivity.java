package com.bdsshopping.swatchwatcher;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final String CHANNEL_ID = "swatch_watcher_alerts";
    private static final long CHECK_INTERVAL_MS = 5 * 60 * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running = false;

    private TextView statusText;
    private TextView logText;
    private Button startButton;

    private final Map<String, String> watchedPages = new LinkedHashMap<>();

    private final String[] keywords = new String[] {
            "lan ba", "ocho negro", "royal pop", "disponible", "boutique",
            "stock", "paris", "versailles", "champs", "louvre", "haussmann"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        watchedPages.put("LAN BA", "https://www.swatch.com/fr-fr/lan-ba-ssx03l100n/SSX03L100N.html");
        watchedPages.put("OCHO NEGRO", "https://www.swatch.com/fr-fr/ocho-negro-ssx03w101n/SSX03W101N.html");
        watchedPages.put("Royal Pop", "https://www.swatch.com/fr-fr/royal-pop.html");
        watchedPages.put("Boutique Versailles 78", "https://www.swatch.com/fr-fr/storedetails?sid=P13624");
        watchedPages.put("Store Locator", "https://www.swatch.com/fr-fr/stores");

        createNotificationChannel();
        requestNotificationPermission();
        buildUi();

        log("Application prête.");
        log("Appuie sur START pour surveiller LAN BA / OCHO NEGRO.");
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 32);

        TextView title = new TextView(this);
        title.setText("Swatch Royal Pop Watcher");
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);

        statusText = new TextView(this);
        statusText.setText("Statut : arrêté");
        statusText.setTextSize(16);
        statusText.setPadding(0, 30, 0, 20);

        startButton = new Button(this);
        startButton.setText("START");
        startButton.setOnClickListener(v -> {
            if (running) stopWatching(); else startWatching();
        });

        logText = new TextView(this);
        logText.setTextSize(14);
        logText.setPadding(0, 24, 0, 0);
        logText.setMovementMethod(new ScrollingMovementMethod());

        root.addView(title);
        root.addView(statusText);
        root.addView(startButton);
        root.addView(logText);

        setContentView(root);
    }

    private void startWatching() {
        running = true;
        startButton.setText("STOP");
        statusText.setText("Statut : surveillance active - toutes les 5 minutes");
        log("Surveillance démarrée.");
        runCheck();
    }

    private void stopWatching() {
        running = false;
        startButton.setText("START");
        statusText.setText("Statut : arrêté");
        handler.removeCallbacksAndMessages(null);
        log("Surveillance arrêtée.");
    }

    private void runCheck() {
        if (!running) return;

        new Thread(() -> {
            for (Map.Entry<String, String> entry : watchedPages.entrySet()) {
                String name = entry.getKey();
                String url = entry.getValue();

                try {
                    String html = fetchUrl(url);
                    String text = cleanHtml(html);
                    String hash = sha256(text);

                    SharedPreferences prefs = getSharedPreferences("swatch_watcher", Context.MODE_PRIVATE);
                    String oldHash = prefs.getString("hash_" + name, null);

                    if (oldHash == null) {
                        prefs.edit().putString("hash_" + name, hash).apply();
                        uiLog("INIT " + name + " : référence enregistrée.");
                    } else if (!oldHash.equals(hash)) {
                        prefs.edit().putString("hash_" + name, hash).apply();
                        String extract = extractUsefulText(text);
                        uiLog("ALERTE changement détecté : " + name);
                        showNotification(name, url, extract);
                    } else {
                        uiLog("OK " + name + " : pas de changement.");
                    }

                } catch (Exception e) {
                    uiLog("ERREUR " + name + " : " + e.getMessage());
                }
            }

            handler.postDelayed(this::runCheck, CHECK_INTERVAL_MS);
        }).start();
    }

    private String fetchUrl(String urlString) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlString).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 Android SwatchWatcher/1.0");
        connection.setRequestProperty("Accept-Language", "fr-FR,fr;q=0.9,en;q=0.8");

        int status = connection.getResponseCode();
        BufferedReader reader;
        if (status >= 200 && status < 400) {
            reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
        } else {
            reader = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
        }

        StringBuilder result = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) result.append(line).append("\n");
        reader.close();

        if (status < 200 || status >= 400) throw new Exception("HTTP " + status);
        return result.toString();
    }

    private String cleanHtml(String html) {
        return html
                .replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?is)<[^>]+>", " ")
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.FRANCE);
    }

    private String extractUsefulText(String text) {
        StringBuilder snippets = new StringBuilder();
        for (String keyword : keywords) {
            int index = text.indexOf(keyword);
            if (index >= 0) {
                int start = Math.max(0, index - 100);
                int end = Math.min(text.length(), index + 220);
                snippets.append(text, start, end).append("\n\n");
                if (snippets.length() > 600) break;
            }
        }
        if (snippets.length() == 0) return "La page a changé, mais aucun mot-clé prioritaire n'a été isolé.";
        return snippets.toString();
    }

    private String sha256(String input) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] bytes = digest.digest(input.getBytes("UTF-8"));
        StringBuilder hex = new StringBuilder();
        for (byte b : bytes) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    private void showNotification(String name, String url, String extract) {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        android.app.Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new android.app.Notification.Builder(this, CHANNEL_ID)
                : new android.app.Notification.Builder(this);

        android.app.Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Swatch : changement détecté")
                .setContentText(name + " a changé. Vérifie vite.")
                .setStyle(new android.app.Notification.BigTextStyle()
                        .bigText(name + " a changé.\n\n" + extract + "\n\n" + url))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build();

        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.notify(Math.abs(name.hashCode()), notification);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Alertes Swatch Watcher", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Notifications quand une page Swatch surveillée change.");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
            }
        }
    }

    private void log(String message) {
        String now = new SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(new Date());
        logText.append("[" + now + "] " + message + "\n");
    }

    private void uiLog(String message) { runOnUiThread(() -> log(message)); }
}
