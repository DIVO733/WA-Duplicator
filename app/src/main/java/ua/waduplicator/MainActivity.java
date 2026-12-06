package ua.waduplicator;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.widget.*;
import android.view.ViewGroup;

public class MainActivity extends Activity {

    private EditText message;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(32, 64, 32, 32);

        TextView title = new TextView(this);
        title.setText("WA Duplicator 1.0");
        title.setTextSize(24);
        layout.addView(title);

        message = new EditText(this);
        message.setHint("Введите сообщение");
        message.setMinLines(5);
        layout.addView(message);

        Button send = new Button(this);
        send.setText("Поделиться в WhatsApp");
        layout.addView(send);

        send.setOnClickListener(v -> {
            String text = message.getText().toString();

            if (text.trim().isEmpty()) {
                return;
            }

            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, text);
            intent.setPackage("com.whatsapp");

            try {
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this,
                    "WhatsApp не найден",
                    Toast.LENGTH_SHORT).show();
            }
        });

        setContentView(layout);
    }
}
