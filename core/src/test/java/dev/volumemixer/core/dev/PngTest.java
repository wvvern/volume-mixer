package dev.volumemixer.core.dev;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.InflaterOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PngTest {
    private static final int SIGNATURE_BYTES = 8;

    @TempDir
    File dir;

    private static Map<String, byte[]> chunks(byte[] png) {
        Map<String, byte[]> chunks = new LinkedHashMap<>();
        ByteBuffer file = ByteBuffer.wrap(png);
        file.position(SIGNATURE_BYTES);
        while (file.hasRemaining()) {
            byte[] type = new byte[4], data = new byte[file.getInt()];
            file.get(type).get(data);
            CRC32 crc = new CRC32();
            crc.update(type);
            crc.update(data);
            assertEquals((int) crc.getValue(), file.getInt());
            chunks.put(new String(type, StandardCharsets.US_ASCII), data);
        }
        return chunks;
    }

    private static byte[] inflated(byte[] deflated) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InflaterOutputStream out = new InflaterOutputStream(bytes)) {
            out.write(deflated);
        }
        return bytes.toByteArray();
    }

    @Test
    void aSavedFrameIsAnRgbPngWithItsRowsFromTheTop() throws IOException {
        File png = new File(dir, "frame.png");
        Png.saveRgb(new int[]{0x00FF0000, 0xFF00FF00, 0x800000FF, 0xFF102030, 0xFFFFFFFF, 0xFF000000}, 3, 2, png);
        byte[] bytes = Files.readAllBytes(png.toPath());
        assertArrayEquals(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'}, Arrays.copyOf(bytes, SIGNATURE_BYTES));
        Map<String, byte[]> chunks = chunks(bytes);
        assertEquals(Arrays.asList("IHDR", "IDAT", "IEND"), Arrays.asList(chunks.keySet().toArray()));
        assertArrayEquals(new byte[]{0, 0, 0, 3, 0, 0, 0, 2, 8, 2, 0, 0, 0}, chunks.get("IHDR"));
        assertArrayEquals(new byte[]{
            0, (byte) 0xFF, 0, 0, 0, (byte) 0xFF, 0, 0, 0, (byte) 0xFF,
            0, 0x10, 0x20, 0x30, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0, 0, 0}, inflated(chunks.get("IDAT")));
        assertArrayEquals(new String[]{"frame.png"}, dir.list(), "no part file is left");
    }
}
