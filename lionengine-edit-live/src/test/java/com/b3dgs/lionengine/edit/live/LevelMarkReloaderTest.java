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
package com.b3dgs.lionengine.edit.live;

import static com.b3dgs.lionengine.edit.level.LevelFiles.level;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.level.LevelFiles;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * Tests of {@link LevelReloader} with the marks and the markers of a level (REQ-EDIT-015, ADR-0436).
 */
final class LevelMarkReloaderTest
{
    /** Index of the tile layer. */
    private static final int GROUND = 0;
    /** Index of the object layer with the markers. */
    private static final int THINGS = 1;
    /** Index of the empty object layer. */
    private static final int MARKERS = 2;
    /** A mark mask. */
    private static final int MASK = 5;

    /**
     * Returns the groups of a document.
     *
     * @param document The document.
     * @return The groups of its revision.
     */
    private static LevelEdits edits(EditDocument document)
    {
        return new LevelEdits(document.getRoot());
    }

    /**
     * The live reloader gives the changed marks to the game, cell by cell, and a checkpoint added with the level; a
     * layer that gains its first marks is refused, nothing changed.
     */
    @Test
    void testReloader()
    {
        final EditDocument document = LevelFiles.open(LevelFiles.MARKED_FILE);
        final World world = new World();
        final Marks game = new Marks();
        final LevelReloader reloader = new LevelReloader(LevelFiles.KEY,
                                                         level(document),
                                                         new long[0],
                                                         null,
                                                         world,
                                                         game);
        document.apply(edits(document).setMarks(GROUND,
                                                List.of(new LevelEdits.Mark(1, 0, 0), new LevelEdits.Mark(2, 2, MASK))));
        final LevelCheckpoint added = new LevelCheckpoint("end", new LevelArea(0.0, 0.0, 1.0, 1.0), 0.5, 0.5, 2);
        document.apply(edits(document).addCheckpoint(MARKERS, added));

        reloader.reload(document);

        assertEquals(List.of("ground 1 0 0", "ground 2 2 5"), game.marks);
        assertEquals(added, ((ObjectLayer) game.level.layers().get(MARKERS)).checkpoints().get(0));
        assertEquals(1, ((ObjectLayer) game.level.layers().get(THINGS)).exits().size());

        final EditDocument plain = LevelFiles.open();
        final LevelReloader other = new LevelReloader(LevelFiles.KEY,
                                                      level(plain),
                                                      new long[0],
                                                      LevelFiles.PROPERTIES,
                                                      world,
                                                      game);
        plain.apply(edits(plain).setMarks(GROUND, List.of(new LevelEdits.Mark(0, 0, 1))));
        assertThrows(IllegalArgumentException.class, () -> other.reload(plain));
        assertFalse(((TileLayer) other.getLevel().layers().get(GROUND)).hasMarks());

        final long[] none = new long[0];
        assertArrayEquals(none, reloader.getObjects());
    }

    /**
     * A game that records the marks set.
     */
    private static final class Marks implements LevelGame
    {
        /** The marks set, as {@code layer tx ty marks}. */
        private final List<String> marks = new ArrayList<>();
        /** The level given. */
        private Level level;

        /**
         * Creates the game.
         */
        Marks()
        {
            super();
        }

        @Override
        public void setCell(String layer, int tx, int ty, int tile, int orientation)
        {
            // No cell changes in these tests.
        }

        @Override
        public void setMarks(String layer, int tx, int ty, int mask)
        {
            marks.add(layer + " " + tx + " " + ty + " " + mask);
        }

        @Override
        public long[] build(Level built)
        {
            return new long[0];
        }

        @Override
        public void setLevel(Level shown, long[] objects)
        {
            level = shown;
        }
    }
}
