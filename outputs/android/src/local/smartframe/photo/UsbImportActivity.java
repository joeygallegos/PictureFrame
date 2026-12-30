package local.smartframe.photo;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

/** USB shell entry. The public slideshow entry never accepts an import batch directly. */
public final class UsbImportActivity extends Activity {
    private static String pending;

    static String takePending() {
        String batchId = pending;
        pending = null;
        return batchId;
    }

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        String batchId = getIntent().getStringExtra(UsbPhotoInbox.EXTRA_BATCH);
        if (UsbPhotoInbox.isBatchId(batchId)) {
            if (pending != null) {
                Log.i(UsbPhotoInbox.LOG_TAG, "batch=" + batchId + " status=busy");
            } else {
                pending = batchId;
                Intent slideshow = new Intent(this, SlideshowActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(slideshow);
            }
        }
        finish();
    }
}
