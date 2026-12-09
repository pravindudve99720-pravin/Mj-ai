package com.example.mjai;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.Locale;

public class WakeWordService extends Service {
    private static final String CHANNEL_ID = "jarvis_wake_listener";
    public static final String ACTION_STOP = "com.example.mjai.ACTION_STOP_WAKE";
    private static final int NOTIFICATION_ID = 701;

    private SpeechRecognizer recognizer;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean stopping = false;
    private boolean started = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        // Do not start the microphone here. Android calls onCreate before
        // onStartCommand, including when the notification Stop action is tapped.
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            getSharedPreferences("jarvis_settings", MODE_PRIVATE)
                .edit().putBoolean("wake_enabled", false).apply();
            stopping = true;
            handler.removeCallbacksAndMessages(null);
            if (recognizer != null) {
                try { recognizer.cancel(); } catch (Exception ignored) {}
                recognizer.destroy();
                recognizer = null;
            }
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        boolean enabled = getSharedPreferences("jarvis_settings", MODE_PRIVATE)
            .getBoolean("wake_enabled", true);
        if (!enabled) {
            stopping = true;
            handler.removeCallbacksAndMessages(null);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!started) {
            started = true;
            startWakeWordListening();
        }
        return START_NOT_STICKY;
    }

    private void startWakeWordListening() {
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Jarvis wake word active")
            .setContentText("Say “Hey Jarvis” to open the assistant. Microphone is in use.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop Jarvis",
                android.app.PendingIntent.getService(this, 702,
                    new Intent(this, WakeWordService.class).setAction(ACTION_STOP),
                    (Build.VERSION.SDK_INT >= 23 ? android.app.PendingIntent.FLAG_IMMUTABLE : 0)
                        | android.app.PendingIntent.FLAG_UPDATE_CURRENT))
            .build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopForeground(true);
            stopSelf();
            return;
        }

        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onError(int error) { scheduleListening(); }

            @Override public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null) {
                    for (String phrase : matches) {
                        String normalized = phrase.toLowerCase(Locale.ROOT)
                            .replaceAll("[^\\p{L} ]", " ")
                            .replaceAll("\\s+", " ").trim();
                        if (normalized.contains("hey jarvis") || normalized.contains("a jarvis")
                                || normalized.contains("jarvis")
                                || normalized.contains("हे जार्विस")
                                || normalized.contains("ए जार्विस")
                                || normalized.contains("जार्विस")) {
                            wakeMainActivity();
                            return;
                        }
                    }
                }
                scheduleListening();
            }

            @Override public void onPartialResults(Bundle partialResults) {}
            @Override public void onEvent(int eventType, Bundle params) {}
        });
        scheduleListening();
    }

    private void scheduleListening() {
        if (stopping || recognizer == null) return;
        handler.postDelayed(() -> {
            if (stopping || recognizer == null) return;
            try {
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
                intent.putExtra("android.speech.extra.ENABLE_LANGUAGE_DETECTION", true);
                intent.putExtra("android.speech.extra.LANGUAGE_DETECTION_ALLOWED_LANGUAGES",
                    new String[]{"hi-IN", "en-IN"});
                intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
                recognizer.startListening(intent);
            } catch (Exception ignored) {
                scheduleListening();
            }
        }, 900);
    }

    private void wakeMainActivity() {
        stopping = true;
        handler.removeCallbacksAndMessages(null);
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra("jarvis_wake_word", true);
        startActivity(open);
        stopSelf();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                "Jarvis wake word", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    @Override public void onDestroy() {
        stopping = true;
        handler.removeCallbacksAndMessages(null);
        if (recognizer != null) {
            try { recognizer.cancel(); } catch (Exception ignored) {}
            recognizer.destroy();
            recognizer = null;
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
