package local.smartframe.photo;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** JVM-only test for staging, transfer checksums, and duplicate behavior. */
public final class UsbInboxHostTest {
    private static final String FIRST = "00000000000000000000000000000001";
    private static final String SECOND = "00000000000000000000000000000002";

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory(new File(args[0]).toPath(), "usb-inbox-test-");
        Path inbox = Files.createDirectory(root.resolve("usb-inbox"));
        Path cache = Files.createDirectory(root.resolve("private-cache"));
        PhotoLibrary library = new PhotoLibrary();

        byte[] photo = "selected image bytes".getBytes(StandardCharsets.UTF_8);
        byte[] different = "changed after transfer".getBytes(StandardCharsets.UTF_8);
        String key = digest(photo);
        String invalidKey = digest("original expected".getBytes(StandardCharsets.UTF_8));
        Path first = Files.createDirectory(inbox.resolve(FIRST));
        Files.write(first.resolve(key + ".source"), photo);
        Files.write(first.resolve(invalidKey + ".source"), different);
        Files.write(first.resolve(key + ".part"), different);
        try {
            UsbPhotoInbox.importBatch(inbox.toFile(), cache.toFile(), library, FIRST);
            throw new AssertionError("Imported before the READY marker.");
        } catch (IOException expected) {
            require(library.photos.isEmpty(), "Library changed before commit.");
        }
        Files.createFile(first.resolve("READY"));
        UsbPhotoInbox.Result result = UsbPhotoInbox.importBatch(inbox.toFile(), cache.toFile(), library, FIRST);
        require(result.imported == 1 && result.failed == 1 && result.alreadyPresent == 0,
                "Valid and mismatched transfers were not distinguished.");
        require(Arrays.equals(photo, library.photos.get(key)), "Imported bytes differ from the verified snapshot.");
        require(Files.exists(first.resolve(key + ".part")), "An unfinished file was consumed.");
        require(Files.exists(first.resolve(invalidKey + ".source")), "A failed staged file was lost.");

        Path second = Files.createDirectory(inbox.resolve(SECOND));
        Files.write(second.resolve(key + ".source"), photo);
        Files.createFile(second.resolve("READY"));
        UsbPhotoInbox.Result repeat = UsbPhotoInbox.importBatch(inbox.toFile(), cache.toFile(), library, SECOND);
        require(repeat.imported == 0 && repeat.failed == 0 && repeat.alreadyPresent == 1,
                "A repeated photo created another private copy.");
        require(library.photos.size() == 1, "The album grew on retry.");
        require(!Files.exists(second), "A completed batch stayed in shared storage.");
        require(!UsbPhotoInbox.isBatchId("../outside"), "Invalid batch identifier accepted.");
        System.out.println("USB inbox: commit marker, checksum mismatch, exact-byte retry and staging cleanup passed.");
    }

    private static String digest(byte[] data) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder result = new StringBuilder();
        for (byte value : hash) {
            result.append(String.format("%02x", value & 0xff));
        }
        return result.toString();
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}

/** Test substitute; the Android build uses the real bounded photo decoder instead. */
final class PhotoLibrary {
    final Map<String, byte[]> photos = new HashMap<>();

    boolean hasUsbPhoto(String digest) {
        return photos.containsKey(digest);
    }

    void importUsbPhoto(File source, String digest) throws IOException {
        photos.put(digest, Files.readAllBytes(source.toPath()));
    }
}
