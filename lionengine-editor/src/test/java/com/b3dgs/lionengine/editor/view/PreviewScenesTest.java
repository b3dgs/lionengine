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
package com.b3dgs.lionengine.editor.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the refusals of the table of the views: a format without view, a view the render backend cannot draw
 * (ADR-0469). The views themselves are created through it by the tests of the pictures and of the tabs.
 */
final class PreviewScenesTest
{
    /** The files of the examples the theme needs, the theme first. */
    private static final List<String> THEME = List.of("raster/theme/day.json",
                                                      "raster/theme/day-hills.json",
                                                      "raster/tiles-palette.png",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png",
                                                      "graphics/water/pond.json");
    /** The examples. */
    private static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples");

    /**
     * Test the formats refused, and a theme with a gradation over textures without raster resources.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRefused(@TempDir Path folder) throws IOException
    {
        final Path strings = folder.resolve("en.json");
        Files.writeString(strings,
                          "{\"format\": \"lionengine.strings\", \"version\": 1, \"language\": \"en\", \"strings\": {}}");
        for (final String name : THEME)
        {
            Files.createDirectories(folder.resolve(name).getParent());
            Files.copy(new File(EXAMPLES, name).toPath(), folder.resolve(name));
        }
        final EditorRegistry registry = EditorLauncher.createRegistry();
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        final EditDocument text = workspace.open(strings.toFile());
        final EditDocument theme = workspace.open(folder.resolve(THEME.get(0)).toFile());
        final Resources resources = workspace.getResources(strings.toFile());
        final TextureStore textures = new PlainTextures();

        assertFalse(PreviewScenes.has(registry, null));
        assertFalse(PreviewScenes.has(registry, StringTable.FORMAT));
        assertTrue(PreviewScenes.has(registry, ThemeLoader.FORMAT));
        assertThrows(IllegalArgumentException.class,
                     () -> PreviewScenes.create(null, registry, resources, textures, 1, 1));
        assertEquals("No view of the format " + StringTable.FORMAT,
                     assertThrows(IllegalArgumentException.class,
                                  () -> PreviewScenes.create(text, registry, resources, textures, 1, 1)).getMessage());
        assertEquals(UnsupportedOperationException.class,
                     assertThrows(IllegalArgumentException.class,
                                  () -> PreviewScenes.create(theme, registry, resources, textures, 320, 240)).getCause()
                                                                                                             .getClass());
    }

    /**
     * Textures without raster resources.
     */
    private static final class PlainTextures implements TextureStore
    {
        /** The last texture. */
        private int last;

        /**
         * Creates the textures.
         */
        PlainTextures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            last++;
            return last;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to prepare
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release
        }
    }
}
