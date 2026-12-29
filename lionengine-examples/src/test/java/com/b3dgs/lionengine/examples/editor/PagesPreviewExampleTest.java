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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.view.page.PageArea;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of {@link PagesPreviewExample}: the widget dragged stops on the grid, the button added is under the last one,
 * and the file is not written (REQ-DOC-001, ADR-0594).
 */
final class PagesPreviewExampleTest
{
    /** The folder of the examples in the class path. */
    private static final String ROOT = "/com/b3dgs/lionengine/examples/";
    /** The files of the project, and where each comes from. */
    private static final Map<String, String> FILES = Map.of(PagesPreviewExample.MENU,
                                                            "ui/desktop/pages/menu.json",
                                                            "pages/strings-en.json",
                                                            "ui/desktop/pages/strings-en.json",
                                                            "fonts/proportional.fnt",
                                                            "graphics/fonts/proportional.fnt",
                                                            "fonts/proportional.png",
                                                            "graphics/fonts/proportional.png");

    /**
     * Creates the test.
     */
    PagesPreviewExampleTest()
    {
        super();
    }

    /**
     * Runs the example on a copy of the pages.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be copied or read.
     */
    @Test
    void testRun(@TempDir Path folder) throws IOException
    {
        for (final Map.Entry<String, String> entry : FILES.entrySet())
        {
            final Path target = folder.resolve(entry.getKey());
            Files.createDirectories(target.getParent());
            try (InputStream input = PagesPreviewExampleTest.class.getResourceAsStream(ROOT + entry.getValue()))
            {
                Files.copy(input, target);
            }
        }
        final byte[] before = Files.readAllBytes(folder.resolve(PagesPreviewExample.MENU));
        final CommandBuffer commands = new CommandBuffer(320, 180, 256);
        final var areas = PagesPreviewExample.run(folder.toFile(), new RecordingBackend().getTextureStore(), commands);

        assertEquals(new PageArea(120, 56, 128, 20), areas.get(1));
        assertEquals(new PageArea(96, 128, 128, 20), areas.get(4));
        assertTrue(commands.size() > 0);
        assertArrayEquals(before, Files.readAllBytes(folder.resolve(PagesPreviewExample.MENU)));
    }
}
