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
package com.b3dgs.lionengine.examples.packing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.examples.DrawnEntries;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link PackedAtlasExample} with and without its atlas, and packs this atlas again (REQ-DOC-001, REQ-ATLAS-005,
 * REQ-ATLAS-006).
 */
final class PackedAtlasExampleTest
{
    /** Root of the resources of the examples. */
    private static final File FILES = new File("src/main/resources/com/b3dgs/lionengine/examples");

    /**
     * Runs the example on an empty cache, left empty.
     *
     * @param commands The frame.
     * @param packed {@code true} with the atlas.
     * @return The memory of the images, in bytes.
     */
    private static long run(CommandBuffer commands, boolean packed)
    {
        final Resources resources = PackedAtlasExample.createResources();
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());
        final long bytes = packed
            ? PackedAtlasExample.runPacked(resources, cache, commands)
            : PackedAtlasExample.run(resources, cache, commands);
        assertEquals(0, cache.size());
        return bytes;
    }

    /**
     * The atlas halves the memory, and the spark is drawn from its visible part, in the texture of the ground.
     */
    @Test
    void testRun()
    {
        final CommandBuffer loose = new CommandBuffer(64, 64, 1);
        final CommandBuffer packed = new CommandBuffer(64, 64, 1);

        assertEquals((128 * 32 + 64 * 12) * 4, run(loose, false));
        assertEquals(98 * 26 * 4, run(packed, true));

        assertEquals(2, packed.size());
        final RenderCommand cell = DrawnEntries.added(loose, 1);
        final RenderCommand part = DrawnEntries.added(packed, 1);
        assertEquals(32, cell.getSourceWidth());
        assertEquals(15, part.getSourceWidth());
        assertEquals(15, part.getSourceHeight());
        assertEquals(DrawnEntries.added(packed, 0).getTexture(), part.getTexture());
    }

    /**
     * Reads the pixels of a picture: the bytes of its file depend on the Java runtime that compressed it.
     *
     * @param file The picture.
     * @return Its pixels.
     * @throws IOException If it cannot be read.
     */
    private static int[] readPixels(Path file) throws IOException
    {
        try (InputStream input = Files.newInputStream(file))
        {
            return new PngDecoder().decode(input).copyPixels();
        }
    }

    /**
     * The atlas packaged is the one the command writes from the files of the example.
     *
     * @param folder The folder written.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testPack(@TempDir Path folder) throws IOException
    {
        final PrintStream out = new PrintStream(PrintStream.nullOutputStream());
        final String[] args =
        {
            "pack", FILES.getPath(), folder.toString(), new File(FILES, "packing/stage.json").getPath()
        };

        assertEquals(0, EditorLauncher.launch(args, out, out));
        assertArrayEquals(Files.readAllBytes(FILES.toPath().resolve("packing/atlas.json")),
                          Files.readAllBytes(folder.resolve("packing/atlas.json")));
        assertArrayEquals(readPixels(FILES.toPath().resolve("packing/atlas-0.png")),
                          readPixels(folder.resolve("packing/atlas-0.png")));
    }
}
