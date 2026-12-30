/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.testsupport.take;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests {@link TakeRecorder} and {@link TakeFormat} (REQ-TEST-001).
 */
final class TakeRecorderTest
{
    /** The format: frames of 3 by 2 pixels, 50 a second, 200 sound frames a second. */
    private static final TakeFormat FORMAT = new TakeFormat(3, 2, 50, 200);
    /** A frame. */
    private static final int[] PIXELS =
    {
        0xFF112233, 0xFF445566, 0xFF778899, 0xFFAABBCC, 0xFFDDEEFF, 0xFF010203
    };

    /**
     * An encoder that keeps the frames in memory.
     */
    private static final class Kept implements TakeEncoder
    {
        /** The bytes. */
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        /** The calls, in their order. */
        private final StringBuilder calls = new StringBuilder();
        /** The file asked. */
        private Path video;

        @Override
        public OutputStream start(TakeFormat format, Path file)
        {
            assertEquals(FORMAT, format);
            video = file;
            calls.append("start ");
            return new OutputStream()
            {
                @Override
                public void write(int value)
                {
                    bytes.write(value);
                }

                @Override
                public void close()
                {
                    calls.append("close ");
                }
            };
        }

        @Override
        public void end()
        {
            calls.append("end");
        }
    }

    /**
     * Checks the header of a sound file of 32 bytes of sound at 200 frames a second.
     *
     * @param file The file.
     * @return Its bytes.
     * @throws IOException If it cannot be read.
     */
    private static ByteBuffer checkHeader(Path file) throws IOException
    {
        final ByteBuffer sound = ByteBuffer.wrap(Files.readAllBytes(file))
                                           .order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(44 + 32, sound.capacity());
        assertEquals("RIFF", new String(sound.array(), 0, 4, StandardCharsets.US_ASCII));
        assertEquals(36 + 32, sound.getInt(4));
        assertEquals("WAVEfmt ", new String(sound.array(), 8, 8, StandardCharsets.US_ASCII));
        assertEquals(16, sound.getInt(16));
        assertEquals(1, sound.getShort(20));
        assertEquals(2, sound.getShort(22));
        assertEquals(200, sound.getInt(24));
        assertEquals(800, sound.getInt(28));
        assertEquals(4, sound.getShort(32));
        assertEquals(16, sound.getShort(34));
        assertEquals("data", new String(sound.array(), 36, 4, StandardCharsets.US_ASCII));
        assertEquals(32, sound.getInt(40));
        return sound;
    }

    /**
     * The format refuses a size or a rate under 1 and a sound rate that frames do not divide, and gives the pixels and
     * the sound frames of a frame.
     */
    @Test
    void testFormat()
    {
        assertEquals(6, FORMAT.getPixels());
        assertEquals(4, FORMAT.getSoundFrames());
        assertEquals(800, new TakeFormat(1280, 720, 60, 48_000).getSoundFrames());
        assertThrows(IllegalArgumentException.class, () -> new TakeFormat(0, 2, 50, 200));
        assertThrows(IllegalArgumentException.class, () -> new TakeFormat(3, 0, 50, 200));
        assertThrows(IllegalArgumentException.class, () -> new TakeFormat(3, 2, 0, 200));
        assertThrows(IllegalArgumentException.class, () -> new TakeFormat(3, 2, 50, 0));
        assertThrows(IllegalArgumentException.class, () -> new TakeFormat(3, 2, 50, 210));
    }

    /**
     * A take: the frames go to the encoder as blue, green, red, alpha, started at the first one and ended once closed;
     * the sound is a WAV file with its header; the marks are lines of the step, the name and the detail.
     *
     * @param folder The folder of the take.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testTake(@TempDir Path folder) throws IOException
    {
        final Kept kept = new Kept();
        final byte[] mixed = new byte[20];
        for (int index = 0; index < mixed.length; index++)
        {
            mixed[index] = (byte) (index + 1);
        }
        final TakeRecorder recorder = new TakeRecorder(FORMAT, folder.resolve("ride"), kept);
        try (recorder)
        {
            recorder.mark(7L, "start", "");
            assertEquals("", kept.calls.toString());
            assertFalse(Files.exists(recorder.getFile(TakeRecorder.SOUND_EXTENSION)));
            final int[] longer = new int[8];
            System.arraycopy(PIXELS, 0, longer, 0, PIXELS.length);
            recorder.addFrame(PIXELS);
            recorder.addSound(mixed, 16);
            recorder.addFrame(longer);
            recorder.addSound(mixed, 16);
            recorder.mark(9L, "wave", "1.5 m, left");
            assertEquals(2L, recorder.getFrames());
            assertEquals("start ", kept.calls.toString());
        }
        recorder.close();
        assertEquals("start close end", kept.calls.toString());
        assertEquals(folder.resolve("ride.mkv"), kept.video);

        final byte[] frames = kept.bytes.toByteArray();
        assertEquals(2 * 6 * TakeFormat.PIXEL_BYTES, frames.length);
        assertArrayEquals(new byte[]
        {
            0x33, 0x22, 0x11, (byte) 0xFF, 0x66, 0x55, 0x44, (byte) 0xFF
        }, java.util.Arrays.copyOf(frames, 8));
        assertEquals(0x03, frames[frames.length - 4]);

        final ByteBuffer sound = checkHeader(folder.resolve("ride.wav"));
        assertEquals(1, sound.get(44));
        assertEquals(16, sound.get(44 + 15));
        assertEquals(1, sound.get(44 + 16));

        assertEquals(List.of("7\tstart\t", "9\twave\t1.5 m, left"), Files.readAllLines(folder.resolve("ride.tsv")));
    }

    /**
     * A take without a frame starts no encoder and writes no video; one with nothing writes no file.
     *
     * @param folder The folder of the take.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testNothing(@TempDir Path folder) throws IOException
    {
        final Kept kept = new Kept();
        try (TakeRecorder recorder = new TakeRecorder(FORMAT, folder.resolve("empty"), kept))
        {
            assertEquals(0L, recorder.getFrames());
        }
        try (TakeRecorder recorder = new TakeRecorder(FORMAT, folder.resolve("sound"), kept))
        {
            recorder.addSound(new byte[4], 0);
        }
        assertEquals("", kept.calls.toString());
        try (java.util.stream.Stream<Path> files = Files.list(folder))
        {
            assertEquals(List.of("sound.wav"), files.map(file -> file.getFileName().toString()).toList());
        }
        assertEquals(44L, Files.size(folder.resolve("sound.wav")));
    }

    /**
     * The refusals: a {@code null} or short frame, a sound that cuts a frame or is out of range, a mark over several
     * lines or columns, a {@code null} argument, and anything once closed.
     *
     * @param folder The folder of the take.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRefusals(@TempDir Path folder) throws IOException
    {
        final Kept kept = new Kept();
        final Path take = folder.resolve("take");
        assertThrows(IllegalArgumentException.class, () -> new TakeRecorder(null, take, kept));
        assertThrows(IllegalArgumentException.class, () -> new TakeRecorder(FORMAT, null, kept));
        assertThrows(IllegalArgumentException.class, () -> new TakeRecorder(FORMAT, take, null));
        final TakeRecorder recorder = new TakeRecorder(FORMAT, take, kept);
        final byte[] mixed = new byte[8];
        assertThrows(IllegalArgumentException.class, () -> recorder.addFrame(null));
        assertThrows(IllegalArgumentException.class, () -> recorder.addFrame(new int[5]));
        assertThrows(IllegalArgumentException.class, () -> recorder.addSound(null, 0));
        assertThrows(IllegalArgumentException.class, () -> recorder.addSound(mixed, -4));
        assertThrows(IllegalArgumentException.class, () -> recorder.addSound(mixed, 12));
        assertThrows(IllegalArgumentException.class, () -> recorder.addSound(mixed, 6));
        assertThrows(IllegalArgumentException.class, () -> recorder.mark(0L, null, ""));
        assertThrows(IllegalArgumentException.class, () -> recorder.mark(0L, "a", null));
        assertThrows(IllegalArgumentException.class, () -> recorder.mark(0L, "a\tb", ""));
        assertThrows(IllegalArgumentException.class, () -> recorder.mark(0L, "a", "b\nc"));
        assertThrows(IllegalArgumentException.class, () -> recorder.mark(0L, "a", "b\rc"));
        assertEquals("", kept.calls.toString());
        recorder.close();
        assertThrows(IllegalStateException.class, () -> recorder.addFrame(PIXELS));
        assertThrows(IllegalStateException.class, () -> recorder.addSound(mixed, 8));
        assertThrows(IllegalStateException.class, () -> recorder.mark(0L, "a", ""));
        assertTrue(Files.notExists(recorder.getFile(TakeRecorder.MARKS_EXTENSION)));
    }

    /**
     * An encoder that fails at its end fails the close, with the sound and the marks complete.
     *
     * @param folder The folder of the take.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testFailedVideo(@TempDir Path folder) throws IOException
    {
        final TakeEncoder failing = new TakeEncoder()
        {
            @Override
            public OutputStream start(TakeFormat format, Path video)
            {
                return new ByteArrayOutputStream();
            }

            @Override
            public void end() throws IOException
            {
                throw new IOException("no video");
            }
        };
        final TakeRecorder recorder = new TakeRecorder(FORMAT, folder.resolve("bad"), failing);
        recorder.addFrame(PIXELS);
        recorder.addSound(new byte[4], 4);
        recorder.mark(1L, "a", "b");
        assertEquals("no video", assertThrows(IOException.class, recorder::close).getMessage());
        assertEquals(48L, Files.size(folder.resolve("bad.wav")));
        assertEquals(List.of("1\ta\tb"), Files.readAllLines(folder.resolve("bad.tsv")));
    }
}
