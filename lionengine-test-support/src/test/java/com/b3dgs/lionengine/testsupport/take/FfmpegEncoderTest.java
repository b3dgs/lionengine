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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests {@link FfmpegEncoder} over {@link CopyEncoder}, a program run in place of {@code ffmpeg} (REQ-TEST-001).
 */
final class FfmpegEncoderTest
{
    /** The format. */
    private static final TakeFormat FORMAT = new TakeFormat(3, 2, 50, 200);

    /**
     * Gets the command that runs {@link CopyEncoder} with the Java of the test.
     *
     * @param first Arguments before those of the encoder.
     * @return The command.
     */
    private static List<String> program(String... first)
    {
        final List<String> command = new ArrayList<>();
        command.add(Paths.get(System.getProperty("java.home"), "bin", "java").toString());
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add(CopyEncoder.class.getName());
        command.addAll(List.of(first));
        return command;
    }

    /**
     * The program gets the arguments of a lossless video at the size and the rate of the take, then the frames; its
     * log is removed once it ended well.
     *
     * @param folder The folder of the video.
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testEncode(@TempDir Path folder) throws IOException
    {
        final Path video = folder.resolve("take.mkv");
        final FfmpegEncoder encoder = new FfmpegEncoder(program());
        assertThrows(IllegalStateException.class, encoder::end);
        try (OutputStream frames = encoder.start(FORMAT, video))
        {
            assertThrows(IllegalStateException.class, () -> encoder.start(FORMAT, video));
            frames.write(new byte[]
            {
                1, 2, 3
            });
        }
        encoder.end();
        final byte[] written = Files.readAllBytes(video);
        final String arguments = "-hide_banner -loglevel error -y -f rawvideo -pix_fmt bgra -s 3x2 -r 50 -i - "
                                 + "-c:v libx264rgb -preset veryfast -qp 0 "
                                 + video
                                 + "\n";
        assertEquals(arguments, new String(written, 0, written.length - 3, StandardCharsets.UTF_8));
        assertEquals(3, written[written.length - 1]);
        assertFalse(Files.exists(folder.resolve("take.mkv.log")));
        // started again once ended
        encoder.start(FORMAT, video).close();
        encoder.end();
    }

    /**
     * A program that ends with an error fails the end, which names the file that holds what it printed.
     *
     * @param folder The folder of the video.
     * @throws IOException If the program cannot be started.
     */
    @Test
    void testFailure(@TempDir Path folder) throws IOException
    {
        final Path video = folder.resolve("take.mkv");
        final FfmpegEncoder encoder = new FfmpegEncoder(program("fail"));
        encoder.start(FORMAT, video).close();
        final String message = assertThrows(IOException.class, encoder::end).getMessage();
        assertEquals("Encoder ended with 3, see " + folder.resolve("take.mkv.log"), message);
        assertTrue(Files.exists(folder.resolve("take.mkv.log")));
    }

    /**
     * A program that does not exist fails the start, and no program is a refusal.
     *
     * @param folder The folder of the video.
     */
    @Test
    void testNoProgram(@TempDir Path folder)
    {
        final Path video = folder.resolve("take.mkv");
        final FfmpegEncoder missing = new FfmpegEncoder(List.of(folder.resolve("no-such-program").toString()));
        assertThrows(IOException.class, () -> missing.start(FORMAT, video));
        assertThrows(IllegalArgumentException.class, () -> new FfmpegEncoder(null));
        assertThrows(IllegalArgumentException.class, () -> new FfmpegEncoder(List.of()));
        assertEquals("ffmpeg", FfmpegEncoder.DEFAULT_PROGRAM);
    }
}
