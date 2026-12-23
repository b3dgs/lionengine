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
package com.b3dgs.lionengine.examples.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Test of the {@link GamePreviewExample}: a file of the format of the game drawn by the view the game registered.
 */
final class GamePreviewExampleTest
{
    /**
     * The picture has the color of the file; a file without color is refused.
     *
     * @param folder The project folder.
     * @throws IOException If a file fails.
     */
    @Test
    void testPicture(@TempDir Path folder) throws IOException
    {
        final Path output = folder.resolve("sky.png");
        final File sky = swatch(folder, "sky.json", ", \"color\": \"#3366CC\"");
        final File empty = swatch(folder, "empty.json", "");

        assertEquals(0, run(folder, sky, output));
        assertEquals(1, run(folder, empty, folder.resolve("empty.png")));

        final PixelBuffer picture;
        try (InputStream input = Files.newInputStream(output))
        {
            picture = new PngDecoder().decode(input);
        }
        assertEquals(0xFF3366CC, picture.getPixel(0, 0));
        assertEquals(0xFF3366CC, picture.getPixel(picture.getWidth() - 1, picture.getHeight() - 1));
    }

    /**
     * Writes a swatch.
     *
     * @param folder The folder.
     * @param name The name of the file.
     * @param members The members after its header.
     * @return The file.
     * @throws IOException If it cannot be written.
     */
    private static File swatch(Path folder, String name, String members) throws IOException
    {
        final String text = "{\"format\": \"" + GamePreviewExample.FORMAT + "\", \"version\": 1" + members + "}";
        return Files.writeString(folder.resolve(name), text, StandardCharsets.UTF_8).toFile();
    }

    /**
     * Runs the command, its outputs dropped.
     *
     * @param folder The project folder.
     * @param file The swatch.
     * @param output The picture.
     * @return The exit code.
     */
    private static int run(Path folder, File file, Path output)
    {
        try (PrintStream out = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8))
        {
            return GamePreviewExample.run(folder.toFile(), file, output.toFile(), out, out);
        }
    }
}
