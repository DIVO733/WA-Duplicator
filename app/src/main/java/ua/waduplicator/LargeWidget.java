package ua.waduplicator;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

public class LargeWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(
        Context context,
        AppWidgetManager manager,
        int[] widgetIds) {

        for (int id : widgetIds) {
            updateWidget(context, manager, id);
        }
    }

    public static void refresh(Context context) {

        AppWidgetManager manager =
            AppWidgetManager.getInstance(context);

        int[] ids = manager.getAppWidgetIds(
            new ComponentName(
                context, LargeWidget.class));

        for (int id : ids) {
            updateWidget(context, manager, id);
        }
    }

    private static void updateWidget(
        Context context,
        AppWidgetManager manager,
        int id) {

        SharedPreferences prefs =
            context.getSharedPreferences(
                "settings", Context.MODE_PRIVATE);

        String draft = prefs.getString(
            "draft", "");

        RemoteViews views = new RemoteViews(
            context.getPackageName(),
            R.layout.widget_large);

        views.setTextViewText(
            R.id.widget_draft,
            draft.trim().isEmpty()
                ? "Нажмите, чтобы написать..."
                : draft);

        Intent editIntent = new Intent(
            context, MainActivity.class);

        editIntent.setFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK
            | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent editPending =
            PendingIntent.getActivity(
                context,
                id * 2,
                editIntent,
                PendingIntent.FLAG_UPDATE_CURRENT
                | PendingIntent.FLAG_IMMUTABLE);

        views.setOnClickPendingIntent(
            R.id.widget_edit, editPending);

        views.setOnClickPendingIntent(
            R.id.widget_draft, editPending);

        Intent sendIntent;

        if (draft.trim().isEmpty()) {

            sendIntent = new Intent(
                context, MainActivity.class);

        } else {

            sendIntent = new Intent(
                Intent.ACTION_SEND);

            sendIntent.setType("text/plain");

            sendIntent.putExtra(
                Intent.EXTRA_TEXT, draft);

            sendIntent.setPackage("com.whatsapp");
        }

        sendIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK);

        PendingIntent sendPending =
            PendingIntent.getActivity(
                context,
                id * 2 + 1,
                sendIntent,
                PendingIntent.FLAG_UPDATE_CURRENT
                | PendingIntent.FLAG_IMMUTABLE);

        views.setOnClickPendingIntent(
            R.id.widget_send, sendPending);

        manager.updateAppWidget(id, views);
    }
}
