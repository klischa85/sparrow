package com.solenvo.sparrow.sample;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.solenvo.sparrow.Detector;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends ComponentActivity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Detector detector;
    private TextView status;
    private Button camera;
    private ActivityResultLauncher<String> picker;
    private ActivityResultLauncher<String> permission;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        picker = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) analyze(uri);
        });
        permission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> {
            if (ok) status.setText("Камера разрешена. Нажмите Use camera ещё раз.");
            else status.setText("Доступ к камере запрещён");
        });
        buildUi();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 24, 28, 20);
        TextView title = new TextView(this);
        title.setText("Sparrow");
        title.setTextSize(24);
        TextView info = new TextView(this);
        info.setText("Распознавание объектов на устройстве");
        info.setTextSize(15);
        status = new TextView(this);
        status.setText("Готово. Выберите фото или включите камеру.");
        status.setTextSize(15);
        status.setPadding(0, 24, 0, 16);
        camera = new Button(this);
        camera.setText("Use camera");
        camera.setEnabled(true);
        camera.setOnClickListener(v -> useCamera());
        Button photo = new Button(this);
        photo.setText("Choose photo");
        photo.setEnabled(true);
        photo.setOnClickListener(v -> picker.launch("image/*"));
        root.addView(title);
        root.addView(info);
        root.addView(status);
        root.addView(camera);
        root.addView(photo);
        setContentView(root);
    }

    private void useCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.CAMERA);
            return;
        }
        status.setText("Камера разрешена. Для анализа выберите фотографию.");
        Toast.makeText(this, "Разрешение камеры получено", Toast.LENGTH_SHORT).show();
    }

    private void analyze(Uri uri) {
        camera.setEnabled(false);
        status.setText("Чтение фотографии…");
        worker.execute(() -> {
            try {
                if (detector == null) detector = SampleModel.open(this);
                Bitmap image = Photo.load(this, uri);
                long start = SystemClock.elapsedRealtime();
                var result = detector.detect(image);
                long ms = SystemClock.elapsedRealtime() - start;
                runOnUiThread(() -> {
                    camera.setEnabled(true);
                    status.setText("Найдено объектов: " + result.size() + "\nВремя: " + ms + " мс\nДвижок: " + detector.engine());
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    camera.setEnabled(true);
                    status.setText("Ошибка: " + e.getClass().getSimpleName());
                    Toast.makeText(this, "Не удалось обработать фото", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    @Override protected void onDestroy() {
        worker.execute(() -> { if (detector != null) detector.close(); });
        worker.shutdown();
        super.onDestroy();
    }
}
