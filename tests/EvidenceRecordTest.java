package com.seaside.helper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Arrays;

public final class EvidenceRecordTest {
    private static int assertions;
    private interface Checked { void run() throws Exception; }
    private static void check(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
    private static void invalid(Checked action, String message) throws Exception {
        try { action.run(); throw new AssertionError(message); }
        catch (IOException expected) { assertions++; }
    }
    /** Model corruption with a valid digest to exercise field bounds independently. */
    private static byte[] checked(byte[] bytes) throws Exception {
        byte[] result = bytes.clone();
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update(result, 0, result.length - 32);
        System.arraycopy(digest.digest(), 0, result, result.length - 32, 32);
        return result;
    }
    private static byte[] changedInt(byte[] encoded, int at, int value) throws Exception {
        byte[] edited = encoded.clone(); ByteBuffer.wrap(edited).putInt(at, value); return checked(edited);
    }

    public static void main(String[] args) throws Exception {
        byte[] png = Files.readAllBytes(Paths.get("tests/fixtures/farm.png"));
        EvidenceBundle.Frame before = new EvidenceBundle.Frame(png, 1234567890000L, 1500, 2400, 1080, 1);
        EvidenceBundle.Frame after = new EvidenceBundle.Frame(png, 1234567892000L, 3500, 2400, 1080, 1);
        EvidenceBundle.Target target = new EvidenceBundle.Target("wheat", 20, 25, 30, 35);
        EvidenceBundle.Details details = new EvidenceBundle.Details("3.46", 61, 1234567892500L,
            "Visual harvest", "No observable change — no inventory claim", target);
        String report = "Source report\nCapture age 1400 ms.\nObserved outcome: unchanged.\n梨";
        byte[] encoded = EvidenceRecord.encode(details, before, after, report);
        check(ByteBuffer.wrap(encoded).getInt(4) == 1, "existing pair persistence keeps the original version-one wire format");
        check(encoded.length < EvidenceRecord.MAX_RECORD_BYTES, "record fits the bounded store");
        EvidenceRecord restored = EvidenceRecord.read(new ByteArrayInputStream(encoded));
        check(restored.details.appVersion.equals("3.46") && restored.details.versionCode == 61,
            "capture source version survives storage");
        check(restored.details.action.equals(details.action) && restored.details.outcome.equals(details.outcome),
            "action and observed outcome survive together");
        check(restored.details.target.kind.equals("wheat") && restored.details.target.x == 20
                && restored.details.target.y == 25 && restored.details.target.width == 30
                && restored.details.target.height == 35, "target coordinates survive storage");
        check(restored.before.capturedAtEpochMillis == 1234567890000L
                && restored.before.requestedAtElapsedMillis == 1500
                && restored.after.capturedAtEpochMillis == 1234567892000L
                && restored.after.requestedAtElapsedMillis == 3500, "both frame clocks survive storage");
        check(restored.before.screenWidth == 2400 && restored.before.screenHeight == 1080
                && restored.before.rotation == 1 && restored.before.width == 210 && restored.before.height == 108,
            "source display and image geometry survive storage");
        check(Arrays.equals(restored.before.pngBytes(), png) && Arrays.equals(restored.after.pngBytes(), png),
            "both images survive byte-for-byte");
        check(restored.report.equals(report), "the associated report is retained exactly");
        check(Arrays.equals(EvidenceRecord.encode(restored.details, restored.before, restored.after, restored.report), encoded),
            "complete record round-trips without changing its evidence identity");
        EvidenceBundle.Details laterExport = restored.exportingAt(1234567999000L);
        check(laterExport.exportedAtEpochMillis == 1234567999000L, "actual export gets its own timestamp");
        check(laterExport.appVersion.equals("3.46") && laterExport.versionCode == 61
                && laterExport.outcome.equals(details.outcome), "later export does not relabel old evidence as the installed version");
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        EvidenceBundle.write(zip, laterExport, restored.before, restored.after, restored.report);
        check(zip.size() > 0, "decoded record remains a valid explicit-export pair");
        byte[] copy = restored.before.pngBytes(); copy[0] = 0;
        check(restored.before.pngBytes()[0] == (byte) 137, "PNG accessor cannot mutate the saved snapshot");

        EvidenceBundle.Details single = new EvidenceBundle.Details("3.53", 68, 1234567892500L,
            "Observe farm (no gesture)", "NO_ACTION_SENT: No readable game text",
            new EvidenceBundle.Target("Farm view", 0, 0, before.width, before.height), true);
        byte[] one = EvidenceRecord.encode(single, before, null, report);
        check(ByteBuffer.wrap(one).getInt(4) == 2 && one.length < encoded.length,
            "one-read failure uses a distinct compact version-two record");
        EvidenceRecord oneRestored = EvidenceRecord.decode(one);
        check(oneRestored.details.singleObservation && oneRestored.after == null
                && oneRestored.details.outcome.equals(single.outcome),
            "single-frame storage preserves no-action status and absence of an after image");
        check(Arrays.equals(oneRestored.before.pngBytes(), png) && oneRestored.report.equals(report),
            "single capture and matching report survive storage together");
        check(Arrays.equals(EvidenceRecord.encode(oneRestored.details, oneRestored.before,
                oneRestored.after, oneRestored.report), one), "single-frame record round-trips byte for byte");
        EvidenceBundle.Details oneLater = oneRestored.exportingAt(1234567999000L);
        check(oneLater.singleObservation && oneLater.appVersion.equals("3.53") && oneLater.versionCode == 68,
            "later export preserves the original single-capture type and source version");
        ByteArrayOutputStream oneZip = new ByteArrayOutputStream();
        EvidenceBundle.write(oneZip, oneLater, oneRestored.before, oneRestored.after, oneRestored.report);
        check(oneZip.size() > 0, "persisted single-read evidence remains exportable");
        invalid(() -> EvidenceRecord.encode(single, before, after, report), "extra image rejected in a single-read record");
        invalid(() -> EvidenceRecord.encode(single, null, null, report), "zero successful reads cannot create a record");
        invalid(() -> EvidenceRecord.decode(changedInt(one, 4, 1)), "single observation cannot be relabelled as a pair");
        invalid(() -> EvidenceRecord.decode(changedInt(encoded, 4, 2)), "old action pair cannot be relabelled as a no-action observation");
        byte[] damagedSingle = one.clone(); damagedSingle[damagedSingle.length / 2] ^= 4;
        invalid(() -> EvidenceRecord.decode(damagedSingle), "single-capture corruption is detected");

        byte[] damaged = encoded.clone(); damaged[damaged.length / 2] ^= 4;
        invalid(() -> EvidenceRecord.decode(damaged), "silent file corruption cannot produce a misleading pair");
        invalid(() -> EvidenceRecord.decode(Arrays.copyOf(encoded, encoded.length - 1)), "truncated record rejected");
        invalid(() -> EvidenceRecord.decode(new byte[0]), "empty record rejected");
        invalid(() -> EvidenceRecord.decode(changedInt(encoded, 0, 0)), "wrong record magic rejected");
        invalid(() -> EvidenceRecord.decode(changedInt(encoded, 4, 3)), "unknown future version rejected");
        invalid(() -> EvidenceRecord.decode(changedInt(encoded, 8, Integer.MAX_VALUE)),
            "forged string length rejected before allocation");
        invalid(() -> EvidenceRecord.decode(changedInt(encoded, 8, -1)), "negative field length rejected");
        invalid(() -> EvidenceRecord.decode(changedInt(encoded, 8, 257)), "string-specific byte bound enforced");
        byte[] badText = encoded.clone(); badText[12] = (byte) 255;
        invalid(() -> EvidenceRecord.decode(checked(badText)), "invalid UTF-8 is not silently replaced");
        int versionCodeAt = 12 + ByteBuffer.wrap(encoded).getInt(8);
        invalid(() -> EvidenceRecord.decode(changedInt(encoded, versionCodeAt, 0)), "invalid saved app metadata rejected");
        byte[] trailing = new byte[encoded.length + 1];
        System.arraycopy(encoded, 0, trailing, 0, encoded.length - 32);
        invalid(() -> EvidenceRecord.decode(checked(trailing)), "unexpected trailing record payload rejected");
        invalid(() -> EvidenceRecord.encode(details, before, before, report), "duplicate frame rejected before persistence");
        invalid(() -> EvidenceRecord.encode(details, before, after, "x".repeat(EvidenceBundle.MAX_REPORT_BYTES + 1)),
            "oversized report cannot enter the private record");

        final int[] read = { 0 };
        InputStream endless = new InputStream() {
            @Override public int read() { read[0]++; return 0; }
            @Override public int read(byte[] bytes, int offset, int length) {
                Arrays.fill(bytes, offset, offset + length, (byte) 0); read[0] += length; return length;
            }
        };
        invalid(() -> EvidenceRecord.read(endless), "oversized private file rejected");
        check(read[0] == EvidenceRecord.MAX_RECORD_BYTES + 1, "load stops after the hard bound plus one detection byte");
        final boolean[] closed = { false };
        InputStream ownedByCaller = new ByteArrayInputStream(encoded) {
            @Override public void close() { closed[0] = true; }
        };
        EvidenceRecord.read(ownedByCaller);
        check(!closed[0], "record reader leaves stream ownership with caller");
        System.out.println("Evidence record: " + assertions + " assertions passed");
    }
}
