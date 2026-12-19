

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
    private static final String PREF_WAKE_ENABLED = "wake_enabled";
    private static final String ACTION_WAKE_DETECTED = "com.example.mjai.ACTION_WAKE_DETECTED";
    private boolean wakeReceiverRegistered = false;
    private final android.content.BroadcastReceiver wakeDetectedReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context context, Intent intent) {
            if (isFinishing() || isDestroyed()) return;
            statusText.setText("JI SIR • SUN RAHA HOON");
            speakWakeAcknowledgement();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("jarvis_settings", MODE_PRIVATE);
        createInterface();
        if (android.os.Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 101);
        } else {
            ensureWakeWordRunning();
        }

        // Prefer Google's Android TTS engine for its higher-quality natural Hindi voice.
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                int languageResult =
                    tts.setLanguage(new Locale("hi", "IN"));

                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US);
                }

                // Natural pitch and slightly slower pacing improve speech intelligibility.
                // Actual voice quality depends on the installed Android TTS engine.
                tts.setPitch(1.0f);
                tts.setSpeechRate(0.92f);
                selectPreferredVoice(new Locale("hi", "IN"));
                tts.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {}
                    @Override public void onError(String utteranceId) {
                        runOnUiThread(() -> restartWakeWordAfterDelay(1200));
                    }
                    @Override public void onDone(String utteranceId) {
                        runOnUiThread(() -> {
                            if ("jarvis_ack".equals(utteranceId)) {
                                startListening();
                            } else if ("jarvis_reply".equals(utteranceId)
                                    || "jarvis_welcome".equals(utteranceId)) {
                                restartWakeWordAfterDelay(1200);
                            }
                        });
                    }
                });
                ttsReady = true;
                if (getIntent() != null && getIntent().getBooleanExtra("jarvis_wake_word", false)) {
                    speakWakeAcknowledgement();
                } else {
                    tts.speak("स्वागत है सर। जार्विस सिस्टम तैयार है।", TextToSpeech.QUEUE_FLUSH, null, "jarvis_welcome");
                }
            } else {
                statusText.setText("Google voice engine start nahi hua • Phone ka default TTS use karein");
            }
        }, "com.google.android.tts");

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
                    statusText.setText("Mic error " + error + " • Wake word ready");
                    restartWakeWordAfterDelay(1200);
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

                    if (matches == null || matches.isEmpty()) {
                        statusText.setText("Kuch sunai nahi diya • Wake word ready");
                        restartWakeWordAfterDelay(1200);
                    }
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
        getWindow().setStatusBarColor(Color.rgb(1, 8, 15));
        getWindow().setNavigationBarColor(Color.rgb(1, 8, 15));
        getWindow().getDecorView().setSystemUiVisibility(0);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(22, 22, 22, 18);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        TextView brand = new TextView(this);
        brand.setText("J.A.R.V.I.S");
        brand.setTextColor(0xFFB8F9FF);
        brand.setTextSize(23);
        brand.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        header.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView badge = new TextView(this);
        badge.setText("MK-IV  •  PERSONAL AI");
        badge.setTextColor(0xFFFFB45C);
        badge.setTextSize(10);
        badge.setLetterSpacing(0.12f);
        header.addView(badge);
        layout.addView(header);

        TextView line = new TextView(this);
        line.setText("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        line.setTextColor(0x5536DCEB);
        line.setTextSize(10);
        layout.addView(line);

        TextView section = new TextView(this);
        section.setText("STARK INDUSTRIES  /  NEURAL INTERFACE");
        section.setTextColor(0xFF5BDDE8);
        section.setTextSize(10);
        section.setLetterSpacing(0.16f);
        section.setGravity(Gravity.CENTER);
        section.setPadding(0, 13, 0, 0);
        layout.addView(section);

        Button aiSettingsButton = new Button(this);
        aiSettingsButton.setText("CONNECT AI BRAIN  •  SECURE SETTINGS");
        aiSettingsButton.setOnClickListener(v -> configureAiBackend());
        layout.addView(aiSettingsButton, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View topSpace = new View(this);
        layout.addView(topSpace, new LinearLayout.LayoutParams(1, 0, 0.55f));

        TextView coreCaption = new TextView(this);
        coreCaption.setText("ARC REACTOR");
        coreCaption.setTextColor(0xFFFFB45C);
        coreCaption.setTextSize(11);
        coreCaption.setLetterSpacing(0.28f);
        coreCaption.setGravity(Gravity.CENTER);
        layout.addView(coreCaption);

        statusText = new TextView(this);
        statusText.setText("INITIALIZING VOICE SYSTEM");
        statusText.setTextSize(15);
        statusText.setTextColor(0xFF75F5FC);
        statusText.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        statusText.setLetterSpacing(0.08f);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(8, 12, 8, 12);
        layout.addView(statusText);

        TextView hint = new TextView(this);
        hint.setText("SAY  “HEY JARVIS”  TO ACTIVATE");
        hint.setTextSize(10);
        hint.setTextColor(0xFF9CBFC5);
        hint.setLetterSpacing(0.12f);
        hint.setGravity(Gravity.CENTER);
        layout.addView(hint);

        micButton = new Button(this);
        micButton.setText("TAP TO SPEAK • MANUAL MIC TEST");
        micButton.setOnClickListener(v -> {
            if (android.os.Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 101);
            } else {
                statusText.setText("MIC TEST STARTING...");
                startListening();
            }
        });
        layout.addView(micButton, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View middleSpace = new View(this);
        layout.addView(middleSpace, new LinearLayout.LayoutParams(1, 0, 0.35f));

        LinearLayout infoPanel = new LinearLayout(this);
        infoPanel.setOrientation(LinearLayout.VERTICAL);
        infoPanel.setPadding(16, 14, 16, 14);
        android.graphics.drawable.GradientDrawable panelBg = new android.graphics.drawable.GradientDrawable();
        panelBg.setColor(0xCC061722);
        panelBg.setCornerRadius(18);
        panelBg.setStroke(1, 0x8832BFCF);
        infoPanel.setBackground(panelBg);

        TextView panelTitle = new TextView(this);
        panelTitle.setText("LIVE TRANSMISSION  /  LAST RESPONSE");
        panelTitle.setTextColor(0xFFFFB45C);
        panelTitle.setTextSize(10);
        panelTitle.setLetterSpacing(0.1f);
        infoPanel.addView(panelTitle);

        replyText = new TextView(this);
        replyText.setText("Systems standing by, sir.\nYour voice interface is ready.");
        replyText.setTextSize(15);
        replyText.setTextColor(0xFFE4FBFF);
        replyText.setGravity(Gravity.CENTER_VERTICAL);
        replyText.setMinHeight(62);
        replyText.setPadding(0, 10, 0, 4);
        infoPanel.addView(replyText);
        layout.addView(infoPanel, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout telemetry = new LinearLayout(this);
        telemetry.setOrientation(LinearLayout.HORIZONTAL);
        telemetry.setPadding(2, 16, 2, 4);
        String[] labels = {"VOICE LINK", "AI CORE", "SECURE CLOUD"};
        String[] values = {"STANDBY", "ONLINE", "CONNECTED"};
        for (int i = 0; i < labels.length; i++) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);            TextView l = new TextView(this);
            l.setText(labels[i]);
            l.setTextColor(0xFF75AEB7);
            l.setTextSize(8);
            l.setGravity(Gravity.CENTER);
            TextView v = new TextView(this);
            v.setText(values[i]);
            v.setTextColor(i == 1 ? 0xFF62EAF2 : 0xFFFFB45C);
            v.setTextSize(10);
            v.setTypeface(null, Typeface.BOLD);
            v.setGravity(Gravity.CENTER);
            cell.addView(l);
            cell.addView(v);
            telemetry.addView(cell, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        layout.addView(telemetry);

        TextView footer = new TextView(this);
        footer.setText("MJ AI  •  VOICE CONTROL SYSTEM  •  V 2.0");
        footer.setTextColor(0x6686DDE5);
        footer.setTextSize(9);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, 12, 0, 0);
        layout.addView(footer);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(1, 8, 15));
        root.addView(new AnimatedOrbBackground(this), new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(layout, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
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

    private void ensureWakeWordRunning() {
        prefs.edit().putBoolean(PREF_WAKE_ENABLED, true).apply();
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 102);
        }
        Intent service = new Intent(this, WakeWordService.class);
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service);
        else startService(service);
        statusText.setText("ALWAYS LISTENING • SAY HEY JARVIS");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101 && grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            ensureWakeWordRunning();
        } else if (requestCode == 101) {
            statusText.setText("Microphone permission denied");
        } else if (requestCode == 102) {
            // Notification permission is recommended; the foreground service still
            // requires its persistent system notification on supported Android versions.
            Intent service = new Intent(this, WakeWordService.class);
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service);
            else startService(service);
        }
    }

    private void enableWakeWord() {
        prefs.edit().putBoolean(PREF_WAKE_ENABLED, true).apply();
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
            stopService(new Intent(this, WakeWordService.class));
            statusText.setText("Ji, sir. Aap boliye...");
            speakWakeAcknowledgement();
        }
    }
    private void speakWakeAcknowledgement() {
        if (ttsReady && tts != null) {
            tts.speak("Yes, sir.", TextToSpeech.QUEUE_FLUSH, null, "jarvis_ack");
        } else {
            startListening();
        }
    }

    private static final int REQUEST_VOICE_COMMAND = 4102;

    private void startListening() {
        // Release the background wake-word recognizer before opening the command
        // recognizer. Android stops a Service asynchronously, so give the mic
        // a short hand-off window instead of starting two recognizers together.
        statusText.setText("MIC STARTING • EK SECOND...");
        stopService(new Intent(this, WakeWordService.class));

        new android.os.Handler(getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (android.os.Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 101);
                return;
            }
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                statusText.setText("Phone speech service unavailable");
                replyText.setText("Jarvis: Phone mein Google speech recognition service available nahi hai. Google app update/check karein.");
                restartWakeWordAfterDelay(1800);
                return;
            }
            try {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
                    speechRecognizer.setRecognitionListener(new RecognitionListener() {
                        @Override public void onReadyForSpeech(Bundle params) {
                            statusText.setText("SUN RAHA HOON • BOLEIN");
                        }
                        @Override public void onBeginningOfSpeech() {
                            statusText.setText("AAWAAZ MIL GAYI • SUN RAHA HOON");
                        }
                        @Override public void onRmsChanged(float rmsdB) {}
                        @Override public void onBufferReceived(byte[] buffer) {}
                        @Override public void onEndOfSpeech() {
                            statusText.setText("BAAT SAMAJH RAHA HOON...");
                        }
                        @Override public void onError(int error) {
                            statusText.setText("MIC ERROR " + error + " • DOBARA TRY KAREIN");
                            replyText.setText("Jarvis: Awaaz receive nahi hui. Internet, microphone permission aur Google app speech service check karein.");
                            restartWakeWordAfterDelay(1500);
                        }
                        @Override public void onResults(Bundle results) {
                            ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                            if (matches != null && !matches.isEmpty()) {
                                String command = matches.get(0);
                                replyText.setText("Aap: " + command);
                                processCommand(command);
                            } else {
                                statusText.setText("AAWAAZ SAMAJH NAHI AAYI");
                                restartWakeWordAfterDelay(1200);
                            }
                        }
                        @Override public void onPartialResults(Bundle partialResults) {}
                        @Override public void onEvent(int eventType, Bundle params) {}
                    });
                }
                int langChoice = voiceLanguage == null ? 0 : voiceLanguage.getSelectedItemPosition();
                String language = langChoice == 2 ? "en-IN" : "hi-IN";
                Intent listenIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                listenIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                listenIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
                listenIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language);
                listenIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                listenIntent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
                // Give the user time to finish a full sentence before Google STT closes the mic.
                listenIntent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3500);
                listenIntent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500);
                listenIntent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000);
                speechRecognizer.startListening(listenIntent);
                statusText.setText("SUN RAHA HOON • BOLEIN");
            } catch (Exception e) {
                statusText.setText("MIC START ERROR: " + e.getClass().getSimpleName());
                replyText.setText("Jarvis: Microphone start nahi hua. Phone restart karke Google speech service check karein.");
                restartWakeWordAfterDelay(1800);
            }
        }, 900);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_VOICE_COMMAND) return;

        if (resultCode == RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
                String command = matches.get(0);
                replyText.setText("Aap: " + command);
                statusText.setText("COMMAND RECEIVED");
                processCommand(command);
                return;
            }
        }
        statusText.setText("Awaaz nahi mili • dobara mic dabayein");
        restartWakeWordAfterDelay(1200);
    }

    private void restartWakeWordAfterDelay(long delayMs) {
        new android.os.Handler(getMainLooper()).postDelayed(() -> {
            if (prefs != null && !prefs.getBoolean(PREF_WAKE_ENABLED, true)) return;
            if (isFinishing() || isDestroyed()) return;
            if (android.os.Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            Intent service = new Intent(this, WakeWordService.class);
            try {
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service);
                else startService(service);
                statusText.setText("Hey Jarvis ke liye ready");
            } catch (Exception e) {
                statusText.setText("Wake service start nahi hua");
            }
        }, delayMs);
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
        appToken.setText(prefs.getString("ai_app_token", "c3e156c357b140788d1a72ecec2309570f6e96fa1855a4b8b84bdaed0f1b9509"));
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
                String appToken = prefs.getString("ai_app_token", "c3e156c357b140788d1a72ecec2309570f6e96fa1855a4b8b84bdaed0f1b9509");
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
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\+?\\d[\\d \\-]{5,})").matcher(command);                String number = m.find() ? m.group(1).replaceAll("[^+0-9]", "") : "";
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
                score += voice.getQuality() * 10;
                if (name.contains("natural") || name.contains("neural") ||
                        name.contains("enhanced")) score += 30;
                if (voice.isNetworkConnectionRequired()) score += 2;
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
            // Select the matching Hindi or Indian English voice for each reply.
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
            tts.setPitch(1.0f);
            tts.setSpeechRate(0.92f);
            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply");
        } else {
            restartWakeWordAfterDelay(1500);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!wakeReceiverRegistered) {
            android.content.IntentFilter filter = new android.content.IntentFilter(ACTION_WAKE_DETECTED);
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                registerReceiver(wakeDetectedReceiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(wakeDetectedReceiver, filter);
            }
            wakeReceiverRegistered = true;
        }
    }

    @Override
    protected void onStop() {
        if (wakeReceiverRegistered) {
            try { unregisterReceiver(wakeDetectedReceiver); } catch (Exception ignored) {}
            wakeReceiverRegistered = false;
        }
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs != null && prefs.getBoolean(PREF_WAKE_ENABLED, true)
                && (getIntent() == null || !getIntent().getBooleanExtra("jarvis_wake_word", false))) {
            restartWakeWordAfterDelay(1800);
        }
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) stopService(new Intent(this, WakeWordService.class));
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