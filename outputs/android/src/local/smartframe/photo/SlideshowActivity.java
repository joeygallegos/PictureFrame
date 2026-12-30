package local.smartframe.photo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SlideshowActivity extends Activity {
    private static final int PICK_PHOTOS = 1;
    private static final int SLIDE_MS = 8000;
    private static final int FADE_MS = 350;
    private static final ComponentName FRAMEO_HOME = new ComponentName("net.frameo.frame",
            "net.frameo.frame.ui.activities.AWaitForDeferredInitCompleted");

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable advance = this::showNext;

    private PhotoLibrary library;
    private File[] photos = new File[0];
    private File visiblePhoto;
    private ImageView image;
    private TextView status;
    private Button libraryButton;
    private boolean resumed;
    private AlertDialog libraryDialog;
    private boolean importing;
    private int playbackVersion;
    private int next;
    private int unreadableInRow;

    @Override
    public void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        library = new PhotoLibrary(getFilesDir(), getContentResolver());
        getExternalFilesDir("usb-inbox");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        createDisplay();
        checkUsbImport();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        checkUsbImport();
    }

    private void createDisplay() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(image, new FrameLayout.LayoutParams(-1, -1));

        status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(24), dp(16), dp(24), dp(16));
        status.setTextColor(Color.WHITE);
        status.setBackgroundColor(0xB3000000);
        status.setTextSize(22);
        root.addView(status, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        libraryButton = new Button(this);
        libraryButton.setText("Library");
        libraryButton.setAllCaps(false);
        libraryButton.setTextSize(15);
        libraryButton.setTextColor(Color.WHITE);
        libraryButton.setBackgroundColor(0xB32A2A2A);
        libraryButton.setPadding(dp(16), 0, dp(16), 0);
        libraryButton.setOnClickListener(view -> showLibrary());
        Button dashboardButton = new Button(this);
        dashboardButton.setText("Home Assistant");
        dashboardButton.setAllCaps(false);
        dashboardButton.setTextSize(15);
        dashboardButton.setTextColor(Color.WHITE);
        dashboardButton.setBackgroundColor(0xB32A2A2A);
        dashboardButton.setPadding(dp(16), 0, dp(16), 0);
        dashboardButton.setOnClickListener(view ->
                startActivity(new Intent(this, DashboardActivity.class)));
        LinearLayout photoControls = new LinearLayout(this);
        photoControls.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams libraryPosition = new LinearLayout.LayoutParams(-2, dp(48));
        libraryPosition.setMarginEnd(dp(8));
        photoControls.addView(libraryButton, libraryPosition);
        photoControls.addView(dashboardButton, new LinearLayout.LayoutParams(-2, dp(48)));
        FrameLayout.LayoutParams controls =
                new FrameLayout.LayoutParams(-2, dp(48), Gravity.BOTTOM | Gravity.END);
        controls.setMargins(dp(16), dp(16), dp(16), dp(16));
        root.addView(photoControls, controls);

        Button startupButton = new Button(this);
        startupButton.setText("Startup");
        startupButton.setAllCaps(false);
        startupButton.setTextSize(15);
        startupButton.setTextColor(Color.WHITE);
        startupButton.setBackgroundColor(0xB32A2A2A);
        startupButton.setPadding(dp(16), 0, dp(16), 0);
        startupButton.setOnClickListener(view -> showStartup());
        FrameLayout.LayoutParams startupControls =
                new FrameLayout.LayoutParams(-2, dp(48), Gravity.BOTTOM | Gravity.START);
        startupControls.setMargins(dp(16), dp(16), dp(16), dp(16));
        root.addView(startupButton, startupControls);
        setContentView(root);
        showStatus("Library is empty\nOpen Library to add photos");
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        reloadPhotos();
    }

    @Override
    protected void onPause() {
        resumed = false;
        stopPlayback();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopPlayback();
        main.removeCallbacksAndMessages(null);
        if (libraryDialog != null) {
            AlertDialog closing = libraryDialog;
            libraryDialog = null;
            closing.dismiss();
        }
        worker.shutdown();
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    private void reloadPhotos() {
        photos = library.photos();
        unreadableInRow = 0;
        int current = Arrays.asList(photos).indexOf(visiblePhoto);
        if (current < 0) {
            image.setImageDrawable(null);
            image.setContentDescription(null);
            visiblePhoto = null;
            next = 0;
        } else {
            describePhoto(current);
            next = (current + 1) % photos.length;
        }
        if (importing) {
            showStatus("Importing photos…");
        } else if (photos.length == 0) {
            showStatus("Library is empty\nOpen Library to add photos");
        } else if (visiblePhoto == null) {
            showStatus("Opening photos…");
            showNext();
        } else {
            status.setVisibility(View.GONE);
            schedule();
        }
    }

    private void showStatus(String message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }

    private void stopPlayback() {
        playbackVersion++;
        main.removeCallbacks(advance);
        image.animate().cancel();
        image.setAlpha(1f);
    }

    private boolean canPlay() {
        return resumed && libraryDialog == null && !importing && photos.length > 0;
    }

    private void schedule() {
        main.removeCallbacks(advance);
        if (canPlay() && photos.length > 1) {
            main.postDelayed(advance, SLIDE_MS);
        }
    }

    private void showNext() {
        if (!canPlay()) {
            return;
        }
        int index = next;
        next = (index + 1) % photos.length;
        File photo = photos[index];
        int version = playbackVersion;
        worker.execute(() -> {
            Bitmap decoded = BitmapFactory.decodeFile(photo.getAbsolutePath());
            main.post(() -> acceptPhoto(version, index, photo, decoded));
        });
    }

    private void acceptPhoto(int version, int index, File photo, Bitmap decoded) {
        if (version != playbackVersion || !canPlay()) {
            if (decoded != null) {
                decoded.recycle();
            }
            return;
        }
        if (decoded == null) {
            if (++unreadableInRow < photos.length) {
                showNext();
            } else {
                showStatus("No readable photos\nOpen Library to add photos");
            }
            return;
        }
        unreadableInRow = 0;
        if (visiblePhoto == null) {
            image.setAlpha(0f);
            reveal(index, photo, decoded);
        } else {
            image.animate().alpha(0f).setDuration(FADE_MS)
                    .withEndAction(() -> reveal(index, photo, decoded)).start();
        }
    }

    private void reveal(int index, File photo, Bitmap decoded) {
        image.setImageBitmap(decoded);
        visiblePhoto = photo;
        describePhoto(index);
        status.setVisibility(View.GONE);
        image.animate().alpha(1f).setDuration(FADE_MS).withEndAction(this::schedule).start();
    }

    private void describePhoto(int index) {
        image.setContentDescription("Photo " + (index + 1) + " of " + photos.length);
    }

    private void showStartup() {
        openLibraryDialog(new AlertDialog.Builder(this)
                .setTitle("Startup")
                .setItems(new String[]{"Choose startup app", "Open Frameo", "Restore Frameo at startup"}, (dialog, index) -> {
                    if (index == 0) {
                        chooseStartupApp();
                    } else if (index == 1) {
                        openFrameo();
                    } else {
                        main.post(this::confirmRestoreFrameo);
                    }
                })
                .setNegativeButton("Close", null));
    }

    private void confirmRestoreFrameo() {
        openLibraryDialog(new AlertDialog.Builder(this)
                .setTitle("Restore Frameo at startup?")
                .setMessage("Frameo will open now and on future boots. Your photo library stays on this frame.")
                .setPositiveButton("Restore Frameo", (dialog, which) -> restoreFrameo())
                .setNegativeButton("Cancel", null));
    }

    private Intent homeIntent() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    }

    private ComponentName slideshowHome() {
        return new ComponentName(getPackageName(), getPackageName() + ".SlideshowHome");
    }

    private void chooseStartupApp() {
        try {
            getPackageManager().setComponentEnabledSetting(slideshowHome(),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        } catch (IllegalArgumentException | SecurityException failure) {
            Toast.makeText(this, "Could not enable the slideshow’s startup entry.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException failure) {
            Toast.makeText(this, "Startup app is available. Select it as Android HOME over USB.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private Intent frameoLaunchIntent() {
        return homeIntent().setComponent(FRAMEO_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private void openFrameo() {
        try {
            startActivity(frameoLaunchIntent());
        } catch (ActivityNotFoundException | SecurityException failure) {
            Toast.makeText(this, "Frameo could not be opened.", Toast.LENGTH_LONG).show();
        }
    }

    private void restoreFrameo() {
        PackageManager packages = getPackageManager();
        ComponentName slideshowHome = slideshowHome();
        int previous = packages.getComponentEnabledSetting(slideshowHome);
        try {
            ActivityInfo stock = packages.getActivityInfo(FRAMEO_HOME, 0);
            if (!stock.enabled || !stock.exported || !stock.applicationInfo.enabled) {
                throw new IllegalStateException("Frameo HOME is unavailable.");
            }
            packages.setComponentEnabledSetting(slideshowHome, PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
            ResolveInfo home = packages.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY);
            if (home == null || home.activityInfo == null
                    || !FRAMEO_HOME.equals(new ComponentName(home.activityInfo.packageName, home.activityInfo.name))) {
                throw new IllegalStateException("Frameo was not selected as HOME.");
            }
            startActivity(frameoLaunchIntent());
            finish();
        } catch (PackageManager.NameNotFoundException | IllegalStateException
                | ActivityNotFoundException | SecurityException failure) {
            packages.setComponentEnabledSetting(slideshowHome, previous, PackageManager.DONT_KILL_APP);
            Toast.makeText(this, "Could not verify Frameo as the startup app. Use Android Home settings or USB.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showLibrary() {
        openLibraryDialog(new AlertDialog.Builder(this)
                .setTitle("Photo library")
                .setMessage(photos.length == 1 ? "1 photo stored on this frame"
                        : photos.length + " photos stored on this frame")
                .setPositiveButton("Add photos", (dialog, which) -> pickPhotos())
                .setNeutralButton(photos.length > 0 ? "Remove photo" : null,
                        (dialog, which) -> main.post(this::choosePhotoToRemove))
                .setNegativeButton("Close", null));
    }

    private void openLibraryDialog(AlertDialog.Builder builder) {
        stopPlayback();
        AlertDialog dialog = builder.create();
        libraryDialog = dialog;
        dialog.setOnDismissListener(dismissed -> {
            if (libraryDialog == dialog) {
                libraryDialog = null;
                reloadPhotos();
            }
        });
        dialog.show();
    }

    private void choosePhotoToRemove() {
        String[] labels = new String[photos.length];
        for (int index = 0; index < labels.length; index++) {
            labels[index] = "Photo " + (index + 1)
                    + (photos[index].equals(visiblePhoto) ? " (currently showing)" : "");
        }
        File[] choices = photos;
        openLibraryDialog(new AlertDialog.Builder(this)
                .setTitle("Choose a photo to remove")
                .setItems(labels, (dialog, index) ->
                        main.post(() -> confirmRemoval(labels[index], choices[index])))
                .setNegativeButton("Cancel", null));
    }

    private void confirmRemoval(String label, File photo) {
        openLibraryDialog(new AlertDialog.Builder(this)
                .setTitle("Remove " + label + "?")
                .setMessage("This removes the frame’s copy. Your original file stays in place.")
                .setPositiveButton("Remove", (dialog, which) -> {
                    if (!photo.delete()) {
                        Toast.makeText(this, "Could not remove the photo.", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null));
    }

    private void pickPhotos() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                .putExtra(Intent.EXTRA_LOCAL_ONLY, true);
        try {
            startActivityForResult(picker, PICK_PHOTOS);
        } catch (ActivityNotFoundException failure) {
            Toast.makeText(this, "Android’s photo picker is unavailable.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_PHOTOS || resultCode != RESULT_OK || data == null) {
            return;
        }
        Set<Uri> selected = new LinkedHashSet<>();
        ClipData files = data.getClipData();
        if (files != null) {
            for (int index = 0; index < files.getItemCount(); index++) {
                Uri uri = files.getItemAt(index).getUri();
                if (uri != null) {
                    selected.add(uri);
                }
            }
        }
        if (data.getData() != null) {
            selected.add(data.getData());
        }
        if (!selected.isEmpty()) {
            importPhotos(selected);
        }
    }

    private void importPhotos(Set<Uri> selected) {
        importing = true;
        libraryButton.setEnabled(false);
        stopPlayback();
        showStatus("Importing photos…");
        worker.execute(() -> {
            int saved = 0;
            for (Uri uri : selected) {
                try {
                    library.importPhoto(uri);
                    saved++;
                } catch (IOException | RuntimeException ignored) {
                    // Continue with the remaining selections after a bad image or a provider error.
                }
            }
            int imported = saved;
            main.post(() -> finishImport(imported, selected.size() - imported));
        });
    }

    private void checkUsbImport() {
        String batchId = UsbImportActivity.takePending();
        if (batchId == null) {
            return;
        }
        if (importing) {
            Log.i(UsbPhotoInbox.LOG_TAG, "batch=" + batchId + " status=busy");
            return;
        }
        importing = true;
        libraryButton.setEnabled(false);
        stopPlayback();
        showStatus("Importing USB photos…");
        worker.execute(() -> {
            try {
                UsbPhotoInbox.Result result = UsbPhotoInbox.importBatch(
                        getExternalFilesDir("usb-inbox"), getCacheDir(), library, batchId);
                Log.i(UsbPhotoInbox.LOG_TAG, "batch=" + batchId + " status=done imported="
                        + result.imported + " existing=" + result.alreadyPresent + " failed=" + result.failed);
                main.post(() -> finishImport(result.imported, result.failed, result.alreadyPresent));
            } catch (IOException | RuntimeException failure) {
                Log.i(UsbPhotoInbox.LOG_TAG, "batch=" + batchId + " status=error");
                main.post(() -> {
                    if (!isDestroyed()) {
                        importing = false;
                        libraryButton.setEnabled(true);
                        reloadPhotos();
                        Toast.makeText(this, "The USB photo batch could not be read.", Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void finishImport(int imported, int skipped) {
        finishImport(imported, skipped, 0);
    }

    private void finishImport(int imported, int skipped, int alreadyPresent) {
        if (isDestroyed()) {
            return;
        }
        importing = false;
        libraryButton.setEnabled(true);
        reloadPhotos();
        String message = imported == 1 ? "1 photo imported" : imported + " photos imported";
        if (alreadyPresent > 0) {
            message += ". Already in the album: " + alreadyPresent + ".";
        }
        if (skipped > 0) {
            message += ". Could not import " + skipped + ".";
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private int dp(int pixels) {
        return Math.round(pixels * getResources().getDisplayMetrics().density);
    }
}
