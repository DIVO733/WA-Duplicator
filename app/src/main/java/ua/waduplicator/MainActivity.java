package ua.waduplicator;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;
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

        int bg = dark ? 0xff121a1e : 0xfff5f8f6;
        int fg = dark ? Color.WHITE : Color.BLACK;
        int field = dark ? 0xff202c33 : Color.WHITE;

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);

        layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setBackgroundColor(bg);
        layout.setPadding(
            dp(20), dp(48), dp(20), dp(32));

        scroll.addView(layout);

        getWindow().getDecorView()
            .setBackgroundColor(bg);

        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);

        TextView title = new TextView(this);
        title.setText("WA Duplicator");
        title.setTextSize(28);
        title.setTextColor(0xff25d366);
        layout.addView(title);

        TextView version = new TextView(this);
        version.setText("Версия 2.3");
        version.setTextSize(14);
        version.setTextColor(Color.GRAY);
        version.setPadding(0, 0, 0, dp(18));
        layout.addView(version);

        message = new EditText(this);
        message.setHint("Введите сообщение...");
        message.setMinLines(7);
        message.setGravity(48);
        message.setTextSize(17);
        message.setTextColor(fg);
        message.setHintTextColor(Color.GRAY);
        message.setPadding(
            dp(14), dp(14), dp(14), dp(14));

        GradientDrawable inputBg =
            new GradientDrawable();

        inputBg.setColor(field);
        inputBg.setCornerRadius(dp(14));
        inputBg.setStroke(dp(1), 0xff128c7e);

        message.setBackground(inputBg);

        message.setText(
            prefs.getString("draft", ""));

        layout.addView(message);

        message.addTextChangedListener(
            new TextWatcher() {

                public void beforeTextChanged(
                    CharSequence s, int a,
                    int c, int f) {}

                public void onTextChanged(
                    CharSequence s, int a,
                    int b, int c) {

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
            LargeWidget.refresh(this);
        });

        addButton(
            dark ? "Светлая тема" : "Тёмная тема",
            () -> {

                dark = !dark;

                prefs.edit().putBoolean(
                    "dark", dark).apply();

                buildScreen();
            });

        TextView footer = new TextView(this);
        footer.setText(
            "Черновик сохраняется автоматически");
        footer.setTextColor(Color.GRAY);
        footer.setTextSize(13);
        footer.setGravity(17);
        footer.setPadding(0, dp(18), 0, 0);

        layout.addView(footer);

        setContentView(scroll);

        LargeWidget.refresh(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        LargeWidget.refresh(this);
    }

    private void addButton(
        String text, Runnable action) {

        Button button = new Button(this);

        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setTextColor(Color.WHITE);

        GradientDrawable bg =
            new GradientDrawable();

        bg.setColor(0xff128c7e);
        bg.setCornerRadius(dp(12));

        button.setBackground(bg);

        LinearLayout.LayoutParams lp =
            new LinearLayout.LayoutParams(
                -1, dp(52));

        lp.setMargins(0, dp(10), 0, 0);

        layout.addView(button, lp);

        button.setOnClickListener(
            v -> action.run());
    }

    private void toast(String text) {
        Toast.makeText(this, text,
            Toast.LENGTH_SHORT).show();
    }
}
