package dev.volumemixer.core.dev;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

public final class Png {
    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
    private static final int BIT_DEPTH = 8, COLOR_RGB = 2, FILTER_NONE = 0;

    private Png() {}

    public static void saveRgb(int[] argb, int width, int height, File png) throws IOException {
        File part = new File(png.getPath() + ".part");
        try {
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(part))) {
                writeRgb(argb, width, height, out);
            }
            Files.move(part.toPath(), png.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            part.delete();
            throw e;
        }
    }

    private static void writeRgb(int[] argb, int width, int height, OutputStream file) throws IOException {
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        DataOutputStream fields = new DataOutputStream(header);
        fields.writeInt(width);
        fields.writeInt(height);
        fields.write(new byte[]{BIT_DEPTH, COLOR_RGB, 0, 0, 0});
        file.write(SIGNATURE);
        writeChunk(file, "IHDR", header.toByteArray());
        writeChunk(file, "IDAT", deflatedRows(argb, width, height));
        writeChunk(file, "IEND", new byte[0]);
    }

    private static byte[] deflatedRows(int[] argb, int width, int height) throws IOException {
        ByteArrayOutputStream deflated = new ByteArrayOutputStream();
        try (DeflaterOutputStream rows = new DeflaterOutputStream(deflated)) {
            byte[] row = new byte[1 + 3 * width];
            row[0] = FILTER_NONE;
            for (int y = 0; y < height; y++) {
                for (int x = 0, i = 1; x < width; x++) {
                    int pixel = argb[y * width + x];
                    row[i++] = (byte) (pixel >> 16);
                    row[i++] = (byte) (pixel >> 8);
                    row[i++] = (byte) pixel;
                }
                rows.write(row);
            }
        }
        return deflated.toByteArray();
    }

    private static void writeChunk(OutputStream file, String type, byte[] data) throws IOException {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        DataOutputStream out = new DataOutputStream(file);
        out.writeInt(data.length);
        out.write(name);
        out.write(data);
        out.writeInt((int) crc.getValue());
    }
}
