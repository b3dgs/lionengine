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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.live.LevelEdits;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileClasses;

/**
 * Test the brush of the level tab (REQ-EDIT-015, ADR-0437): the pairs learnt from the meadow of the examples, the
 * painted cells filled with tiles of their class or reported, the same cells for the same seed, the cells not painted
 * kept, the refusals.
 */
final class LevelBrushTest
{
    /** The level of the examples. */
    private static final String MEADOW = "level/meadow.json";
    /** The tileset of the meadow. */
    private static final ResourceKey TILESET = new ResourceKey("tilemap/tileset/meadow.json");
    /** The seed. */
    private static final long SEED = 1L;

    /**
     * Returns the meadow of the examples.
     *
     * @return The level.
     * @throws IOException If it cannot be read.
     */
    private static Level meadow() throws IOException
    {
        final byte[] bytes = Files.readAllBytes(AgentProject.EXAMPLES.toPath().resolve(MEADOW));
        return new LevelEdits(new JsonReader().read(bytes, MEADOW).asObject()).getLevel();
    }

    /**
     * Returns the classes of the cells of the ground of the meadow, all kept.
     *
     * @param ground The ground.
     * @return The classes.
     */
    private static int[] kept(TileLayer ground)
    {
        final int[] classes = new int[ground.width() * ground.height()];
        Arrays.fill(classes, LevelBrush.KEEP);
        return classes;
    }

    /**
     * Test the learning and a paint: the solid class painted on two empty cells of the ground, each filled with a
     * solid tile or reported; the same cells with the same seed; nothing painted, nothing changed.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testPaint() throws IOException
    {
        final Level level = meadow();
        final TileLayer ground = (TileLayer) level.layers().get(0);
        try (LevelBrush brush = new LevelBrush(new Resources(new FileProvider(AgentProject.EXAMPLES))))
        {
            assertNull(brush.getAdjacency(TILESET));
            brush.learn(level);
            final TileAdjacency adjacency = brush.getAdjacency(TILESET);
            assertNotNull(adjacency);
            final TileClasses classes = adjacency.getClasses();
            assertTrue(adjacency.getPairs(TileAdjacency.HORIZONTAL) > 0);

            final int solid = classes.classOf(TileClasses.valueOf(1, 0));
            final int[] painted = kept(ground);
            painted[5] = solid;
            painted[6] = solid;
            final LevelBrush.Painted first = brush.paint(level, 0, painted, SEED);
            assertNotNull(first.result());
            assertEquals(2, first.result().getCells());
            assertTrue(first.cells().size() <= 2);
            assertTrue(first.result().getReported() <= 2);
            for (final LevelEdits.Cell cell : first.cells())
            {
                assertEquals(solid, classes.classOf(TileClasses.valueOf(cell.tile(), cell.orientation())));
                assertEquals(0, cell.ty());
                assertTrue(cell.tx() == 5 || cell.tx() == 6);
            }
            assertEquals(first.cells(), brush.paint(level, 0, painted, SEED).cells());

            final LevelBrush.Painted none = brush.paint(level, 0, kept(ground), SEED);
            assertTrue(none.cells().isEmpty());
            assertNull(none.result());

            final int[] any = kept(ground);
            any[0] = LevelBrush.ANY;
            assertNotNull(brush.paint(level, 0, any, SEED).result());

            brush.clear();
            assertNull(brush.getAdjacency(TILESET));
        }
    }

    /**
     * Test the refusals: no level, no resources, a layer that is not a tile layer, classes of another number.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testRefused() throws IOException
    {
        final Level level = meadow();
        assertThrows(IllegalArgumentException.class, () -> new LevelBrush(null));
        try (LevelBrush brush = new LevelBrush(new Resources(new FileProvider(AgentProject.EXAMPLES))))
        {
            assertThrows(IllegalArgumentException.class, () -> brush.learn(null));
            assertThrows(IllegalArgumentException.class, () -> brush.paint(null, 0, new int[0], SEED));
            assertThrows(IllegalArgumentException.class, () -> brush.paint(level, 1, new int[0], SEED));
            assertThrows(IllegalArgumentException.class, () -> brush.paint(level, 2, new int[0], SEED));
            assertThrows(IllegalArgumentException.class, () -> brush.paint(level, 0, new int[1], SEED));
            assertThrows(IllegalArgumentException.class, () -> brush.paint(level, 0, null, SEED));
            assertEquals(List.of(), new LevelBrush.Painted(List.of(), null).cells());
        }
    }
}
