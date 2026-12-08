

package com.example.mjai;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.tts.TextToSpeech;
import android.widget.Button;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.view.Gravity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private TextView statusText;
    private TextView replyText;
    private Button micButton;

    private SpeechRecognizer speechRecognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        createInterface();

        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                int languageResult =
                    tts.setLanguage(new Locale("hi", "IN"));

                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US);
                }

                ttsReady = true;
                speak("Namaste! Main Jarvis hoon. Aapki kya madad kar sakta hoon?");
            }
        });

        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override
                public void onReadyForSpeech(Bundle params) {
                    statusText.setText("Sun raha hoon...");
                }

                @Override
                public void onBeginningOfSpeech() {
                    statusText.setText("Aap boliye...");
                }

                @Override
                public void onRmsChanged(float rmsdB) {}

                @Override
                public void onBufferReceived(byte[] buffer) {}

                @Override
                public void onEndOfSpeech() {
                    statusText.setText("Samajh raha hoon...");
                }

                @Override
                public void onError(int error) {
                    statusText.setText("Dobara try karein");
                    Toast.makeText(MainActivity.this,
                        "Awaaz samajh nahi aayi. Phir try karein.",
                        Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> matches =
                        results.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION);

                    if (matches != null && !matches.isEmpty()) {
                        String command = matches.get(0);
                        replyText.setText("Aap: " + command);
                        processCommand(command);
                    }

                    statusText.setText("Jarvis ready hai");
                }

                @Override
                public void onPartialResults(Bundle partialResults) {}

                @Override
                public void onEvent(int eventType, Bundle params) {}
            });
        } else {
            statusText.setText("Speech recognition available nahi hai");
        }
    }

    private void createInterface() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(28, 35, 28, 35);
        layout.setBackgroundColor(Color.rgb(10, 18, 35));

        TextView title = new TextView(this);
        title.setText("M J - A I");
        title.setTextSize(34);
        title.setTextColor(Color.CYAN);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);

        TextView subtitle = new TextView(this);
        subtitle.setText("YOUR PERSONAL AI ASSISTANT");
        subtitle.setTextSize(13);
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);

        statusText = new TextView(this);
        statusText.setText("Jarvis ready hai");
        statusText.setTextSize(18);
        statusText.setTextColor(Color.GREEN);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(10, 45, 10, 25);

        replyText = new TextView(this);
        replyText.setText("Namaste! Main Jarvis hoon.");
        replyText.setTextSize(18);
        replyText.setTextColor(Color.WHITE);
        replyText.setGravity(Gravity.CENTER);
        replyText.setPadding(10, 25, 10, 35);

        micButton = new Button(this);
        micButton.setText("🎤  TALK TO JARVIS");
        micButton.setTextSize(18);
        micButton.setOnClickListener(v -> startListening());

        TextView help = new TextView(this);
        help.setText("Try: time batao | date batao | hello | Google kholo");
        help.setTextSize(13);
        help.setTextColor(Color.LTGRAY);
        help.setGravity(Gravity.CENTER);
        help.setPadding(10, 35, 10, 10);

        layout.addView(title);
        layout.addView(subtitle);
        layout.addView(statusText);
        layout.addView(replyText);

        layout.addView(micButton,
            new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        layout.addView(help);

        setContentView(layout);
    }

    private void startListening() {
        if (speechRecognizer == null) {
            Toast.makeText(this, "Speech recognition available nahi hai",
                Toast.LENGTH_LONG).show();
            return;
        }

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,
            "hi-IN");
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
            "hi-IN");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT,
            "Jarvis ko command dein");

        try {
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            statusText.setText("Mic start nahi ho paya");
        }
    }

    private void processCommand(String command) {
        String text = command.toLowerCase(Locale.ROOT);
        String answer;

        if (text.contains("time") || text.contains("समय") ||
            text.contains("kitne baje")) {
            answer = "Abhi samay hai " +
                new SimpleDateFormat("hh:mm a",
                    Locale.getDefault()).format(new Date());

        } else if (text.contains("date") || text.contains("tarikh") ||
                   text.contains("तारीख")) {
            answer = "Aaj ki date hai " +
                new SimpleDateFormat("dd MMMM yyyy",
                    Locale.getDefault()).format(new Date());

        } else if (text.contains("hello") || text.contains("नमस्ते") ||
                   text.contains("namaste") || text.contains("hi")) {
            answer = "Namaste! Aap kaise hain? Main aapki madad ke liye taiyar hoon.";

        } else if (text.contains("google")) {
            answer = "Google khol raha hoon.";
            speak(answer);
            try {
                Intent search = new Intent(Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://www.google.com"));
                startActivity(search);
            } catch (Exception e) {
                Toast.makeText(this, "Google nahi khul paya",
                    Toast.LENGTH_SHORT).show();
            }
            return;

        } else if (text.contains("your name") ||
                   text.contains("tumhara naam")) {
            answer = "Mera naam Jarvis hai. Main M J AI assistant hoon.";

        } else if (text.contains("who are you") ||
                   text.contains("kaun ho")) {
            answer = "Main Jarvis hoon, aapka personal voice assistant.";

        } else {
            answer = "Maine suna: " + command +
                ". Is command ke liye mujhe abhi aur features chahiye.";
        }

        replyText.setText("Jarvis: " + answer);
        speak(answer);
    }

    private void speak(String message) {
        if (ttsReady && tts != null) {
            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply");
        }
    }

    @Override
    protected void onDestroy() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }

        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }

        super.onDestroy();
    }
}
