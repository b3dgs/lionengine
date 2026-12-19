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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.StageMap;

/**
 * Test of the {@link LevelToolsExample}: each tool of the level tab applied to the meadow without a window and undone,
 * the stage map with and without the exit, and a picture of the meadow imported cell for cell (REQ-EDIT-015,
 * REQ-EDIT-016).
 */
final class LevelToolsExampleTest
{
    /** Folder of the resources of the examples. */
    private static final String EXAMPLES = "/com/b3dgs/lionengine/examples/";
    /** Files of the project. */
    private static final List<String> FILES = List.of(LevelToolsExample.LEVEL,
                                                      LevelToolsExample.TILESET,
                                                      "tutorial/platformer/images/tiles.png",
                                                      LevelPreviewExample.CRATE,
                                                      "editor/particles/dust.json",
                                                      "graphics/background/valley.json",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png",
                                                      "editor/hero.json",
                                                      "editor/hero.png");
    /** The cells of the meadow: 8 by 3. */
    private static final int CELLS = 24;
    /** The groups of the tools: brush, block, marks, entry, checkpoint, exit. */
    private static final int GROUPS = 6;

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
        try (InputStream input = LevelToolsExampleTest.class.getResourceAsStream(EXAMPLES + path))
        {
            Files.copy(input, target);
        }
    }

    /**
     * Each tool applied and undone, the document the file again; the stage map of one level with its exit, then
     * without; the picture imported, every cell found with the tile and the orientation of the meadow.
     *
     * @param folder The project folder.
     * @throws IOException If a file fails.
     */
    @Test
    void testTools(@TempDir Path folder) throws IOException
    {
        for (final String path : FILES)
        {
            copy(path, folder.resolve(path.startsWith("editor/hero") ? path.substring("editor/".length()) : path));
        }

        final LevelToolsExample.Result result = LevelToolsExample.run(folder.toFile());

        assertTrue(result.brushed() > 0);
        assertEquals(GROUPS, result.groups());
        assertTrue(result.undone());
        assertEquals(1, result.linked().getNodes().size());
        assertEquals(1, result.linked().getEdges().size());
        assertEquals("east", result.linked().getEdges().get(0).exit());
        assertEquals(List.of(), result.linked().getProblems());
        assertEquals(List.of(new StageMap.Issue(LevelToolsExample.LEVEL, StageMap.NO_EXIT)),
                     result.unlinked().getProblems());
        final List<String> missing = new ArrayList<>();
        result.imported().notFound().forEach(cell -> missing.add(cell.toString()));
        assertEquals(List.of(), missing);
        assertEquals(folder.resolve(LevelToolsExample.IMPORTED).toFile().getAbsoluteFile().toPath().normalize(),
                     result.imported().level().getAbsoluteFile().toPath().normalize());
        assertEquals(CELLS, result.same());
        final int offered = LevelToolsExample.assist(folder.toFile());
        assertTrue(offered > 0, () -> String.valueOf(offered));
    }
}
