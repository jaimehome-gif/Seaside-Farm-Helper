package com.seaside.helper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class EvidenceBundleTest {
    private static int assertions;
    private interface Checked { void run() throws Exception; }
    private static void check(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
    private static void invalid(Checked action, String message) throws Exception {
        try { action.run(); throw new AssertionError(message); }
        catch (IllegalArgumentException expected) { assertions++; }
    }
    private static void chunk(DataOutputStream png, String name, byte[] data) throws IOException {
        byte[] type = name.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32(); crc.update(type); crc.update(data);
        png.writeInt(data.length); png.write(type); png.write(data); png.writeInt((int) crc.getValue());
    }
    private static byte[] png(int width, int height, int rgb) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream output = new DataOutputStream(bytes);
        output.write(new byte[] { (byte) 137, 80, 78, 71, 13, 10, 26, 10 });
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        DataOutputStream fields = new DataOutputStream(header);
        fields.writeInt(width); fields.writeInt(height); fields.write(new byte[] { 8, 6, 0, 0, 0 });
        chunk(output, "IHDR", header.toByteArray());
        ByteArrayOutputStream pixels = new ByteArrayOutputStream();
        try (DeflaterOutputStream compressed = new DeflaterOutputStream(pixels)) {
            // Large headers below deliberately use tiny payloads to test rejection before decoding.
            for (int y = 0; y < Math.min(height, 8); y++) {
                compressed.write(0);
                for (int x = 0; x < Math.min(width, 8); x++) {
                    compressed.write(rgb >>> 16); compressed.write(rgb >>> 8);
                    compressed.write(rgb); compressed.write(255);
                }
            }
        }
        chunk(output, "IDAT", pixels.toByteArray()); chunk(output, "IEND", new byte[0]);
        return bytes.toByteArray();
    }
    private static EvidenceBundle.Frame frame(byte[] png, long wall, long elapsed) {
        return new EvidenceBundle.Frame(png, wall, elapsed, 2400, 1080, 1);
    }
    private static EvidenceBundle.Details details(EvidenceBundle.Target target) {
        return new EvidenceBundle.Details("3.46", 61, 1234567892000L,
            "Visual harvest", "Unknown \"crop\"\nNo inventory claim — 🍐", target);
    }
    private static Map<String, byte[]> unpack(byte[] bytes) throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            byte[] buffer = new byte[1024];
            while ((entry = zip.getNextEntry()) != null) {
                ByteArrayOutputStream content = new ByteArrayOutputStream();
                int count;
                while ((count = zip.read(buffer)) != -1) content.write(buffer, 0, count);
                if (files.put(entry.getName(), content.toByteArray()) != null)
                    throw new AssertionError("duplicate archive entry");
            }
        }
        return files;
    }
    private static String hash(byte[] bytes) throws Exception {
        StringBuilder text = new StringBuilder();
        for (byte value : MessageDigest.getInstance("SHA-256").digest(bytes))
            text.append(String.format("%02x", value & 255));
        return text.toString();
    }

    public static void main(String[] args) throws Exception {
        byte[] originalBefore = png(4, 3, 0x77bb22), originalAfter = png(4, 3, 0x886633);
        byte[] expectedBefore = originalBefore.clone();
        EvidenceBundle.Frame before = frame(originalBefore, 1234567890000L, 1000);
        EvidenceBundle.Frame after = frame(originalAfter, 1234567891000L, 2000);
        EvidenceBundle.Target target = new EvidenceBundle.Target("Wheat", 1, 1, 2, 2);
        EvidenceBundle.Details details = details(target);
        String report = "Read at 1234567891000\nCapture 120 ms; text 450 ms.\nUnknown result.\n";
        boolean[] closed = { false };
        ByteArrayOutputStream archive = new ByteArrayOutputStream() {
            @Override public void close() { closed[0] = true; }
        };
        originalBefore[0] = 0; // Later changes to the caller's buffer cannot rewrite retained evidence.
        EvidenceBundle.write(archive, details, before, after, report);
        check(!closed[0], "destination stream belongs to caller");
        check(archive.size() < EvidenceBundle.MAX_ZIP_BYTES, "archive stays bounded");
        Map<String, byte[]> files = unpack(archive.toByteArray());
        check(files.keySet().toString().equals("[manifest.json, report.txt, before.png, after.png]"),
            "one pair only, using fixed safe entry names");
        check(Arrays.equals(files.get("before.png"), expectedBefore), "before image bytes are exact and privately copied");
        check(Arrays.equals(files.get("after.png"), originalAfter), "after image bytes are exact");
        check(Arrays.equals(files.get("report.txt"), report.getBytes(StandardCharsets.UTF_8)), "report preserves newlines and UTF-8");
        String manifest = new String(files.get("manifest.json"), StandardCharsets.UTF_8);
        check(manifest.contains("\"format\": \"seaside-farm-evidence\"") && manifest.contains("\"schemaVersion\": 1"),
            "manifest identifies stable schema");
        check(manifest.contains("\"versionName\": \"3.46\"") && manifest.contains("\"versionCode\": 61"),
            "record identifies source version");
        check(manifest.contains("\"captureRequestedAtEpochMillis\": 1234567890000")
                && manifest.contains("\"captureRequestedAtElapsedMillis\": 1000"), "capture origin uses wall and monotonic clocks");
        check(manifest.contains("\"sourceDisplay\": {\"width\": 2400, \"height\": 1080, \"rotation\": 1}")
                && manifest.contains("\"image\": {\"width\": 4, \"height\": 3}"), "source display and retained image coordinates remain distinct");
        check(manifest.contains("\"coordinates\": \"before.png\", \"x\": 1, \"y\": 1, \"width\": 2, \"height\": 2"),
            "target explicitly refers to the retained before image");
        check(manifest.contains("Unknown \\\"crop\\\"\\u000aNo inventory claim — 🍐"), "manifest escapes quotes and control characters");
        check(manifest.contains(hash(expectedBefore)) && manifest.contains(hash(originalAfter))
                && manifest.contains(hash(report.getBytes(StandardCharsets.UTF_8))), "manifest hashes identify every evidence payload");

        // A blocked first read is useful evidence, but it is neither a pair nor an action result.
        EvidenceBundle.Details single = new EvidenceBundle.Details("3.53", 68, 1234567892000L,
            "Observe farm (no gesture)", "NO_ACTION_SENT: Screenshot clarity check failed",
            new EvidenceBundle.Target("Farm view", 0, 0, before.width, before.height), true);
        ByteArrayOutputStream oneCapture = new ByteArrayOutputStream();
        EvidenceBundle.write(oneCapture, single, before, null, report);
        Map<String, byte[]> singleFiles = unpack(oneCapture.toByteArray());
        check(singleFiles.keySet().toString().equals("[manifest.json, report.txt, capture.png]"),
            "an early stop exports exactly one capture without a fabricated before/after pair");
        check(Arrays.equals(singleFiles.get("capture.png"), expectedBefore),
            "the one successful game read is retained exactly");
        String singleManifest = new String(singleFiles.get("manifest.json"), StandardCharsets.UTF_8);
        check(singleManifest.contains("\"schemaVersion\": 2") && singleManifest.contains("\"frameCount\": 1")
                && singleManifest.contains("\"captureMode\": \"single-observation\""),
            "single-frame evidence has an explicit schema and capture count");
        check(singleManifest.contains("NO_ACTION_SENT:") && singleManifest.contains("\"coordinates\": \"capture.png\"")
                && !singleManifest.contains("\"before\"") && !singleManifest.contains("\"after\""),
            "single-frame metadata cannot imply an action comparison");
        check(singleManifest.contains(hash(expectedBefore))
                && singleManifest.contains(hash(report.getBytes(StandardCharsets.UTF_8))),
            "single capture and its associated report retain integrity hashes");

        ByteArrayOutputStream rejected = new ByteArrayOutputStream();
        invalid(() -> EvidenceBundle.write(rejected, single, before, after, report),
            "a single observation cannot silently hide an extra after image");
        invalid(() -> EvidenceBundle.write(rejected, single, null, null, report),
            "a zero-read failure cannot fabricate image evidence");
        invalid(() -> new EvidenceBundle.Details("3.53", 68, 1, "Visual harvest", "NO_ACTION_SENT: blocked", target, true),
            "single-frame evidence cannot be marked as a harvest attempt");
        invalid(() -> new EvidenceBundle.Details("3.53", 68, 1, "Observe farm (no gesture)", "SOIL_APPEARED", target, true),
            "single-frame evidence cannot be marked as a verified outcome");
        invalid(() -> EvidenceBundle.write(rejected, details, before, frame(originalAfter, 1234567891000L, 999), report),
            "reversed monotonic pair rejected");
        invalid(() -> EvidenceBundle.write(rejected, details, before, before, report),
            "same before frame cannot pretend to be post-action evidence");
        invalid(() -> EvidenceBundle.write(rejected, details, before, frame(originalAfter, 1234567891000L, 1000), report),
            "distinct bytes with the same request time are not an independent after capture");
        invalid(() -> EvidenceBundle.write(rejected, details(new EvidenceBundle.Target("crop", 3, 1, 2, 2)), before, after, report),
            "target outside the retained image rejected");
        invalid(() -> EvidenceBundle.write(rejected, details(new EvidenceBundle.Target("crop", Integer.MAX_VALUE, 0, Integer.MAX_VALUE, 1)), before, after, report),
            "target arithmetic cannot overflow bounds");
        invalid(() -> EvidenceBundle.write(rejected, details, before, null, report), "missing after image rejected");
        invalid(() -> EvidenceBundle.write(rejected, details, before, after, "x".repeat(EvidenceBundle.MAX_REPORT_BYTES + 1)),
            "oversized report rejected");
        invalid(() -> EvidenceBundle.write(rejected, details, before, after, "梨".repeat(24000)),
            "UTF-8 byte bound applies independently of character count");
        invalid(() -> EvidenceBundle.write(rejected, details, before, after, "bad\ud800"), "invalid Unicode report rejected");
        check(rejected.size() == 0, "validation failures write no partial evidence");
        invalid(() -> frame(new byte[EvidenceBundle.MAX_PNG_BYTES + 1], 1, 0), "PNG byte bound enforced before copying");
        invalid(() -> frame(png(2049, 1, 0), 1, 0), "PNG width bound enforced");
        invalid(() -> frame(png(1500, 1500, 0), 1, 0), "pixel count bound enforced");
        invalid(() -> frame(png(Integer.MAX_VALUE, 2, 0), 1, 0), "image dimension multiplication cannot overflow");
        invalid(() -> frame(originalAfter, 0, 0), "missing wall-clock timestamp rejected");
        invalid(() -> frame(originalAfter, 1, -1), "missing monotonic timestamp rejected");
        invalid(() -> new EvidenceBundle.Frame(originalAfter, 1, 0, 2400, 1080, 4), "invalid display rotation rejected");
        invalid(() -> new EvidenceBundle.Target("../before.png", -1, 0, 1, 1), "negative crop coordinate rejected");
        invalid(() -> new EvidenceBundle.Details("3.46", 0, 1, "harvest", "unknown", target), "invalid app version code rejected");
        invalid(() -> new EvidenceBundle.Target("\ud800", 0, 0, 1, 1), "invalid Unicode metadata rejected");
        byte[] damaged = originalAfter.clone(); damaged[damaged.length - 1] ^= 1;
        invalid(() -> frame(damaged, 1, 0), "damaged PNG checksum rejected");
        invalid(() -> frame(Arrays.copyOf(originalAfter, originalAfter.length - 12), 1, 0), "truncated PNG rejected");
        byte[] trailing = Arrays.copyOf(originalAfter, originalAfter.length + 1);
        invalid(() -> frame(trailing, 1, 0), "trailing arbitrary payload rejected");
        byte[] impossibleChunk = originalAfter.clone(); Arrays.fill(impossibleChunk, 8, 12, (byte) 255);
        invalid(() -> frame(impossibleChunk, 1, 0), "unsigned chunk-length overflow rejected");

        // Wall time may change when the user corrects their phone clock; monotonic order is decisive.
        ByteArrayOutputStream adjustedClock = new ByteArrayOutputStream();
        EvidenceBundle.write(adjustedClock, details, before, frame(originalAfter, 1234567880000L, 2001), report);
        check(adjustedClock.size() > 0, "wall-clock correction does not falsely reverse the image pair");
        try {
            EvidenceBundle.write(new OutputStream() {
                int count;
                @Override public void write(int value) throws IOException {
                    if (++count > 20) throw new IOException("Simulated file-picker write failure");
                }
            }, details, before, after, report);
            throw new AssertionError("destination failure was swallowed");
        } catch (IOException expected) { assertions++; }
        if (args.length == 1) Files.write(Paths.get(args[0]), archive.toByteArray());
        System.out.println("Evidence bundle: " + assertions + " assertions passed");
    }
}
