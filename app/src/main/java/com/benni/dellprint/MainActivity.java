package com.benni.dellprint;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int OPEN_FILE_REQUEST = 42;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private EditText addressInput;
    private RadioGroup colorMode;
    private RadioGroup orientation;
    private Button selectFileButton;
    private Button printButton;
    private ProgressBar progress;
    private TextView selectedFile;
    private TextView status;
    private SharedPreferences preferences;
    private Uri selectedUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        addressInput = findViewById(R.id.printer_address);
        colorMode = findViewById(R.id.color_mode);
        orientation = findViewById(R.id.orientation);
        selectFileButton = findViewById(R.id.select_file);
        printButton = findViewById(R.id.print);
        progress = findViewById(R.id.progress);
        selectedFile = findViewById(R.id.selected_file);
        status = findViewById(R.id.status);
        preferences = getSharedPreferences("settings", MODE_PRIVATE);
        addressInput.setText(preferences.getString("host", ""));
        if (preferences.getInt("color", 0) == 1) {
            colorMode.check(R.id.radio_color);
        }
        if (preferences.getInt("landscape", 0) == 1) {
            orientation.check(R.id.radio_landscape);
        }
        String uri = preferences.getString("uri", null);
        if (uri != null) {
            selectedUri = Uri.parse(uri);
            updateFileName();
        }
        selectFileButton.setOnClickListener(view -> openFilePicker());
        printButton.setOnClickListener(view -> startPrint());
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/pdf", "image/*"});
        startActivityForResult(intent, OPEN_FILE_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != OPEN_FILE_REQUEST || resultCode != RESULT_OK || data == null
                || data.getData() == null) {
            return;
        }
        selectedUri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(selectedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
        }
        preferences.edit().putString("uri", selectedUri.toString()).apply();
        updateFileName();
    }

    private void updateFileName() {
        if (selectedUri == null) {
            selectedFile.setText(R.string.no_file);
            return;
        }
        String name = null;
        try (Cursor cursor = getContentResolver().query(selectedUri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (column >= 0) {
                    name = cursor.getString(column);
                }
            }
        }
        if (name == null) {
            name = selectedUri.getLastPathSegment();
        }
        selectedFile.setText(name == null ? selectedUri.toString() : name);
    }

    private void startPrint() {
        if (selectedUri == null) {
            status.setText(R.string.select_file_first);
            return;
        }
        final String host = addressInput.getText().toString().trim();
        if (host.isEmpty()) {
            status.setText(R.string.enter_address);
            return;
        }
        final Uri uri = selectedUri;
        final boolean color = colorMode.getCheckedRadioButtonId() == R.id.radio_color;
        final boolean landscape = orientation.getCheckedRadioButtonId() == R.id.radio_landscape;
        preferences.edit().putString("host", host).putInt("color", color ? 1 : 0)
                .putInt("landscape", landscape ? 1 : 0).apply();
        setPrinting(true);
        status.setText(R.string.printing);
        executor.execute(() -> {
            try {
                DocumentRenderer.render(getApplicationContext(), uri, landscape, (bitmap, pageIndex) -> {
                    int width = bitmap.getWidth();
                    int height = bitmap.getHeight();
                    int[] pixels = new int[width * height];
                    bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
                    byte[] page = NativeEncoder.encodePage(pixels, width, height, color, landscape, 0);
                    byte[] job = HbplJob.createJob(page, color);
                    HbplPrinter.send(host, job);
                });
                showSuccess();
            } catch (final Exception error) {
                showError(error);
            } catch (final OutOfMemoryError error) {
                showError(error);
            }
        });
    }

    private void showSuccess() {
        runOnUiThread(() -> {
            setPrinting(false);
            status.setText(R.string.print_success);
        });
    }

    private void showError(Throwable error) {
        runOnUiThread(() -> {
            setPrinting(false);
            String message = error instanceof OutOfMemoryError
                    ? "Nicht genug Speicher für diese Seite"
                    : error.getMessage();
            if (message == null || message.trim().isEmpty()) {
                message = error.getClass().getSimpleName();
            }
            status.setText(getString(R.string.error_message, message));
        });
    }

    private void setPrinting(boolean printing) {
        printButton.setEnabled(!printing);
        selectFileButton.setEnabled(!printing);
        progress.setVisibility(printing ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
