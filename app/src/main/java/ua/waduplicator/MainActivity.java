package ua.waduplicator;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.graphics.Color;
import android.widget.*;
import android.text.TextWatcher;
import android.text.Editable;
import org.json.*;

public class MainActivity extends Activity {

    private EditText message;
    private LinearLayout layout;
    private SharedPreferences prefs;
    private JSONArray groups;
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

        try {
            groups = new JSONArray(
                prefs.getString("groups", "[]"));
        } catch (Exception e) {
            groups = new JSONArray();
        }

        buildScreen();
    }

    private void saveGroups() {
        prefs.edit().putString(
            "groups", groups.toString()).apply();
    }

    private void buildScreen() {

        int bg = dark ? 0xff121a1e : 0xfff5f8f6;
        int fg = dark ? Color.WHITE : Color.BLACK;

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);

        layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setPadding(dp(20), dp(48),
            dp(20), dp(32));
        layout.setBackgroundColor(bg);

        scroll.addView(layout);

        getWindow().setNavigationBarColor(bg);
        getWindow().setStatusBarColor(bg);

        TextView title = new TextView(this);
        title.setText("WA Duplicator 2.1");
        title.setTextSize(26);
        title.setTextColor(0xff25d366);
        layout.addView(title);

        message = new EditText(this);
        message.setHint("Введите сообщение...");
        message.setMinLines(4);
        message.setGravity(48);
        message.setTextColor(fg);
        message.setHintTextColor(Color.GRAY);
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

        TextView heading = new TextView(this);
        heading.setText("Сохранённые группы");
        heading.setTextSize(20);
        heading.setTextColor(fg);
        layout.addView(heading);

        for (int i = 0; i < groups.length(); i++) {

            final int index = i;
            JSONObject group = groups.optJSONObject(i);

            if (group == null) continue;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(0);

            CheckBox check = new CheckBox(this);
            check.setText(group.optString("name"));
            check.setTextColor(fg);
            check.setChecked(
                group.optBoolean("checked"));

            check.setButtonTintList(
                android.content.res.ColorStateList
                    .valueOf(0xff25d366));

            row.addView(check,
                new LinearLayout.LayoutParams(
                    0, dp(48), 1));

            check.setOnCheckedChangeListener(
                (button, checked) -> {
                    try {
                        group.put("checked", checked);
                        saveGroups();
                    } catch (Exception e) {}
                });

            Button delete = new Button(this);
            delete.setText("×");

            row.addView(delete,
                new LinearLayout.LayoutParams(
                    dp(48), dp(48)));

            delete.setOnClickListener(v -> {
                groups.remove(index);
                saveGroups();
                buildScreen();
            });

            layout.addView(row);
        }

        addButton("+ Добавить группу", () -> {

            EditText input = new EditText(this);
            input.setHint("Название группы");

            new AlertDialog.Builder(this)
                .setTitle("Новая группа")
                .setView(input)
                .setPositiveButton("Добавить",
                    (dialog, which) -> {

                        String name = input.getText()
                            .toString().trim();

                        if (name.isEmpty()) return;

                        try {
                            JSONObject group =
                                new JSONObject();

                            group.put("name", name);
                            group.put("checked", true);

                            groups.put(group);
                            saveGroups();
                            buildScreen();

                        } catch (Exception e) {}
                    })
                .setNegativeButton("Отмена", null)
                .show();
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

        addButton("Очистить текст", () ->
            message.setText(""));

        addButton("Сменить тему", () -> {

            dark = !dark;

            prefs.edit().putBoolean(
                "dark", dark).apply();

            buildScreen();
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
                .valueOf(0xff128c7e));

        LinearLayout.LayoutParams lp =
            new LinearLayout.LayoutParams(
                -1, dp(50));

        lp.setMargins(0, dp(5), 0, dp(3));
        layout.addView(button, lp);

        button.setOnClickListener(
            v -> action.run());
    }

    private void toast(String text) {
        Toast.makeText(this, text,
            Toast.LENGTH_SHORT).show();
    }
}
