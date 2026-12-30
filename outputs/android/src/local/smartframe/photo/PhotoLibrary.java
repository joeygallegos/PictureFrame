package local.smartframe.photo;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.UUID;

final class PhotoLibrary {
    private static final int MAX_DISPLAY_EDGE = 1280;
    private static final int MAX_DECODE_EDGE = 2048;
    private static final int JPEG_QUALITY = 92;

    private final File directory;
    private final ContentResolver resolver;

    private interface PhotoInput {
        InputStream open() throws IOException;
    }

    PhotoLibrary(File files, ContentResolver resolver) {
        this.directory = new File(files, "photos");
        this.resolver = resolver;
    }

    File[] photos() {
        File[] photos = directory.listFiles((parent, name) -> name.endsWith(".jpg"));
        if (photos == null) {
            return new File[0];
        }
        Arrays.sort(photos, Comparator.comparingLong(File::lastModified).thenComparing(File::getName));
        return photos;
    }

    void importPhoto(Uri uri) throws IOException {
        if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
            throw new IOException("The picker did not provide a content URI.");
        }
        String name = String.format(Locale.ROOT, "%019d-%s.jpg",
                System.currentTimeMillis(), UUID.randomUUID());
        importPhoto(() -> open(uri), new File(directory, name));
    }

    boolean hasUsbPhoto(String digest) {
        return usbPhoto(digest).isFile();
    }

    void importUsbPhoto(File source, String digest) throws IOException {
        importPhoto(() -> new FileInputStream(source), usbPhoto(digest));
    }

    private File usbPhoto(String digest) {
        return new File(directory, "usb-" + digest + ".jpg");
    }

    private void importPhoto(PhotoInput input, File destination) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Cannot create photo storage.");
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream stream = input.open()) {
            BitmapFactory.decodeStream(stream, null, bounds);
        }
        int longest = Math.max(bounds.outWidth, bounds.outHeight);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("The selected file could not be decoded as an image.");
        }

        BitmapFactory.Options decode = new BitmapFactory.Options();
        decode.inPreferredConfig = Bitmap.Config.ARGB_8888;
        decode.inSampleSize = 1;
        while ((longest + (long) decode.inSampleSize - 1) / decode.inSampleSize > MAX_DECODE_EDGE) {
            decode.inSampleSize *= 2;
        }

        int orientation = readOrientation(input);
        Bitmap bitmap;
        try (InputStream stream = input.open()) {
            bitmap = BitmapFactory.decodeStream(stream, null, decode);
        }
        if (bitmap == null) {
            throw new IOException("The selected image is unreadable.");
        }

        try {
            save(bitmap, orientation, destination);
        } finally {
            bitmap.recycle();
        }
    }

    private InputStream open(Uri uri) throws IOException {
        InputStream stream = resolver.openInputStream(uri);
        if (stream == null) {
            throw new IOException("Cannot open the selected image.");
        }
        return stream;
    }

    private int readOrientation(PhotoInput input) {
        try (InputStream stream = input.open()) {
            return new ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException | IllegalArgumentException ignored) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    private void save(Bitmap bitmap, int orientation, File destination) throws IOException {
        float scale = Math.min(1f,
                (float) MAX_DISPLAY_EDGE / Math.max(bitmap.getWidth(), bitmap.getHeight()));
        int width = Math.max(1, Math.round(bitmap.getWidth() * scale));
        int height = Math.max(1, Math.round(bitmap.getHeight() * scale));
        boolean swapSides = orientation >= ExifInterface.ORIENTATION_TRANSPOSE
                && orientation <= ExifInterface.ORIENTATION_ROTATE_270;
        Bitmap optimized = Bitmap.createBitmap(swapSides ? height : width,
                swapSides ? width : height, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(optimized);
            canvas.drawColor(Color.BLACK);
            canvas.concat(orientationMatrix(orientation, width, height));
            canvas.drawBitmap(bitmap, null, new Rect(0, 0, width, height),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            publish(optimized, destination);
        } finally {
            optimized.recycle();
        }
    }

    private Matrix orientationMatrix(int orientation, int width, int height) {
        Matrix matrix = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                matrix.setScale(-1, 1);
                matrix.postTranslate(width, 0);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                matrix.setRotate(180);
                matrix.postTranslate(width, height);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                matrix.setScale(1, -1);
                matrix.postTranslate(0, height);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                matrix.setValues(new float[]{0, 1, 0, 1, 0, 0, 0, 0, 1});
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                matrix.setRotate(90);
                matrix.postTranslate(height, 0);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                matrix.setValues(new float[]{0, -1, height, -1, 0, width, 0, 0, 1});
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                matrix.setRotate(270);
                matrix.postTranslate(0, width);
                break;
            default:
                break;
        }
        return matrix;
    }

    private void publish(Bitmap bitmap, File destination) throws IOException {
        File temporary = File.createTempFile("import-", ".tmp", directory);
        try {
            try (FileOutputStream output = new FileOutputStream(temporary)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                    throw new IOException("Cannot encode the selected photo.");
                }
                output.getFD().sync();
            }
            if (!temporary.renameTo(destination)) {
                throw new IOException("Cannot save the selected photo.");
            }
        } finally {
            temporary.delete();
        }
    }
}
