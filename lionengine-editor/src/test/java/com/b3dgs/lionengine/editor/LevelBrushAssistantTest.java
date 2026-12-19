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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Test the assistant of the brush (ADR-0447, issue #1387) over levels of the meadow tileset of the examples: the tiles
 * seen next to the neighbours of a cell offered best first; the pairs never seen; a pair accepted then offered and
 * seen; nothing learnt; the refusals.
 */
final class LevelBrushAssistantTest
{
    /** The tileset of the meadow. */
    private static final ResourceKey TILESET = new ResourceKey("tilemap/tileset/meadow.json");
    /** The value of the tile 0 without orientation. */
    private static final int A = TileClasses.valueOf(0, 0);
    /** The value of the tile 1 without orientation. */
    private static final int B = TileClasses.valueOf(1, 0);
    /** The value of the tile 2 without orientation. */
    private static final int C = TileClasses.valueOf(2, 0);
    /** An empty cell. */
    private static final int E = TileMap.EMPTY;

    /**
     * Returns a level of one tile layer over the meadow tileset, the tiles without orientation.
     *
     * @param width The width.
     * @param height The height.
     * @param tiles The tiles, rows from the bottom.
     * @return The level.
     */
    private static Level level(int width, int height, int... tiles)
    {
        final int[] orientations = new int[tiles.length];
        return new Level(width,
                         height,
                         1.0,
                         List.of(new TileLayer("ground", TILESET, width, height, tiles, orientations)),
                         null,
                         null);
    }

    /**
     * Creates a brush over the resources of the examples.
     *
     * @return The brush, closed by the caller.
     */
    private static LevelBrush brush()
    {
        return new LevelBrush(new Resources(new FileProvider(AgentProject.EXAMPLES)));
    }

    /**
     * Test the offer, the pairs never seen and the accept, after learning the row {@code 0 1 2}.
     */
    @Test
    void testAssistant()
    {
        try (LevelBrush brush = brush())
        {
            brush.learn(level(3, 1, 0, 1, 2));
            final Level edited = level(3, 1, 0, E, 2);

            final List<LevelBrush.TileChoice> offered = brush.suggest(edited, 0, 1, 0);
            assertEquals(List.of(new LevelBrush.TileChoice(B, 1, 2)), offered, "only the tile seen between 0 and 2");
            assertEquals(1, offered.get(0).tile());
            assertEquals(0, offered.get(0).orientation());
            assertTrue(brush.isSeen(edited, 0, 1, 0, B));
            assertFalse(brush.isSeen(edited, 0, 1, 0, C));
            assertFalse(brush.isSeen(edited, 0, 0, 0, A), "0 never seen before an empty cell");
            assertTrue(brush.getUnseen(level(3, 1, 0, 1, 2), 0).isEmpty(), "the level learnt");
            assertEquals(List.of(new LevelBrush.UnseenPair(0, 0, TileAdjacency.HORIZONTAL),
                                 new LevelBrush.UnseenPair(1, 0, TileAdjacency.HORIZONTAL)),
                         brush.getUnseen(edited, 0));

            brush.accept(edited, 0, 1, 0, C);
            assertTrue(brush.isSeen(edited, 0, 1, 0, C), "accepted");
            assertEquals(List.of(new LevelBrush.TileChoice(B, 1, 2), new LevelBrush.TileChoice(C, 1, 2)),
                         brush.suggest(edited, 0, 1, 0));
            assertEquals(1, brush.getAdjacency(TILESET).getCount(TileAdjacency.HORIZONTAL, C, C));

            assertEquals(List.of(new LevelBrush.UnseenPair(0, 0, TileAdjacency.VERTICAL)),
                         brush.getUnseen(level(1, 2, 0, 1), 0),
                         "no column learnt");
            brush.accept(level(1, 2, 0, 1), 0, 0, 1, B);
            assertTrue(brush.getUnseen(level(1, 2, 0, 1), 0).isEmpty());
        }
    }

    /**
     * Test a cell without neighbour (the values seen, by their cells), nothing learnt, and the refusals.
     */
    @Test
    void testAlone()
    {
        try (LevelBrush brush = brush())
        {
            final Level single = level(1, 1, E);
            assertTrue(brush.suggest(single, 0, 0, 0).isEmpty(), "nothing learnt");
            assertFalse(brush.isSeen(single, 0, 0, 0, A));
            assertEquals(1, brush.getUnseen(level(2, 1, 0, 1), 0).size());

            brush.learn(level(3, 1, 0, 1, 1));
            assertEquals(List.of(new LevelBrush.TileChoice(B, 2, 2), new LevelBrush.TileChoice(A, 1, 1)),
                         brush.suggest(single, 0, 0, 0));
            assertTrue(brush.isSeen(single, 0, 0, 0, C), "no neighbour, no pair");

            assertThrows(IllegalArgumentException.class, () -> brush.suggest(single, 0, 1, 0));
            assertThrows(IllegalArgumentException.class, () -> brush.suggest(single, 0, 0, -1));
            assertThrows(IllegalArgumentException.class, () -> brush.suggest(single, 1, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> brush.isSeen(single, 0, 0, 0, Integer.MAX_VALUE));
            assertThrows(IllegalArgumentException.class, () -> brush.accept(single, 0, 0, 0, -2));
            assertThrows(IllegalArgumentException.class, () -> brush.getUnseen(null, 0));
        }
    }
}
