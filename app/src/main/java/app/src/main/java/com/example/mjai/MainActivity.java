
package com.example.mjai;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Button;
import android.widget.LinearLayout;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(30, 50, 30, 30);

        TextView title = new TextView(this);
        title.setText("Hello! I am JARVIS AI");
        title.setTextSize(28);

        Button button = new Button(this);
        button.setText("START JARVIS");

        layout.addView(title);
        layout.addView(button);

        setContentView(layout);
    }
}
