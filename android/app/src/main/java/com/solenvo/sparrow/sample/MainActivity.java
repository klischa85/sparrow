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
java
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

import com.solenvo.sparrow.Detection;
import com.solenvo.sparrow.Detector;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends ComponentActivity {

    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private Detector detector;
    private TextView status;
    private Button cameraButton;
    private Button photoButton;

    private final ActivityResultLauncher<String> photoPicker =
            registerForActivityResult(
                    new ActivityResultContracts.GetContent(),
                    uri -> {
                        if (uri != null) {
                            analyzeUri(uri);
                        }
                    });

    private final ActivityResultLauncher<Void> cameraPreview =
            registerForActivityResult(
                    new ActivityResultContracts.TakePicturePreview(),
                    bitmap -> {
                        if (bitmap != null) {
                            analyzeBitmap(bitmap);
                        } else {
                            status.setText("Снимок не получен");
                            enableButtons();
                        }
                    });

    private final ActivityResultLauncher<String> cameraPermission =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) {
                            cameraPreview.launch(null);
                        } else {
                            status.setText("Доступ к камере запрещён");
                            enableButtons();
                        }
                    });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        createInterface();
    }

    private void createInterface() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 24);

        TextView title = new TextView(this);
        title.setText("Sparrow");
        title.setTextSize(26);

        TextView description = new TextView(this);
        description.setText("Распознавание объектов на устройстве");
        description.setTextSize(16);

        status = new TextView(this);
        status.setText("Выберите фотографию или откройте камеру");
        status.setTextSize(16);
        status.setPadding(0, 32, 0, 24);

        cameraButton = new Button(this);
        cameraButton.setText("Use camera");
        cameraButton.setOnClickListener(v -> openCamera());

        photoButton = new Button(this);
        photoButton.setText("Choose photo");
        photoButton.setOnClickListener(v -> photoPicker.launch("image/*"));

        root.addView(title);
        root.addView(description);
        root.addView(status);
        root.addView(cameraButton);
        root.addView(photoButton);

        setContentView(root);
    }

    private void openCamera() {
        disableButtons();

        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            cameraPermission.launch(Manifest.permission.CAMERA);
        } else {
            cameraPreview.launch(null);
        }
    }

    private void analyzeUri(Uri uri) {
        disableButtons();
        status.setText("Чтение фотографии…");

        worker.execute(() -> {
            try {
                if (detector == null) {
                    detector = SampleModel.open(this);
                }

                Bitmap bitmap = Photo.load(this, uri);
                analyze(bitmap);
            } catch (Exception error) {
                showError(error);
            }
        });
    }

    private void analyzeBitmap(Bitmap bitmap) {
        disableButtons();
        status.setText("Анализ снимка…");

        worker.execute(() -> {
            try {
                if (detector == null) {
                    detector = SampleModel.open(this);
                }

                analyze(bitmap);
            } catch (Exception error) {
                showError(error);
            }
        });
    }

    private void analyze(Bitmap bitmap) {
        long started = SystemClock.elapsedRealtime();
        List<Detection> detections = detector.detect(bitmap);
        long elapsed = SystemClock.elapsedRealtime() - started;

        Map<String, Integer> counts = new LinkedHashMap<>();

        for (Detection detection : detections) {
            String label = detection.label;
            if (label == null || label.trim().isEmpty()) {
                label = "объект";
            }
            counts.put(label, counts.getOrDefault(label, 0) + 1);
        }

        StringBuilder result = new StringBuilder();
        result.append("Найдено объектов: ")
                .append(detections.size())
                .append("\n");

        if (counts.isEmpty()) {
            result.append("Объекты не обнаружены");
        } else {
            for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                result.append(entry.getKey())
                        .append(": ")
                        .append(entry.getValue())
                        .append("\n");
            }
        }

        result.append("Время: ")
                .append(elapsed)
                .append(" мс");

        String message = result.toString();

        runOnUiThread(() -> {
            status.setText(message);
            enableButtons();
        });
    }

    private void showError(Exception error) {
        runOnUiThread(() -> {
            status.setText("Ошибка обработки: "
                    + error.getClass().getSimpleName());
            Toast.makeText(
                    this,
                    "Не удалось обработать изображение",
                    Toast.LENGTH_LONG
            ).show();
            enableButtons();
        });
    }

    private void disableButtons() {
        runOnUiThread(() -> {
            cameraButton.setEnabled(false);
            photoButton.setEnabled(false);
        });
    }

    private void enableButtons() {
        cameraButton.setEnabled(true);
        photoButton.setEnabled(true);
    }

    @Override
    protected void onDestroy() {
        if (detector != null) {
            worker.execute(() -> detector.close());
        }

        worker.shutdown();
        super.onDestroy();
    }
}
