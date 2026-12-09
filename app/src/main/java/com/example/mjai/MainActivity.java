

package com.example.mjai;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.SharedPreferences;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.net.Uri;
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
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.text.InputType;
import android.view.WindowManager;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.OutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;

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
    private Spinner voiceLanguage;
    private SharedPreferences prefs;

    private SpeechRecognizer speechRecognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("jarvis_settings", MODE_PRIVATE);
        createInterface();
        if (android.os.Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 101);
        }

        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                int languageResult =
                    tts.setLanguage(new Locale("hi", "IN"));

                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US);
                }

                // Jarvis-style deep male delivery; exact timbre depends on the
                // voices installed in the phone's Android TTS engine.
                tts.setPitch(0.66f);
                tts.setSpeechRate(0.86f);
                selectPreferredVoice(new Locale("hi", "IN"));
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
        layout.setGravity(Gravity.CENTER_HORIZONTAL);
        layout.setPadding(16, 18, 16, 24);
        layout.setBackgroundColor(Color.TRANSPARENT);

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
        statusText.setPadding(10, 20, 10, 12);

        replyText = new TextView(this);
        replyText.setText("Namaste! Main Jarvis hoon.");
        replyText.setTextSize(18);
        replyText.setTextColor(Color.WHITE);
        replyText.setGravity(Gravity.CENTER);
        replyText.setPadding(10, 12, 10, 18);

        micButton = new Button(this);
        micButton.setText("🎤  TALK TO JARVIS");
        micButton.setTextSize(18);
        micButton.setOnClickListener(v -> startListening());

        TextView help = new TextView(this);
        help.setText("Try: time batao | date batao | hello | Google kholo");
        help.setTextSize(13);
        help.setTextColor(Color.LTGRAY);
        help.setGravity(Gravity.CENTER);
        help.setPadding(10, 16, 10, 8);

        layout.addView(title);
        layout.addView(subtitle);

        // Compact live dashboard telemetry.
        TextView telemetry = new TextView(this);
        telemetry.setTextColor(0xFF62EAF2);
        telemetry.setTextSize(12);
        telemetry.setGravity(Gravity.CENTER);
        telemetry.setPadding(8, 14, 8, 14);
        Intent battery = registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = battery == null ? -1 : battery.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery == null ? 100 : battery.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
        int percent = level < 0 ? -1 : Math.round(level * 100f / Math.max(1, scale));
        String batteryLabel = percent < 0 ? "Battery: --" : "Battery: " + percent + "%";
        telemetry.setText(new SimpleDateFormat("EEE, dd MMM  •  hh:mm a", Locale.getDefault()).format(new Date())
            + "     |     " + batteryLabel + "     |     SYSTEM ONLINE");
        layout.addView(telemetry);

        Button notesButton = new Button(this);
        notesButton.setText("📝  JARVIS NOTES");
        notesButton.setOnClickListener(v -> {
            EditText note = new EditText(this);
            note.setMinLines(4);
            note.setGravity(Gravity.TOP);
            note.setHint("Apne notes yahan likhein...");
            note.setText(prefs.getString("jarvis_notes", ""));
            new AlertDialog.Builder(this).setTitle("Personal Notes").setView(note)
                .setPositiveButton("Save", (dialog, which) -> {
                    prefs.edit().putString("jarvis_notes", note.getText().toString()).apply();
                    Toast.makeText(this, "Notes saved", Toast.LENGTH_SHORT).show();
                }).setNegativeButton("Cancel", null).show();
        });
        layout.addView(notesButton);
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

        Button wakeButton = new Button(this);
        wakeButton.setText("ENABLE HEY JARVIS (BACKGROUND)");
        wakeButton.setOnClickListener(v -> enableWakeWord());
        layout.addView(wakeButton);

        Button stopWakeButton = new Button(this);
        stopWakeButton.setText("STOP WAKE WORD");
        stopWakeButton.setOnClickListener(v -> {
            stopService(new Intent(this, WakeWordService.class));
            speak("Wake word band kar diya hai.");
        });
        layout.addView(stopWakeButton);

        layout.addView(help);

        TextView controlsTitle = new TextView(this);
        controlsTitle.setText("PHONE CONTROL");
        controlsTitle.setTextSize(20);
        controlsTitle.setTextColor(Color.CYAN);
        controlsTitle.setTypeface(null, Typeface.BOLD);
        controlsTitle.setGravity(Gravity.CENTER);
        controlsTitle.setPadding(8, 22, 8, 10);
        layout.addView(controlsTitle);

        Button aiSetup = new Button(this);
        aiSetup.setText("CONNECT AI BRAIN");
        aiSetup.setOnClickListener(v -> configureAiBackend());
        layout.addView(aiSetup);

        Button aiTest = new Button(this);
        aiTest.setText("TEST AI BRAIN CONNECTION");
        aiTest.setOnClickListener(v -> askAiBrain("Reply in Hindi: Jarvis connection test successful. Say hello briefly."));
        layout.addView(aiTest);

        voiceLanguage = new Spinner(this);
        String[] languages = {"Auto Hindi / English", "Hindi", "English"};
        ArrayAdapter<String> languageAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, languages);
        languageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        voiceLanguage.setAdapter(languageAdapter);
        layout.addView(voiceLanguage);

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

        // Keep the animated HUD fixed behind a vertically scrollable control panel.
        // The previous full-height LinearLayout pushed most controls below the screen.
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(3, 8, 20));
        root.addView(new AnimatedOrbBackground(this), new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.addView(layout, new android.widget.ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        styleHudControls(layout);
        setContentView(root);
    }

    // Replace Android's bright default Material buttons with a consistent dark HUD skin.
    private void styleHudControls(ViewGroup parent) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof Button) {
                Button b = (Button) child;
                b.setTextColor(0xFF65F5FF);
                b.setTextSize(15);
                b.setAllCaps(false);
                b.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
                b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF07313A));
                b.setMinHeight(48);
                b.setPadding(12, 10, 12, 10);
                b.setElevation(2f);
            } else if (child instanceof EditText) {
                EditText e = (EditText) child;
                e.setTextColor(Color.WHITE);
                e.setHintTextColor(0xFF80AAB0);
                e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF27DCEB));
            } else if (child instanceof Spinner) {
                Spinner s = (Spinner) child;
                s.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF27DCEB));
                s.setPopupBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF061820));
            } else if (child instanceof ViewGroup) {
                styleHudControls((ViewGroup) child);
            }
        }
    }

    // Animated Iron-Man-inspired HUD: concentric scanner, segmented arcs and side telemetry.
    private static class AnimatedOrbBackground extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final long started = android.os.SystemClock.uptimeMillis();
        AnimatedOrbBackground(Activity a) { super(a); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }

        private void line(Canvas c, float x1, float y1, float x2, float y2, int color, float sw) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw); p.setColor(color); p.setShader(null);
            c.drawLine(x1,y1,x2,y2,p);
        }
        private void circle(Canvas c,float x,float y,float rad,int color,float sw) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw); p.setColor(color); p.setShader(null);
            c.drawCircle(x,y,rad,p);
        }
        private void label(Canvas c,String s,float x,float y,float size,int color) {
            p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(color); p.setTextSize(size);
            p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD)); c.drawText(s,x,y,p);
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w=getWidth(), h=getHeight(), t=(android.os.SystemClock.uptimeMillis()-started)/1000f;
            c.drawColor(Color.rgb(1,8,15));
            // Subtle technical grid and edge telemetry.
            for(int x=0;x<w;x+=34) line(c,x,0,x,h,0x0928DCEB,0.6f);
            for(int y=0;y<h;y+=34) line(c,0,y,w,y,0x0928DCEB,0.6f);
            float cx=w*.5f, cy=Math.min(h*.34f,w*.53f), base=Math.min(w*.36f,h*.22f);
            float pulse=1f+.035f*(float)Math.sin(t*2.2f), core=base*.43f*pulse;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx,cy,base*1.8f,new int[]{0x4430EFFF,0x1820A9C8,0x00102030},null,Shader.TileMode.CLAMP));
            c.drawCircle(cx,cy,base*1.8f,p); p.setShader(null);
            // Main rotating rings.
            for(int i=0;i<5;i++) circle(c,cx,cy,base*(.58f+i*.19f),i%2==0?0xAA19DCEB:0x5533AFC5,i==2?2.5f:1.2f);
            c.save(); c.rotate(t*22f,cx,cy);
            for(int i=0;i<72;i++) {
                double a=Math.PI*2*i/72; float inner=base*1.34f, outer=inner+(i%3==0?13:5);
                line(c,cx+(float)Math.cos(a)*inner,cy+(float)Math.sin(a)*inner,
                    cx+(float)Math.cos(a)*outer,cy+(float)Math.sin(a)*outer,i%6==0?0xFFFF9B35:0x9935DCEB,i%6==0?2.2f:1f);
            }
            r.set(cx-base*1.15f,cy-base*.35f,cx+base*1.15f,cy+base*.35f);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);p.setColor(0xBB26E8F2);c.drawArc(r,0,260,false,p);
            c.restore();
            c.save(); c.rotate(-t*31f,cx,cy);
            r.set(cx-base*.92f,cy-base*.92f,cx+base*.92f,cy+base*.92f);
            p.setStrokeWidth(2);p.setColor(0xAAFF9D36);c.drawArc(r,35,105,false,p);
            r.set(cx-base*1.48f,cy-base*1.48f,cx+base*1.48f,cy+base*1.48f);
            p.setStrokeWidth(3);p.setColor(0x8836DDEB);c.drawArc(r,190,75,false,p);c.restore();
            // Energy core.
            p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(cx,cy,core,new int[]{0xFFFFFFFF,0xFF9AFBFF,0xFF19BFCF,0x0010A0C0},null,Shader.TileMode.CLAMP));
            c.drawCircle(cx,cy,core,p);p.setShader(null);
            circle(c,cx,cy,core*1.12f,0xFF5CF8FF,3);
            label(c,"J.A.R.V.I.S",cx-base*.34f,cy+base*.06f,Math.max(12,w*.035f),Color.WHITE);
            label(c,"CORE SYSTEM  /  ONLINE",cx-base*.43f,cy+base*1.62f,Math.max(8,w*.021f),0xFF49DDE8);
            // Left and right glass telemetry panels.
            float top=cy+base*2.05f, panelW=w*.29f, panelH=Math.min(h*.19f,150);
            for(int side=0;side<2;side++) {
                float x=side==0?12:w-panelW-12;
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.2f);p.setColor(0x6634DDEB);p.setShader(null);
                r.set(x,top,x+panelW,top+panelH);c.drawRoundRect(r,12,12,p);
                label(c,side==0?"SYSTEM STATUS":"LIVE TELEMETRY",x+9,top+18,Math.max(8,w*.019f),0xFF54EAF2);
                for(int j=0;j<4;j++) {
                    float yy=top+35+j*22;
                    line(c,x+9,yy,x+panelW-9,yy,0x5531C6D6,1);
                    float bw=(float)(.25+.65*(.5+.5*Math.sin(t*1.5+j+side)))*(panelW-25);
                    p.setStyle(Paint.Style.FILL);p.setColor(j==3?0xFFFFA13B:0xFF16C9D8);c.drawRect(x+9,yy+4,x+9+bw,yy+7,p);
                }
            }
            // Corner brackets and small orange status lights.
            for(int i=0;i<4;i++) {
                float x=(i%2==0)?10:w-26, y=(i<2)?18:h-26;
                line(c,x,y,x+16,y,0xAA28DCEB,2);line(c,x,y,x,y+16,0xAA28DCEB,2);
            }
            p.setStyle(Paint.Style.FILL);p.setColor(0xFFFF9B35);
            c.drawCircle(w*.82f,h*.08f,3+(float)Math.sin(t*3)*1.2f,p);
            label(c,"MK - 04  //  STARK INTERFACE",w*.06f,h*.96f,Math.max(9,w*.022f),0x8872DDE5);
            postInvalidateDelayed(40);
        }
    }

    private void openMarketResearch(boolean india) {
        String symbol = symbolInput.getText().toString().trim().toUpperCase(Locale.ROOT)
            .replaceAll("[^A-Z0-9._-]", "");
        if (symbol.isEmpty()) {
            Toast.makeText(this, "Pehle stock symbol likhein", Toast.LENGTH_SHORT).show();
            return;
        }
        String endpoint = prefs.getString("ai_endpoint", "");
        String token = prefs.getString("ai_app_token", "");
        if (endpoint.isEmpty() || token.isEmpty()) {
            speak("Market data ke liye pehle Connect AI Brain mein backend URL aur app token save karein.");
            return;
        }
        int product = instrumentType.getSelectedItemPosition();
        String exchange = india ? "india" : "us";
        String path = product == 2 ? "/market/options" : "/market/quote";
        String querySymbol = symbol;
        String url = endpoint.replaceAll("/chat$", "") + path + "?symbol="
            + Uri.encode(querySymbol) + "&exchange=" + exchange;
        statusText.setText("Market data load ho raha hai...");
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(25000);
                connection.setRequestProperty("X-Jarvis-Token", token);
                int code = connection.getResponseCode();
                java.io.InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                        stream, java.nio.charset.StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) body.append(line);
                }
                if (code < 200 || code >= 300) {
                    JSONObject error = new JSONObject(body.toString());
                    throw new Exception(error.optString("detail", "Market API HTTP " + code));
                }
                JSONObject data = new JSONObject(body.toString());
                String result;
                if (product == 2) {
                    result = "OPTIONS CHAIN " + data.optString("symbol") + "\nExpiry: "
                        + data.optString("expiry") + "\nCalls: "
                        + data.optJSONArray("calls").length() + " | Puts: "
                        + data.optJSONArray("puts").length()
                        + "\n\n" + data.optJSONArray("calls").toString()
                        + "\n\nPUTS\n" + data.optJSONArray("puts").toString()
                        + "\n\n" + data.optString("delay_notice");
                } else {
                    double price = data.optDouble("price", Double.NaN);
                    double change = data.optDouble("change", Double.NaN);
                    double pct = data.optDouble("change_percent", Double.NaN);
                    result = data.optString("symbol") + " price: "
                        + (Double.isNaN(price) ? "N/A" : String.format(Locale.US, "%.2f", price))
                        + " " + data.optString("currency", "")
                        + "\nChange: " + (Double.isNaN(change) ? "N/A" : String.format(Locale.US, "%.2f (%.2f%%)", change, pct))
                        + "\nDay high: " + data.optString("day_high")
                        + " | Low: " + data.optString("day_low")
                        + "\n" + data.optString("delay_notice");
                    if (product == 1) result += "\nNote: This is the underlying share quote, not a live futures contract quote.";
                    result += "\n\nJarvis AI se analysis ke liye poochhein: " + symbol
                        + " ka " + (analysisMode.getSelectedItemPosition() == 0 ? "intraday" : "long-term")
                        + " analysis karo. Quote: " + data.toString();
                }
                final String display = result;
                runOnUiThread(() -> {
                    replyText.setText(display);
                    statusText.setText("Market data loaded");
                    speak(product == 2 ? "Options chain load ho gayi hai. AI analysis kar raha hoon." : "Market quote load ho gaya hai. AI analysis kar raha hoon.");
                    String analysisPrompt = "Analyze " + symbol + " for "
                        + (india ? "Indian market " : "US market ")
                        + (product == 2 ? "options chain " : product == 1 ? "futures context " : "equity ")
                        + (analysisMode.getSelectedItemPosition() == 0 ? "intraday" : "long-term")
                        + ". Use ONLY this retrieved data and state its timestamp/delay limits. "
                        + "Explain trend, key levels only if supported, risks, and what data is missing. "
                        + "Do not invent prices or give guaranteed buy/sell calls. Data: " + body.toString();
                    askAiBrain(analysisPrompt);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    String msg = "Market data nahi mila: " + e.getMessage();
                    replyText.setText("Jarvis: " + msg);
                    statusText.setText("Market data error");
                    speak(msg);
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private void enableWakeWord() {
        if (android.os.Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 101);
            Toast.makeText(this, "Microphone permission allow karke phir enable karein.", Toast.LENGTH_LONG).show();
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 102);
        }
        Intent service = new Intent(this, WakeWordService.class);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            startForegroundService(service);
        } else {
            startService(service);
        }
        speak("Hey Jarvis wake word active kar diya. Background microphone notification dikhega.");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra("jarvis_wake_word", false)) {
            startListening();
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
        int langChoice = voiceLanguage == null ? 0 : voiceLanguage.getSelectedItemPosition();
        if (langChoice == 1) {
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
        } else if (langChoice == 2) {
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN");
        } else {
            // Language detection is supported only by some recognition services.
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "");
            intent.putExtra("android.speech.extra.ENABLE_LANGUAGE_DETECTION", true);
            intent.putExtra("android.speech.extra.LANGUAGE_DETECTION_ALLOWED_LANGUAGES",
                new String[]{"hi-IN", "en-IN"});
        }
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

        } else if (handlePhoneCommand(command)) {
            return;
        } else {
            askAiBrain(command);
            return;
        }

        replyText.setText("Jarvis: " + answer);
        speak(answer);
    }


    private void configureAiBackend() {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(32, 8, 32, 8);
        EditText endpoint = new EditText(this);
        endpoint.setSingleLine(true);
        endpoint.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        endpoint.setHint("https://jarvis-ai-backend-h31c.onrender.com/chat");
        endpoint.setText(prefs.getString("ai_endpoint", "https://jarvis-ai-backend-h31c.onrender.com/chat"));
        EditText appToken = new EditText(this);
        appToken.setSingleLine(true);
        appToken.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        appToken.setHint("Jarvis app access token");
        appToken.setText(prefs.getString("ai_app_token", ""));
        fields.addView(endpoint);
        fields.addView(appToken);
        new AlertDialog.Builder(this)
            .setTitle("Connect secure AI brain")
            .setMessage("Backend HTTPS URL aur private app token enter karein. OpenAI API key sirf server par rahegi.")
            .setView(fields)
            .setPositiveButton("Save", (d, w) -> {
                String value = endpoint.getText().toString().trim();
                String token = appToken.getText().toString().trim();
                if (!value.isEmpty() && value.startsWith("https://") && !token.isEmpty()) {
                    prefs.edit().putString("ai_endpoint", value)
                        .putString("ai_app_token", token).apply();
                    speak("AI backend settings save ho gayi hain.");
                } else {
                    Toast.makeText(this, "HTTPS URL aur app token dono enter karein", Toast.LENGTH_LONG).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void askAiBrain(String question) {
        // Use the deployed HTTPS backend by default; users only need to save their private app token.
        String endpoint = prefs.getString("ai_endpoint", "https://jarvis-ai-backend-h31c.onrender.com/chat");
        if (endpoint == null || endpoint.trim().isEmpty()) {
            endpoint = "https://jarvis-ai-backend-h31c.onrender.com/chat";
        }
        final String endpointUrl = endpoint;
        statusText.setText("AI soch raha hai...");
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(endpointUrl).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                String appToken = prefs.getString("ai_app_token", "");
                if (!appToken.isEmpty()) connection.setRequestProperty("X-Jarvis-Token", appToken);
                JSONObject payload = new JSONObject();
                payload.put("message", question);
                payload.put("language", "hi-en");
                try (OutputStream os = connection.getOutputStream()) {
                    os.write(payload.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                int code = connection.getResponseCode();
                java.io.InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder response = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) response.append(line);
                }
                if (code < 200 || code >= 300) {
                    String detail = "HTTP " + code;
                    try {
                        JSONObject errorJson = new JSONObject(response.toString());
                        detail = errorJson.optString("detail", detail);
                    } catch (Exception ignored) {}
                    throw new Exception(detail);
                }
                JSONObject json = new JSONObject(response.toString());
                String reply = json.optString("reply", "").trim();
                if (reply.isEmpty()) throw new Exception("Backend response mein reply field nahi hai");
                runOnUiThread(() -> {
                    replyText.setText("Jarvis: " + reply);
                    statusText.setText("Jarvis ready hai");
                    speak(reply);
                });
            } catch (Exception e) {
                String reason = e.getMessage() == null ? "Unknown error" : e.getMessage();
                runOnUiThread(() -> {
                    String msg = "AI connection failed: " + reason;
                    replyText.setText("Jarvis: " + msg);
                    statusText.setText("AI connection error");
                    speak(msg);
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private boolean handlePhoneCommand(String command) {
        String c = command.toLowerCase(Locale.ROOT);
        try {
            if (c.contains("call ") || c.contains("phone karo") || c.contains("dial ")) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\+?\\d[\\d \\-]{5,})").matcher(command);
                if (!m.find()) {
                    speak("Call karne ke liye number boliye. Main dialer kholunga; call aap confirm karenge.");
                    return true;
                }
                String number = m.group(1).replaceAll("[^+0-9]", "");
                Intent dial = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)));
                startActivity(dial);
                speak("Dialer khol diya hai. Call aap confirm karein.");
                return true;
            }
            if (c.contains("sms") || c.contains("message bhejo") || c.contains("text message")) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\+?\\d[\\d \\-]{5,})").matcher(command);
                String number = m.find() ? m.group(1).replaceAll("[^+0-9]", "") : "";
                Intent sms = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)));
                startActivity(sms);
                speak("SMS composer khol diya hai. Message check karke aap send karein.");
                return true;
            }
            String[][] apps = {
                {"youtube", "com.google.android.youtube"}, {"whatsapp", "com.whatsapp"},
                {"chrome", "com.android.chrome"}, {"camera", "com.android.camera2"},
                {"maps", "com.google.android.apps.maps"}, {"settings", "com.android.settings"},
                {"instagram", "com.instagram.android"}, {"gmail", "com.google.android.gm"},
                {"google", "com.google.android.googlequicksearchbox"}
            };
            for (String[] app : apps) {
                if (c.contains(app[0]) && (c.contains("open") || c.contains("kholo") || c.contains("chalao"))) {
                    Intent launch = getPackageManager().getLaunchIntentForPackage(app[1]);
                    if (launch == null) {
                        speak(app[0] + " app phone mein install nahi hai.");
                    } else {
                        startActivity(launch);
                        speak(app[0] + " khol raha hoon.");
                    }
                    return true;
                }
            }
        } catch (ActivityNotFoundException e) {
            speak("Yeh app ya action phone par available nahi hai.");
            return true;
        } catch (Exception e) {
            speak("Phone command complete nahi ho paya.");
            return true;
        }
        return false;
    }

    private void selectPreferredVoice(Locale targetLocale) {
        if (tts == null || targetLocale == null) return;
        try {
            java.util.Set<android.speech.tts.Voice> voices = tts.getVoices();
            if (voices == null) return;
            android.speech.tts.Voice best = null;
            int bestScore = Integer.MIN_VALUE;
            for (android.speech.tts.Voice voice : voices) {
                Locale candidateLocale = voice.getLocale();
                if (candidateLocale == null ||
                        !candidateLocale.getLanguage().equals(targetLocale.getLanguage())) {
                    continue;
                }
                String name = voice.getName().toLowerCase(Locale.ROOT);
                int score = 0;
                if (candidateLocale.equals(targetLocale)) score += 20;
                if (name.contains("male") && !name.contains("female")) score += 100;
                if (name.contains("natural") || name.contains("neural")) score += 5;
                if (voice.isNetworkConnectionRequired()) score -= 2;
                if (score > bestScore) {
                    bestScore = score;
                    best = voice;
                }
            }
            if (best != null) tts.setVoice(best);
        } catch (Exception ignored) {
            // Fall back to the Android engine's default voice for this locale.
        }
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
            selectPreferredVoice(voiceLocale);
            tts.setPitch(0.66f);
            tts.setSpeechRate(0.86f);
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
