package com.seaside.helper;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Bounded, explicit export of one locally retained game check. This class
 * does not capture, read files, retain history, open a destination or use a network.
 * The caller supplies its own app-generated PNGs only after an export is requested.
 */
final class EvidenceBundle {
    static final int MAX_PNG_BYTES = 2 * 1024 * 1024;
    static final int MAX_IMAGE_PIXELS = 2_000_000;
    static final int MAX_IMAGE_DIMENSION = 2048;
    static final int MAX_REPORT_BYTES = 64 * 1024;
    static final int MAX_ZIP_BYTES = 5 * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = { (byte) 137, 80, 78, 71, 13, 10, 26, 10 };

    static final class Frame {
        private final byte[] png;
        final long capturedAtEpochMillis, requestedAtElapsedMillis;
        final int screenWidth, screenHeight, rotation, width, height;

        Frame(byte[] png, long capturedAtEpochMillis, long requestedAtElapsedMillis,
                int screenWidth, int screenHeight, int rotation) {
            if (png == null || png.length > MAX_PNG_BYTES)
                throw new IllegalArgumentException("Capture PNG is missing or too large");
            if (capturedAtEpochMillis <= 0 || requestedAtElapsedMillis < 0)
                throw new IllegalArgumentException("Capture timestamps are unavailable");
            if (screenWidth <= 0 || screenHeight <= 0 || screenWidth > 8192
                    || screenHeight > 8192 || rotation < 0 || rotation > 3)
                throw new IllegalArgumentException("Invalid source display geometry");
            this.png = png.clone();
            int[] geometry = pngGeometry(this.png);
            this.width = geometry[0];
            this.height = geometry[1];
            this.capturedAtEpochMillis = capturedAtEpochMillis;
            this.requestedAtElapsedMillis = requestedAtElapsedMillis;
            this.screenWidth = screenWidth;
            this.screenHeight = screenHeight;
            this.rotation = rotation;
        }

        /** A caller can store or preview pixels without gaining mutable access to this frame. */
        byte[] pngBytes() { return png.clone(); }
    }

    /** The attempted crop rectangle, expressed in the retained before image. */
    static final class Target {
        final String kind;
        final int x, y, width, height;

        Target(String kind, int x, int y, int width, int height) {
            this.kind = requiredText(kind, 80, "Target name");
            if (x < 0 || y < 0 || width <= 0 || height <= 0)
                throw new IllegalArgumentException("Invalid target rectangle");
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    static final class Details {
        final String appVersion, action, outcome;
        final int versionCode;
        final long exportedAtEpochMillis;
        final Target target;
        final boolean singleObservation;

        Details(String appVersion, int versionCode, long exportedAtEpochMillis,
                String action, String outcome, Target target) {
            this(appVersion, versionCode, exportedAtEpochMillis, action, outcome, target, false);
        }

        Details(String appVersion, int versionCode, long exportedAtEpochMillis,
                String action, String outcome, Target target, boolean singleObservation) {
            this.appVersion = requiredText(appVersion, 64, "App version");
            this.action = requiredText(action, 160, "Action");
            this.outcome = requiredText(outcome, 2048, "Outcome");
            if (versionCode <= 0 || exportedAtEpochMillis <= 0 || target == null)
                throw new IllegalArgumentException("Missing evidence details");
            if (singleObservation && (!action.equals("Observe farm (no gesture)")
                    || !outcome.startsWith("NO_ACTION_SENT: ")))
                throw new IllegalArgumentException("A single observation cannot describe an attempted action");
            this.versionCode = versionCode;
            this.exportedAtEpochMillis = exportedAtEpochMillis;
            this.target = target;
            this.singleObservation = singleObservation;
        }
    }

    /**
     * Validate all inputs before writing any destination bytes. The caller retains
     * ownership of its stream, including cleanup of a failed file-picker write.
     */
    static void write(OutputStream output, Details details, Frame before, Frame after,
            String report) throws IOException {
        if (output == null) throw new IllegalArgumentException("Evidence destination is missing");
        byte[] reportBytes = validate(details, before, after, report);
        byte[] manifest = manifest(details, before, after, reportBytes).getBytes(StandardCharsets.UTF_8);
        // Closing the ZIP releases its compressor, without closing the caller's destination.
        try (ZipOutputStream zip = new ZipOutputStream(new BoundedDestination(output), StandardCharsets.UTF_8)) {
            zip.setLevel(Deflater.BEST_SPEED);
            entry(zip, "manifest.json", manifest);
            entry(zip, "report.txt", reportBytes);
            if (details.singleObservation) entry(zip, "capture.png", before.png);
            else {
                entry(zip, "before.png", before.png);
                entry(zip, "after.png", after.png);
            }
        }
    }

    /** Shared validation for the ZIP exporter and the app-private persistence codec. */
    static byte[] validate(Details details, Frame before, Frame after, String report) {
        if (details == null || before == null || report == null)
            throw new IllegalArgumentException("A game capture and report are required");
        if (details.singleObservation) {
            if (after != null)
                throw new IllegalArgumentException("A single observation has no after image");
        } else {
            if (after == null) throw new IllegalArgumentException("A complete capture pair is required");
            if (after.requestedAtElapsedMillis <= before.requestedAtElapsedMillis)
                throw new IllegalArgumentException("After capture must be newer than the before capture");
        }
        Target target = details.target;
        if ((long) target.x + target.width > before.width
                || (long) target.y + target.height > before.height)
            throw new IllegalArgumentException("Target lies outside the before image");
        if (report.length() > MAX_REPORT_BYTES || !validUnicode(report))
            throw new IllegalArgumentException("Report is too large or contains invalid text");
        byte[] reportBytes = report.getBytes(StandardCharsets.UTF_8);
        if (reportBytes.length > MAX_REPORT_BYTES)
            throw new IllegalArgumentException("Report is too large");
        return reportBytes;
    }

    private static String manifest(Details details, Frame before, Frame after, byte[] report) {
        Target target = details.target;
        String imageName = details.singleObservation ? "capture.png" : "before.png";
        String images = details.singleObservation
            ? "  \"captureMode\": \"single-observation\",\n  \"frameCount\": 1,\n  \"capture\": " + frameJson(imageName, before)
            : "  \"before\": " + frameJson(imageName, before) + ",\n  \"after\": " + frameJson("after.png", after);
        return "{\n  \"format\": \"seaside-farm-evidence\",\n  \"schemaVersion\": "
            + (details.singleObservation ? 2 : 1) + ",\n"
            + "  \"app\": {\"package\": \"com.seaside.helper\", \"versionName\": " + json(details.appVersion)
            + ", \"versionCode\": " + details.versionCode + "},\n"
            + "  \"exportedAtEpochMillis\": " + details.exportedAtEpochMillis + ",\n"
            + "  \"action\": " + json(details.action) + ",\n  \"outcome\": " + json(details.outcome) + ",\n"
            + "  \"target\": {\"kind\": " + json(target.kind) + ", \"coordinates\": " + json(imageName) + ", \"x\": "
            + target.x + ", \"y\": " + target.y + ", \"width\": " + target.width + ", \"height\": "
            + target.height + "},\n" + images + ",\n"
            + "  \"report\": {\"file\": \"report.txt\", \"encoding\": \"UTF-8\", \"bytes\": "
            + report.length + ", \"sha256\": " + json(sha256(report)) + "}\n}\n";
    }

    private static String frameJson(String file, Frame frame) {
        return "{\"file\": " + json(file)
            + ", \"captureRequestedAtEpochMillis\": " + frame.capturedAtEpochMillis
            + ", \"captureRequestedAtElapsedMillis\": " + frame.requestedAtElapsedMillis
            + ", \"sourceDisplay\": {\"width\": " + frame.screenWidth + ", \"height\": "
            + frame.screenHeight + ", \"rotation\": " + frame.rotation
            + "}, \"image\": {\"width\": " + frame.width + ", \"height\": " + frame.height
            + "}, \"bytes\": " + frame.png.length + ", \"sha256\": " + json(sha256(frame.png)) + "}";
    }

    private static void entry(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(0);
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }

    private static final class BoundedDestination extends FilterOutputStream {
        private int written;
        BoundedDestination(OutputStream output) { super(output); }
        @Override public void write(int value) throws IOException {
            if (written >= MAX_ZIP_BYTES) throw new IOException("Evidence archive is too large");
            out.write(value);
            written++;
        }
        @Override public void write(byte[] data, int offset, int length) throws IOException {
            if (length < 0 || written > MAX_ZIP_BYTES - length)
                throw new IOException("Evidence archive is too large");
            out.write(data, offset, length);
            written += length;
        }
        @Override public void close() throws IOException { flush(); }
    }

    /** Structural PNG validation, including bounded dimensions and chunk integrity. */
    private static int[] pngGeometry(byte[] png) {
        if (png.length < 57) throw new IllegalArgumentException("Capture is not a complete PNG");
        for (int i = 0; i < PNG_SIGNATURE.length; i++)
            if (png[i] != PNG_SIGNATURE[i]) throw new IllegalArgumentException("Capture is not a PNG");
        int offset = 8, width = 0, height = 0;
        boolean header = false, data = false, ended = false;
        while (offset < png.length) {
            if (png.length - offset < 12) throw new IllegalArgumentException("Truncated PNG chunk");
            long longLength = integer(png, offset) & 0xffffffffL;
            if (longLength > png.length - offset - 12L)
                throw new IllegalArgumentException("Invalid PNG chunk length");
            int length = (int) longLength;
            String type = new String(png, offset + 4, 4, StandardCharsets.US_ASCII);
            CRC32 crc = new CRC32();
            crc.update(png, offset + 4, length + 4);
            if (crc.getValue() != (integer(png, offset + 8 + length) & 0xffffffffL))
                throw new IllegalArgumentException("Capture PNG is damaged");
            if (!header && !type.equals("IHDR"))
                throw new IllegalArgumentException("PNG header must be first");
            if (type.equals("IHDR")) {
                if (header || length != 13) throw new IllegalArgumentException("Invalid PNG header");
                width = integer(png, offset + 8);
                height = integer(png, offset + 12);
                if (width <= 0 || height <= 0 || width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION
                        || (long) width * height > MAX_IMAGE_PIXELS)
                    throw new IllegalArgumentException("Capture image dimensions exceed the evidence limit");
                int depth = png[offset + 16] & 255, color = png[offset + 17] & 255;
                boolean validDepth = color == 0 ? depth == 1 || depth == 2 || depth == 4 || depth == 8 || depth == 16
                    : color == 3 ? depth == 1 || depth == 2 || depth == 4 || depth == 8
                    : (color == 2 || color == 4 || color == 6) && (depth == 8 || depth == 16);
                if (!validDepth || png[offset + 18] != 0 || png[offset + 19] != 0
                        || (png[offset + 20] != 0 && png[offset + 20] != 1))
                    throw new IllegalArgumentException("Invalid PNG pixel format");
                header = true;
            } else if (type.equals("IDAT")) {
                data = true;
            } else if (type.equals("IEND")) {
                if (length != 0 || !data || offset + 12 != png.length)
                    throw new IllegalArgumentException("Invalid PNG ending");
                ended = true;
            } else if (type.equals("acTL") || type.equals("fcTL") || type.equals("fdAT")) {
                throw new IllegalArgumentException("Evidence requires a single image per capture");
            }
            offset += length + 12;
        }
        if (!ended) throw new IllegalArgumentException("Capture PNG is incomplete");
        return new int[] { width, height };
    }

    private static int integer(byte[] bytes, int offset) {
        return (bytes[offset] & 255) << 24 | (bytes[offset + 1] & 255) << 16
            | (bytes[offset + 2] & 255) << 8 | bytes[offset + 3] & 255;
    }

    private static String sha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder result = new StringBuilder(64);
            for (byte value : digest) {
                result.append(Character.forDigit((value >>> 4) & 15, 16));
                result.append(Character.forDigit(value & 15, 16));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 unavailable", ex); }
    }

    private static String requiredText(String text, int maxLength, String label) {
        if (text == null || text.trim().isEmpty() || text.length() > maxLength || !validUnicode(text))
            throw new IllegalArgumentException(label + " is missing or invalid");
        return text;
    }

    private static boolean validUnicode(String text) {
        for (int i = 0; i < text.length(); i++) {
            char value = text.charAt(i);
            if (Character.isHighSurrogate(value)) {
                if (i + 1 >= text.length() || !Character.isLowSurrogate(text.charAt(++i))) return false;
            } else if (Character.isLowSurrogate(value)) return false;
        }
        return true;
    }

    private static String json(String text) {
        StringBuilder escaped = new StringBuilder(text.length() + 2).append('"');
        for (int i = 0; i < text.length(); i++) {
            char value = text.charAt(i);
            if (value == '"' || value == '\\') escaped.append('\\').append(value);
            else if (value < 32) {
                escaped.append("\\u00").append(Character.forDigit((value >>> 4) & 15, 16))
                    .append(Character.forDigit(value & 15, 16));
            } else escaped.append(value);
        }
        return escaped.append('"').toString();
    }
}
