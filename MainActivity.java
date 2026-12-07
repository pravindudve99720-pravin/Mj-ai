
package com.example.mjai;

import android.app.Activity;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.RecognizerIntent;
import android.content.Intent;
import android.widget.Button;
import android.widget.TextView;
import android.widget.LinearLayout;
import java.util.Locale;
import java.util.ArrayList;

public class MainActivity extends Activity {

    TextView display;
    TextToSpeech jarvis;
    static final int VOICE_REQUEST = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        jarvis = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                jarvis.setLanguage(Locale.ENGLISH);
            }
        });

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(30, 50, 30, 30);

        display = new TextView(this);
        display.setText("Hello! I am JARVIS.");
        display.setTextSize(24);

        Button button = new Button(this);
        button.setText("TALK TO JARVIS");

        button.setOnClickListener(v -> {
            Intent intent = new Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            );
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            );
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "en-IN"
            );
            startActivityForResult(intent, VOICE_REQUEST);
        });

        layout.addView(display);
        layout.addView(button);
        setContentView(layout);
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == VOICE_REQUEST &&
            resultCode == RESULT_OK && data != null) {

            ArrayList<String> results =
                data.getStringArrayListExtra(
                    RecognizerIntent.EXTRA_RESULTS
                );

            if (results != null && !results.isEmpty()) {
                String command = results.get(0);
                display.setText("You: " + command);

                jarvis.speak(
                    "Hello, I heard you say " + command,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "jarvis"
                );
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (jarvis != null) {
            jarvis.shutdown();
        }
        super.onDestroy();
    }
}
