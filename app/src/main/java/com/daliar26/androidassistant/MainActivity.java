package com.daliar26.androidassistant;

import android.app.Activity;
import android.os.Bundle;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.widget.*;
import android.graphics.Color;
import android.view.Gravity;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class MainActivity extends Activity {

    private MediaSessionManager manager;
    private MediaController controller;
    private List<MediaController> activeSessions = new ArrayList<>();
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        manager = (MediaSessionManager)
            getSystemService(MEDIA_SESSION_SERVICE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(28, 40, 28, 28);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.rgb(18,18,24));

        TextView title = new TextView(this);
        title.setText("ANDROID ASSISTANT");
        title.setTextSize(26);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0,30,0,30);
        layout.addView(status);

        addButton(layout, "ОТКРЫТЬ ПРИЛОЖЕНИЕ", v -> openAppPicker());
        addButton(layout, "РАЗРЕШИТЬ ДОСТУП", v -> connect());
        addButton(layout, "НАЙТИ ПЛЕЕР", v -> refresh());
        addButton(layout, "PLAY / PAUSE", v -> control(0));
        addButton(layout, "ПРЕДЫДУЩИЙ ТРЕК", v -> control(1));
        addButton(layout, "СЛЕДУЮЩИЙ ТРЕК", v -> control(2));
        addButton(layout, "ОСТАНОВИТЬ", v -> control(3));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(layout);
        setContentView(scroll);
        refresh();
    }

    private void addButton(LinearLayout layout, String text,
            android.view.View.OnClickListener action) {
        Button button = new Button(this);
        button.setText(text);
        layout.addView(button);
        button.setOnClickListener(action);
    }

    private void openAppPicker() {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(query, 0);
        Collections.sort(apps, Comparator.comparing(
            item -> item.loadLabel(pm).toString().toLowerCase(java.util.Locale.ROOT)));
        if (apps.isEmpty()) {
            status.setText("Не удалось найти приложения для запуска.");
            return;
        }
        String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) labels[i] = apps.get(i).loadLabel(pm).toString();
        new android.app.AlertDialog.Builder(this)
            .setTitle("Выберите приложение")
            .setItems(labels, (dialog, which) -> {
                String packageName = apps.get(which).activityInfo.packageName;
                Intent launch = pm.getLaunchIntentForPackage(packageName);
                if (launch != null) {
                    try { startActivity(launch); }
                    catch (Exception e) { status.setText("Не удалось открыть приложение: " + e.getMessage()); }
                } else status.setText("У приложения нет доступного экрана запуска.");
            })
            .setNegativeButton("Отмена", null)
            .show();
    }

    private void connect() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Exception e) {
            status.setText("Не удалось открыть настройки доступа к уведомлениям.");
        }
    }

    private void refresh() {
        try {
            ComponentName component =
                new ComponentName(this, MediaListener.class);

            List<MediaController> sessions = manager.getActiveSessions(component);
            activeSessions = sessions == null
                ? new ArrayList<>() : new ArrayList<>(sessions);

            if (activeSessions.isEmpty()) {
                controller = null;
                status.setText("Активный плеер не найден. Запустите музыку или видео.");
                return;
            }
            if (activeSessions.size() == 1) {
                controller = activeSessions.get(0);
                status.setText("Подключен: " + controller.getPackageName());
                return;
            }

            String[] labels = new String[activeSessions.size()];
            for (int i = 0; i < activeSessions.size(); i++) {
                MediaController item = activeSessions.get(i);
                CharSequence appLabel = item.getPackageName();
                try {
                    appLabel = getPackageManager().getApplicationLabel(
                        getPackageManager().getApplicationInfo(item.getPackageName(), 0));
                } catch (Exception ignored) {}
                CharSequence track = item.getMetadata() == null ? null
                    : item.getMetadata().getDescription().getTitle();
                labels[i] = appLabel + (track == null ? "" : " — " + track);
            }
            new android.app.AlertDialog.Builder(this)
                .setTitle("Выберите активный плеер")
                .setItems(labels, (dialog, which) -> {
                    if (which >= 0 && which < activeSessions.size()) {
                        controller = activeSessions.get(which);
                        status.setText("Подключен: " + controller.getPackageName());
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();

        } catch (SecurityException e) {
            status.setText("Разреши доступ к уведомлениям");
        } catch (Exception e) {
            status.setText("Ошибка поиска плеера");
        }
    }

    private void control(int action) {
        if (controller == null) {
            refresh();
            status.setText("Сначала найдите и выберите активный плеер.");
            return;
        }

        MediaController.TransportControls controls =
            controller.getTransportControls();

        switch (action) {
            case 0:
                if (controller.getPlaybackState() != null &&
                    controller.getPlaybackState().getState() ==
                    android.media.session.PlaybackState.STATE_PLAYING) {
                    controls.pause();
                } else {
                    controls.play();
                }
                break;
            case 1:
                controls.skipToPrevious();
                break;
            case 2:
                controls.skipToNext();
                break;
            case 3:
                controls.stop();
                break;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }
}
