package com.speechplus.tts;

import android.app.Activity;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

public class SmartImportActivity extends Activity {

    private EditText etImportText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_smart_import);

        etImportText = findViewById(R.id.etImportText);

        // Back Button
        findViewById(R.id.btnBackFromImport).setOnClickListener(v -> finish());

        // DIRECT PASTE LOGIC (100% Functional)
        findViewById(R.id.btnPasteClipboard).setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClip().getItemCount() > 0) {
                CharSequence text = clipboard.getPrimaryClip().getItemAt(0).getText();
                if (text != null) {
                    etImportText.setText(text.toString());
                    Toast.makeText(this, "Text pasted from clipboard!", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Clipboard is empty!", Toast.LENGTH_SHORT).show();
            }
        });

        // SELECT FILE LOGIC (Reads .txt files purely)
        findViewById(R.id.btnSelectFile).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("text/plain"); // Only text files to keep it bug-free
            startActivityForResult(intent, 1001);
        });

        // CONTINUE TO READ LOGIC
        findViewById(R.id.btnContinueRead).setOnClickListener(v -> {
            String textToRead = etImportText.getText().toString().trim();
            if (textToRead.isEmpty()) {
                Toast.makeText(this, "Please paste text or select a file first!", Toast.LENGTH_SHORT).show();
                return;
            }
            // Pass the extracted text safely to the Player
            Intent intent = new Intent(this, SmartPlayerActivity.class);
            intent.putExtra("SMART_READING_TEXT", textToRead);
            startActivity(intent);
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1001 && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                try {
                    InputStream is = getContentResolver().openInputStream(uri);
                    BufferedReader reader = new BufferedReader(new InputStreamReader(is));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    etImportText.setText(sb.toString());
                    Toast.makeText(this, "File extracted successfully!", Toast.LENGTH_SHORT).show();
                    is.close();
                } catch (Exception e) {
                    Toast.makeText(this, "Failed to read file.", Toast.LENGTH_SHORT).show();
                }
            }
        }
    }
}
