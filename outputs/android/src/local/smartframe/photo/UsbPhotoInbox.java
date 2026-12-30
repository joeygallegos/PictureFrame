package local.smartframe.photo;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.regex.Pattern;

final class UsbPhotoInbox {
    static final String EXTRA_BATCH = "local.smartframe.photo.USB_BATCH";
    static final String LOG_TAG = "PhotoFrameUSB";
    private static final long MAX_SOURCE_BYTES = 64L * 1024 * 1024;
    private static final Pattern BATCH = Pattern.compile("[a-f0-9]{32}");
    private static final Pattern SOURCE = Pattern.compile("[a-f0-9]{64}\\.source");
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    static final class Result {
        int imported;
        int alreadyPresent;
        int failed;
    }

    static boolean isBatchId(String id) {
        return id != null && BATCH.matcher(id).matches();
    }

    static Result importBatch(File inbox, File cache, PhotoLibrary library, String batchId)
            throws IOException {
        if (inbox == null || !isBatchId(batchId)) {
            throw new IOException("The USB photo inbox is unavailable.");
        }
        File batch = new File(inbox.getCanonicalFile(), batchId);
        if (!batch.equals(batch.getCanonicalFile()) || !new File(batch, "READY").isFile()) {
            throw new IOException("The USB transfer did not finish.");
        }
        File[] sources = batch.listFiles((dir, name) -> SOURCE.matcher(name).matches());
        if (sources == null || sources.length == 0) {
            throw new IOException("The USB batch contained no photos.");
        }
        Arrays.sort(sources, Comparator.comparingLong(File::lastModified).thenComparing(File::getName));
        Result result = new Result();
        for (File source : sources) {
            try {
                if (importOne(source, cache, library)) {
                    result.imported++;
                } else {
                    result.alreadyPresent++;
                }
                source.delete();
            } catch (IOException | RuntimeException failure) {
                result.failed++;
            }
        }
        if (result.failed == 0) {
            new File(batch, "READY").delete();
            batch.delete();
        }
        return result;
    }

    private static boolean importOne(File source, File cache, PhotoLibrary library) throws IOException {
        if (!source.equals(source.getCanonicalFile()) || !source.isFile()
                || source.length() > MAX_SOURCE_BYTES) {
            throw new IOException("The USB photo is not a supported file.");
        }
        String expected = source.getName().substring(0, 64);
        File snapshot = File.createTempFile("usb-photo-", ".tmp", cache);
        try {
            String actual = snapshotDigest(source, snapshot);
            if (!expected.equals(actual)) {
                throw new IOException("The USB photo did not match its transfer checksum.");
            }
            if (library.hasUsbPhoto(actual)) {
                return false;
            }
            library.importUsbPhoto(snapshot, actual);
            return true;
        } finally {
            snapshot.delete();
        }
    }

    private static String snapshotDigest(File source, File snapshot) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException failure) {
            throw new IOException("SHA-256 is unavailable.", failure);
        }
        try (FileInputStream input = new FileInputStream(source);
                FileOutputStream output = new FileOutputStream(snapshot)) {
            byte[] buffer = new byte[32 * 1024];
            long total = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_SOURCE_BYTES) {
                    throw new IOException("The USB photo exceeds the import size limit.");
                }
                digest.update(buffer, 0, count);
                output.write(buffer, 0, count);
            }
        }
        byte[] hash = digest.digest();
        char[] encoded = new char[hash.length * 2];
        for (int index = 0; index < hash.length; index++) {
            int value = hash[index] & 0xff;
            encoded[index * 2] = HEX[value >>> 4];
            encoded[index * 2 + 1] = HEX[value & 0xf];
        }
        return new String(encoded);
    }
}
