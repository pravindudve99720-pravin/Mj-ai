# Mj-ai
Ai assistant 

package com.mj.ai

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.RecognizerIntent
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            var message by remember {
                mutableStateOf("Hello Sir, MJ AI is Online")
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF020B20)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "MJ AI",
                    color = Color.Cyan,
                    fontSize = 38.sp
                )

                Spacer(Modifier.height(25.dp))

                Text(
                    message,
                    color = Color.White
                )

                Spacer(Modifier.height(35.dp))

                Button(
                    onClick = {
                        message = "Listening..."
                        val intent = Intent(
                            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
                        ).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                        }
                        startActivityForResult(intent, 100)
                    }
                ) {
                    Text("🎙 TALK TO MJ")
                }
            }
        }
    }
}
