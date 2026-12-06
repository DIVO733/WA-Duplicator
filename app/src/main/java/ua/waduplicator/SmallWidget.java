package ua.waduplicator;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class SmallWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(
        Context context,
        AppWidgetManager manager,
        int[] widgetIds) {

        for (int widgetId : widgetIds) {

            Intent intent = new Intent(
                context, MainActivity.class);

            intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);

            PendingIntent pendingIntent =
                PendingIntent.getActivity(
                    context,
                    widgetId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT
                    | PendingIntent.FLAG_IMMUTABLE);

            RemoteViews views = new RemoteViews(
                context.getPackageName(),
                R.layout.widget_small);

            views.setOnClickPendingIntent(
                R.id.widget_small_root,
                pendingIntent);

            manager.updateAppWidget(
                widgetId, views);
        }
    }
}
