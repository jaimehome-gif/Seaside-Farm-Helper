package com.seaside.helper;

import android.content.Context;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/** One app-private capture record; never a screenshot history or an upload queue. */
final class FarmEvidenceStore {
    private static final Object LOCK = new Object();
    private static final String FILE_NAME = "last-farm-evidence.bin";
    private static long generation;
    private FarmEvidenceStore() {}

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), FILE_NAME));
    }

    static long generation() { synchronized (LOCK) { return generation; } }

    static void save(Context context, EvidenceBundle.Details details, EvidenceBundle.Frame before,
            EvidenceBundle.Frame after, String report) throws IOException {
        save(context, details, before, after, report, generation());
    }

    /** Queued saves must retain the epoch from before enqueue; clearing invalidates them. */
    static boolean save(Context context, EvidenceBundle.Details details, EvidenceBundle.Frame before,
            EvidenceBundle.Frame after, String report, long expectedGeneration) throws IOException {
        synchronized (LOCK) { if (expectedGeneration != generation) return false; }
        byte[] encoded = EvidenceRecord.encode(details, before, after, report);
        synchronized (LOCK) {
            if (expectedGeneration != generation) return false;
            AtomicFile target = file(context);
            FileOutputStream output = null;
            try {
                output = target.startWrite(); output.write(encoded); output.getFD().sync();
                target.finishWrite(output); output = null;
                // AtomicFile logs some sync/rename failures. Verify the committed bytes rather
                // than reporting success merely because finishWrite returned.
                try (InputStream stored = target.openRead()) {
                    byte[] verified = EvidenceRecord.readBytes(stored);
                    if (!Arrays.equals(encoded, verified)) throw new IOException("Saved evidence differs from the prepared record");
                    EvidenceRecord.decode(verified);
                }
                return true;
            } catch (IOException | RuntimeException ex) {
                if (output != null) target.failWrite(output);
                if (ex instanceof IOException) throw (IOException) ex;
                throw new IOException("Could not retain the farm evidence", ex);
            }
        }
    }

    static boolean exists(Context context) {
        synchronized (LOCK) {
            // Presence check only. Opening also recovers AtomicFile's previous record,
            // but the potentially multi-megabyte decode waits until explicit export.
            try (InputStream input = file(context).openRead()) { return true; }
            catch (IOException | RuntimeException ex) { return false; }
        }
    }

    static void export(Context context, OutputStream output, long exportedAtEpochMillis) throws IOException {
        final EvidenceRecord snapshot;
        synchronized (LOCK) {
            try (InputStream input = file(context).openRead()) { snapshot = EvidenceRecord.read(input); }
            catch (RuntimeException ex) { throw new IOException("Farm evidence is unavailable", ex); }
        }
        // A slow file provider must not hold the private-file lock. A requested export
        // uses its immutable snapshot even if a later run saves or clears local evidence.
        try { EvidenceBundle.write(output, snapshot.exportingAt(exportedAtEpochMillis), snapshot.before, snapshot.after, snapshot.report); }
        catch (IllegalArgumentException ex) { throw new IOException("Could not export the farm evidence", ex); }
    }

    static void clear(Context context) throws IOException {
        synchronized (LOCK) {
            generation++;
            try {
                AtomicFile target = file(context); target.delete();
                if (target.getBaseFile().exists()) throw new IOException("Could not clear local farm evidence");
                // openRead also notices a recoverable AtomicFile backup; a leftover
                // previous pair must not silently reappear after reporting a clear.
                try (InputStream remaining = target.openRead()) {
                    throw new IOException("Could not clear the recoverable farm evidence");
                } catch (FileNotFoundException absent) { /* No recoverable record remains. */ }
            } catch (RuntimeException ex) { throw new IOException("Could not clear local farm evidence", ex); }
        }
    }
}
