package com.seaside.helper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/** One private binary persistence record. Public sharing uses EvidenceBundle's ZIP schema. */
final class EvidenceRecord {
    static final int MAX_RECORD_BYTES = 5 * 1024 * 1024;
    private static final int MAGIC = 0x53464531, PAIR_VERSION = 1, SINGLE_VERSION = 2, DIGEST_BYTES = 32;
    final EvidenceBundle.Details details;
    final EvidenceBundle.Frame before, after;
    final String report;

    private EvidenceRecord(EvidenceBundle.Details details, EvidenceBundle.Frame before,
            EvidenceBundle.Frame after, String report) {
        this.details = details; this.before = before; this.after = after; this.report = report;
    }

    static byte[] encode(EvidenceBundle.Details details, EvidenceBundle.Frame before,
            EvidenceBundle.Frame after, String report) throws IOException {
        try {
            byte[] reportBytes = EvidenceBundle.validate(details, before, after, report);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            DataOutputStream output = new DataOutputStream(buffer);
            output.writeInt(MAGIC); output.writeInt(details.singleObservation ? SINGLE_VERSION : PAIR_VERSION);
            text(output, details.appVersion); output.writeInt(details.versionCode);
            output.writeLong(details.exportedAtEpochMillis);
            text(output, details.action); text(output, details.outcome); text(output, details.target.kind);
            output.writeInt(details.target.x); output.writeInt(details.target.y);
            output.writeInt(details.target.width); output.writeInt(details.target.height);
            frame(output, before);
            if (!details.singleObservation) frame(output, after);
            bytes(output, reportBytes); output.flush();
            byte[] body = buffer.toByteArray();
            if (body.length > MAX_RECORD_BYTES - DIGEST_BYTES)
                throw new IOException("Evidence record is too large");
            output.write(digest(body, body.length)); output.flush();
            return buffer.toByteArray();
        } catch (IllegalArgumentException ex) { throw new IOException("Evidence record is invalid", ex); }
    }

    static EvidenceRecord read(InputStream input) throws IOException { return decode(readBytes(input)); }

    /** At most the bound plus one byte is read, so oversized files cannot fill memory. */
    static byte[] readBytes(InputStream input) throws IOException {
        if (input == null) throw new IOException("Evidence record is unavailable");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        while (true) {
            int count = input.read(buffer, 0, Math.min(buffer.length, MAX_RECORD_BYTES - output.size() + 1));
            if (count == -1) return output.toByteArray();
            if (count == 0) {
                int value = input.read();
                if (value == -1) return output.toByteArray();
                if (output.size() == MAX_RECORD_BYTES) throw new IOException("Evidence record is too large");
                output.write(value);
            } else {
                if (output.size() > MAX_RECORD_BYTES - count) throw new IOException("Evidence record is too large");
                output.write(buffer, 0, count);
            }
        }
    }

    static EvidenceRecord decode(byte[] record) throws IOException {
        if (record == null || record.length < 8 + DIGEST_BYTES || record.length > MAX_RECORD_BYTES)
            throw new IOException("Evidence record is missing, incomplete or too large");
        int bodyLength = record.length - DIGEST_BYTES;
        if (!MessageDigest.isEqual(digest(record, bodyLength), Arrays.copyOfRange(record, bodyLength, record.length)))
            throw new IOException("Evidence record integrity check failed");
        try {
            DataInputStream input = new DataInputStream(new ByteArrayInputStream(record, 0, bodyLength));
            if (input.readInt() != MAGIC)
                throw new IOException("Unsupported evidence record");
            int version = input.readInt();
            if (version != PAIR_VERSION && version != SINGLE_VERSION)
                throw new IOException("Unsupported evidence record");
            String appVersion = text(input, 64 * 4);
            int versionCode = input.readInt(); long recordedAt = input.readLong();
            String action = text(input, 160 * 4), outcome = text(input, 2048 * 4), kind = text(input, 80 * 4);
            EvidenceBundle.Target target = new EvidenceBundle.Target(kind, input.readInt(), input.readInt(),
                input.readInt(), input.readInt());
            EvidenceBundle.Details details = new EvidenceBundle.Details(appVersion, versionCode, recordedAt,
                action, outcome, target, version == SINGLE_VERSION);
            EvidenceBundle.Frame before = frame(input), after = version == SINGLE_VERSION ? null : frame(input);
            String report = text(input, EvidenceBundle.MAX_REPORT_BYTES);
            if (input.available() != 0) throw new IOException("Unexpected data after evidence record");
            EvidenceBundle.validate(details, before, after, report);
            return new EvidenceRecord(details, before, after, report);
        } catch (IllegalArgumentException ex) { throw new IOException("Evidence record is invalid", ex); }
    }

    EvidenceBundle.Details exportingAt(long exportedAtEpochMillis) {
        return new EvidenceBundle.Details(details.appVersion, details.versionCode, exportedAtEpochMillis,
            details.action, details.outcome, details.target, details.singleObservation);
    }

    private static void frame(DataOutputStream output, EvidenceBundle.Frame frame) throws IOException {
        output.writeLong(frame.capturedAtEpochMillis); output.writeLong(frame.requestedAtElapsedMillis);
        output.writeInt(frame.screenWidth); output.writeInt(frame.screenHeight); output.writeInt(frame.rotation);
        bytes(output, frame.pngBytes());
    }

    private static EvidenceBundle.Frame frame(DataInputStream input) throws IOException {
        long wall = input.readLong(), elapsed = input.readLong();
        int width = input.readInt(), height = input.readInt(), rotation = input.readInt();
        return new EvidenceBundle.Frame(bytes(input, EvidenceBundle.MAX_PNG_BYTES), wall, elapsed, width, height, rotation);
    }

    private static void text(DataOutputStream output, String text) throws IOException {
        bytes(output, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String text(DataInputStream input, int maxBytes) throws IOException {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes(input, maxBytes))).toString();
        } catch (CharacterCodingException ex) { throw new IOException("Invalid evidence text encoding", ex); }
    }

    private static void bytes(DataOutputStream output, byte[] value) throws IOException {
        output.writeInt(value.length); output.write(value);
    }

    private static byte[] bytes(DataInputStream input, int maxBytes) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > maxBytes || length > input.available())
            throw new IOException("Invalid evidence field length");
        byte[] result = new byte[length]; input.readFully(result); return result;
    }

    private static byte[] digest(byte[] bytes, int length) {
        try {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            hash.update(bytes, 0, length); return hash.digest();
        } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 unavailable", ex); }
    }
}
