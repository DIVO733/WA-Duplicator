package ua.waduplicator;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Intent;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.widget.*;
import android.view.View;
import android.text.TextWatcher;
import android.text.Editable;

public class MainActivity extends Activity {

    private EditText message;
    private LinearLayout layout;
    private SharedPreferences prefs;
    private boolean dark;

    private int dp(int n) {
        return (int)(n * getResources()
            .getDisplayMetrics().density);
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        prefs = getSharedPreferences(
            "settings", MODE_PRIVATE);

        dark = prefs.getBoolean("dark", true);
        buildScreen();
    }

    private void buildScreen() {

        ScrollView scroll = new ScrollView(this);

        layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setPadding(dp(20), dp(48),
            dp(20), dp(24));

        layout.setBackgroundColor(
            dark ? Color.rgb(18, 26, 30)
                 : Color.rgb(245, 248, 246));

        scroll.addView(layout);

        TextView title = new TextView(this);
        title.setText("WA Duplicator");
        title.setTextSize(28);
        title.setTextColor(Color.rgb(37, 211, 102));
        layout.addView(title);

        TextView version = new TextView(this);
        version.setText("Version 2.0");
        version.setTextColor(Color.GRAY);
        layout.addView(version);

        message = new EditText(this);
        message.setHint("Введите сообщение...");
        message.setMinLines(6);
        message.setGravity(48);
        message.setTextColor(
            dark ? Color.WHITE : Color.BLACK);
        message.setHintTextColor(Color.GRAY);

        message.setText(
            prefs.getString("draft", ""));

        layout.addView(message);

        message.addTextChangedListener(
            new TextWatcher() {

            public void beforeTextChanged(
                CharSequence s, int start,
                int count, int after) {}

            public void onTextChanged(
                CharSequence s, int start,
                int before, int count) {

                prefs.edit().putString(
                    "draft", s.toString()).apply();
            }

            public void afterTextChanged(
                Editable e) {}
        });

        addButton("Отправить в WhatsApp", () -> {

            String text = message.getText()
                .toString().trim();

            if (text.isEmpty()) {
                toast("Введите сообщение");
                return;
            }

            Intent intent = new Intent(
                Intent.ACTION_SEND);

            intent.setType("text/plain");
            intent.putExtra(
                Intent.EXTRA_TEXT, text);
            intent.setPackage("com.whatsapp");

            try {
                startActivity(intent);
            } catch (Exception e) {
                toast("WhatsApp не найден");
            }
        });

        addButton("Копировать текст", () -> {

            ClipboardManager clipboard =
                (ClipboardManager)
                getSystemService(
                    Context.CLIPBOARD_SERVICE);

            clipboard.setPrimaryClip(
                ClipData.newPlainText(
                    "Message",
                    message.getText().toString()));

            toast("Текст скопирован");
        });

        addButton("Очистить текст", () -> {
            message.setText("");
        });

        addButton("Сменить тему", () -> {

            dark = !dark;

            prefs.edit().putBoolean(
                "dark", dark).apply();

            buildScreen();
        });

        addButton("О приложении", () -> {

            new AlertDialog.Builder(this)
                .setTitle("WA Duplicator 2.0")
                .setMessage(
                    "Локальный помощник WhatsApp.\n\n"
                    + "Ручной выбор получателей.\n"
                    + "Автосохранение черновика.\n"
                    + "Без доступа к переписке.")
                .setPositiveButton("OK", null)
                .show();
        });

        setContentView(scroll);
    }

    private void addButton(
        String text, Runnable action) {

        Button button = new Button(this);

        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setTextColor(Color.WHITE);

        button.setBackgroundTintList(
            android.content.res.ColorStateList
                .valueOf(Color.rgb(18, 140, 126)));

        LinearLayout.LayoutParams lp =
            new LinearLayout.LayoutParams(
                -1, dp(54));

        lp.setMargins(0, dp(8), 0, dp(4));

        layout.addView(button, lp);

        button.setOnClickListener(
            v -> action.run());
    }

    private void toast(String text) {
        Toast.makeText(this, text,
            Toast.LENGTH_SHORT).show();
    }
}
