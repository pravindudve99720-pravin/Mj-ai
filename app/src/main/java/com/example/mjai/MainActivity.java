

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
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.ArrayAdapter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private TextView statusText;
    private TextView replyText;
    private Button micButton;
    private EditText symbolInput;
    private Spinner analysisMode;
    private Spinner instrumentType;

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

                // Deep, calm assistant voice. Android TTS engines may expose
                // different voice names; pitch is the reliable cross-engine control.
                tts.setPitch(0.78f);
                tts.setSpeechRate(0.90f);
                try {
                    if (tts.getVoices() != null) {
                        for (android.speech.tts.Voice voice : tts.getVoices()) {
                            String voiceName = voice.getName().toLowerCase(Locale.ROOT);
                            if (voice.getLocale().getLanguage().equals("hi")
                                    && voiceName.contains("male")
                                    && !voiceName.contains("female")) {
                                tts.setVoice(voice);
                                break;
                            }
                        }
                    }
                } catch (Exception ignored) {
                    // Keep the installed Hindi voice if voice enumeration is unavailable.
                }
                ttsReady = true;
                speak("स्वागत है सर। सुरक्षा प्रणालियाँ सक्रिय हैं। सभी सिस्टम आपके आदेश के लिए तैयार हैं।");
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

        Button voiceTestButton = new Button(this);
        voiceTestButton.setText("🔊  TEST JARVIS VOICE");
        voiceTestButton.setOnClickListener(v ->
            speak("स्वागत है सर। सुरक्षा प्रणालियाँ सक्रिय हैं। सभी सिस्टम आपके आदेश के लिए तैयार हैं।"));
        layout.addView(voiceTestButton);

        layout.addView(help);

        TextView marketTitle = new TextView(this);
        marketTitle.setText("SHARE MARKET ANALYSIS");
        marketTitle.setTextSize(20);
        marketTitle.setTextColor(Color.CYAN);
        marketTitle.setTypeface(null, Typeface.BOLD);
        marketTitle.setGravity(Gravity.CENTER);
        marketTitle.setPadding(8, 28, 8, 12);

        symbolInput = new EditText(this);
        symbolInput.setSingleLine(true);
        symbolInput.setText("RELIANCE");
        symbolInput.setHint("Stock symbol (e.g. RELIANCE / AAPL)");
        symbolInput.setTextColor(Color.WHITE);
        symbolInput.setHintTextColor(Color.LTGRAY);
        symbolInput.setPadding(14, 10, 14, 10);

        analysisMode = new Spinner(this);
        String[] modes = {"Intraday Analysis", "Long-term Analysis"};
        ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, modes);
        modeAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item);
        analysisMode.setAdapter(modeAdapter);

        instrumentType = new Spinner(this);
        String[] instruments = {"Equity / Cash", "Futures", "Options Chain"};
        ArrayAdapter<String> instrumentAdapter = new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, instruments);
        instrumentAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item);
        instrumentType.setAdapter(instrumentAdapter);

        Button indiaButton = new Button(this);
        indiaButton.setText("India NSE/BSE Analysis");
        indiaButton.setOnClickListener(v -> openMarketResearch(true));

        Button usaButton = new Button(this);
        usaButton.setText("USA NASDAQ/NYSE Analysis");
        usaButton.setOnClickListener(v -> openMarketResearch(false));

        layout.addView(marketTitle);
        layout.addView(symbolInput);
        layout.addView(analysisMode);
        layout.addView(instrumentType);
        layout.addView(indiaButton);
        layout.addView(usaButton);

        setContentView(layout);
    }

    private void openMarketResearch(boolean india) {
        String symbol = symbolInput.getText().toString().trim();
        if (symbol.isEmpty()) {
            Toast.makeText(this, "Pehle stock symbol likhein", Toast.LENGTH_SHORT).show();
            return;
        }

        symbol = symbol.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9._-]", "");
        if (symbol.isEmpty()) {
            Toast.makeText(this, "Valid stock symbol likhein", Toast.LENGTH_SHORT).show();
            return;
        }

        String exchangeSymbol = india ? "NSE:" + symbol : symbol;
        String mode = analysisMode.getSelectedItemPosition() == 0
            ? "intraday" : "long-term";
        int instrumentPosition = instrumentType.getSelectedItemPosition();
        String instrument = instrumentPosition == 1 ? "futures contract"
            : instrumentPosition == 2 ? "options chain calls puts CE PE strike price expiry open interest volume implied volatility Greeks"
            : "equity shares";
        String query = exchangeSymbol + " " + instrument + " " + mode
            + " analysis price chart fundamentals risks";
        if (india && instrumentPosition == 2) {
            query += " NSE option chain";
        } else if (india && instrumentPosition == 1) {
            query += " NSE stock futures expiry";
        } else if (!india && instrumentPosition == 2) {
            query += " options chain calls puts";
        } else if (!india && instrumentPosition == 1) {
            query += " futures contract expiry";
        }
        try {
            String url = "https://www.google.com/search?q="
                + java.net.URLEncoder.encode(query, "UTF-8");
            Intent browser = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url));
            startActivity(browser);
            String market = india ? "Indian market" : "US market";
            String product = instrumentPosition == 1 ? "Futures"
                : instrumentPosition == 2 ? "Options Chain" : "Equity";
            String message = market + " mein " + symbol + " ka "
                + product + " " + mode + " research khol raha hoon. "
                + "Yeh research link hai; live quotes ya guaranteed trading signal nahi.";
            replyText.setText("Jarvis: " + message);
            speak(message);
        } catch (Exception e) {
            Toast.makeText(this, "Market research open nahi ho paya",
                Toast.LENGTH_SHORT).show();
        }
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

        } else if (text.contains("futures") || text.contains("future") ||
                   text.contains("options") || text.contains("option chain") ||
                   text.contains("f&o") || text.contains("fo")) {
            answer = "Futures aur Options research ke liye neeche symbol likhein, Futures ya Options Chain chunein, phir India ya USA select karein.";

        } else if (text.contains("market") || text.contains("share") ||
                   text.contains("stock") || text.contains("शेयर")) {
            answer = "Share market analysis ke liye neeche symbol likhkar Equity, Futures ya Options Chain chunein aur India ya USA select karein.";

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
            // Keep Hindi as the default voice; use Indian English for clearly
            // English-only responses. Mixed Hinglish remains on the Hindi voice.
            boolean hasDevanagari = message.matches("(?s).*\\p{InDevanagari}.*");
            boolean hasHindiRomanWords = message.toLowerCase(Locale.ROOT).matches(
                "(?s).*(\\b(main|hoon|hai|aap|kya|kaise|namaste|abhi|aaj|kholo|batao)\\b).*");
            Locale voiceLocale = hasDevanagari || hasHindiRomanWords
                ? new Locale("hi", "IN") : new Locale("en", "IN");
            int languageResult = tts.setLanguage(voiceLocale);
            if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(new Locale("hi", "IN"));
            }
            tts.setPitch(0.78f);
            tts.setSpeechRate(0.90f);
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
