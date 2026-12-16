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
package com.b3dgs.lionengine.examples.editor.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Test of the {@link LevelPictureExample}: the meadow of the examples drawn whole into a PNG, without a display.
 */
final class LevelPictureExampleTest
{
    /** Folder of the resources of the examples. */
    private static final String EXAMPLES = "/com/b3dgs/lionengine/examples/";
    /** Files of the project. */
    private static final List<String> FILES = List.of(LevelPreviewExample.LEVEL,
                                                      "tilemap/tileset/meadow.json",
                                                      "tutorial/platformer/images/tiles.png",
                                                      LevelPreviewExample.CRATE,
                                                      "editor/particles/dust.json",
                                                      "graphics/background/valley.json",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png",
                                                      "editor/hero.json",
                                                      "editor/hero.png");
    /** Width of the meadow: 8 cells of 32 pixels. */
    private static final int WIDTH = 256;
    /** Height of the meadow: 3 cells of 32 pixels. */
    private static final int HEIGHT = 96;

    /**
     * Copies a resource of the examples.
     *
     * @param path The path under the examples.
     * @param target The target.
     * @throws IOException If the copy fails.
     */
    private static void copy(String path, Path target) throws IOException
    {
        Files.createDirectories(target.getParent());
        try (InputStream input = LevelPictureExampleTest.class.getResourceAsStream(EXAMPLES + path))
        {
            Files.copy(input, target);
        }
    }

    /**
     * The level is drawn whole at the scale of the game.
     *
     * @param folder The project folder.
     * @throws IOException If a file fails.
     */
    @Test
    void testPicture(@TempDir Path folder) throws IOException
    {
        for (final String path : FILES)
        {
            copy(path, folder.resolve(path.startsWith("editor/hero") ? path.substring("editor/".length()) : path));
        }
        final Path output = folder.resolve("meadow.png");
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            code = LevelPictureExample.run(folder.toFile(), output.toFile(), outStream, errStream);
        }
        assertEquals(0, code, () -> out.toString(StandardCharsets.UTF_8) + err.toString(StandardCharsets.UTF_8));
        final PixelBuffer picture;
        try (InputStream input = Files.newInputStream(output))
        {
            picture = new PngDecoder().decode(input);
        }
        assertEquals(WIDTH, picture.getWidth());
        assertEquals(HEIGHT, picture.getHeight());
        assertNotEquals(picture.getPixel(0, 0), picture.getPixel(WIDTH / 2, HEIGHT - 1));
    }
}
