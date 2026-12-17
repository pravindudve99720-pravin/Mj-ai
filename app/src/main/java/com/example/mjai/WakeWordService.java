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
    private static final String ACTION_WAKE_DETECTED = "com.example.mjai.ACTION_WAKE_DETECTED";
    public static final String ACTION_STOP = "com.example.mjai.ACTION_STOP_WAKE";
    private static final int NOTIFICATION_ID = 701;

    private SpeechRecognizer recognizer;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean stopping = false;
    private boolean started = false;
    private boolean cycleScheduled = false;
    private int retryDelayMs = 1000;
    private String lastMicState = "Starting microphone";

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            getSharedPreferences("jarvis_settings", MODE_PRIVATE).edit()
                .putBoolean("wake_enabled", false).apply();
            stopListeningAndSelf();
            return START_NOT_STICKY;
        }

        boolean enabled = getSharedPreferences("jarvis_settings", MODE_PRIVATE)
            .getBoolean("wake_enabled", true);
        if (!enabled) {
            stopListeningAndSelf();
            return START_NOT_STICKY;
        }

        if (!started) {
            started = true;
            startWakeWordListening();
        }
        return START_NOT_STICKY;
    }

    private void startWakeWordListening() {
        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Jarvis wake word active")
            .setContentText("Listening for Hey Jarvis. Microphone is in use.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setContentIntent(android.app.PendingIntent.getActivity(this, 703,
                new Intent(this, MainActivity.class).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                (Build.VERSION.SDK_INT >= 23 ? android.app.PendingIntent.FLAG_IMMUTABLE : 0)
                    | android.app.PendingIntent.FLAG_UPDATE_CURRENT))
            .addAction(android.R.drawable.ic_media_pause, "Stop Jarvis",
                android.app.PendingIntent.getService(this, 702,
                    new Intent(this, WakeWordService.class).setAction(ACTION_STOP),
                    (Build.VERSION.SDK_INT >= 23 ? android.app.PendingIntent.FLAG_IMMUTABLE : 0)
                        | android.app.PendingIntent.FLAG_UPDATE_CURRENT));
        Notification notification = builder.build();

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
        scheduleListening(300);
    }

    private void createRecognizer() {
        if (stopping || !SpeechRecognizer.isRecognitionAvailable(this)) return;
        destroyRecognizer();
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                retryDelayMs = 1000;
                lastMicState = "Mic active — say Hey Jarvis";
                updateWakeNotification(lastMicState);
            }
            @Override public void onBeginningOfSpeech() {
                lastMicState = "Voice detected — listening";
                updateWakeNotification(lastMicState);
            }
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onError(int error) {
                lastMicState = "Speech service error " + error + " — retrying";
                updateWakeNotification(lastMicState);
                scheduleFreshSession();
            }
            @Override public void onResults(Bundle results) {
                if (containsWakeWord(results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION))) {
                    wakeMainActivity();
                } else {
                    scheduleFreshSession();
                }
            }
            @Override public void onPartialResults(Bundle results) {
                if (containsWakeWord(results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION))) {
                    wakeMainActivity();
                }
            }
            @Override public void onEvent(int eventType, Bundle params) {}
        });
    }

    private boolean containsWakeWord(ArrayList<String> matches) {
        if (matches == null) return false;
        for (String phrase : matches) {
            String normalized = phrase.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L} ]", " ")
                .replaceAll("\\s+", " ").trim();
            if (normalized.contains("hey jarvis") || normalized.contains("jarvis")
                    || normalized.contains("हे जार्विस") || normalized.contains("ए जार्विस")
                    || normalized.contains("जार्विस")) return true;
        }
        return false;
    }

    private void scheduleFreshSession() {
        if (stopping) return;
        destroyRecognizer();
        int delay = retryDelayMs;
        retryDelayMs = Math.min(retryDelayMs * 2, 8000);
        scheduleListening(delay);
    }

    private void scheduleListening(int delayMs) {
        if (stopping || cycleScheduled) return;
        cycleScheduled = true;
        handler.postDelayed(() -> {
            cycleScheduled = false;
            if (stopping) return;
            try {
                createRecognizer();
                if (recognizer == null) return;
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
                intent.putExtra("android.speech.extra.ENABLE_LANGUAGE_DETECTION", true);
                intent.putExtra("android.speech.extra.LANGUAGE_DETECTION_ALLOWED_LANGUAGES",
                    new String[]{"hi-IN", "en-IN"});
                intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
                intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800);
                intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200);
                recognizer.startListening(intent);
            } catch (Exception e) {
                scheduleFreshSession();
            }
        }, delayMs);
    }

    private void updateWakeNotification(String state) {
        if (stopping) return;
        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Jarvis wake word active")
            .setContentText(state)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIFICATION_ID, builder.build());
    }

    private void wakeMainActivity() {
        if (stopping) return;
        // Android 10+ blocks most background Activity launches. Do not silently
        // stop the listener after detection: surface a notification the user can tap.
        stopping = true;
        handler.removeCallbacksAndMessages(null);
        destroyRecognizer();
        // If Jarvis is already on screen, hand off directly to its command mic.
        // Otherwise Android will show the notification and the user can tap it.
        Intent detected = new Intent(ACTION_WAKE_DETECTED);
        detected.setPackage(getPackageName());
        sendBroadcast(detected);
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra("jarvis_wake_word", true);
        android.app.PendingIntent talk = android.app.PendingIntent.getActivity(this, 704,
            open, (Build.VERSION.SDK_INT >= 23 ? android.app.PendingIntent.FLAG_IMMUTABLE : 0)
                | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Jarvis ne aapki awaaz suni")
            .setContentText("Baat karne ke liye tap karein")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(talk)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(Notification.PRIORITY_HIGH);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIFICATION_ID + 1, builder.build());
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try { recognizer.cancel(); } catch (Exception ignored) {}
            try { recognizer.destroy(); } catch (Exception ignored) {}
            recognizer = null;
        }
    }

    private void stopListeningAndSelf() {
        stopping = true;
        handler.removeCallbacksAndMessages(null);
        destroyRecognizer();
        stopForeground(true);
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
        destroyRecognizer();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
