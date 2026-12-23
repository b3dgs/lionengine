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
package com.b3dgs.lionengine.editor.view.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * Test the picking and the moves of the entries, checkpoints and exits of the level tab (REQ-EDIT-015, ADR-0436).
 */
final class PlaceHitsTest
{
    /** A level of two object layers with places. */
    private static final String LEVEL = """
                                        {"format": "lionengine.level", "version": 1, "width": 10, "height": 4,
                                         "layers": [
                                          {"name": "back", "objects": [],
                                           "entries": [{"name": "low", "point": [1.0, 1.0]}]},
                                          {"name": "front", "objects": [],
                                           "entries": [{"name": "start", "point": [1.0, 1.0]}],
                                           "checkpoints": [{"name": "middle", "area": [4.0, 0.0, 2.0, 3.0],
                                                            "restart": [4.5, 1.0], "order": 0}],
                                           "exits": [{"name": "east", "area": [5.0, 0.0, 2.0, 2.0],
                                                      "level": "a.json", "entry": "start"}]}]}
                                        """;
    /** The tolerance of a pick. */
    private static final double TOLERANCE = 0.25;
    /** Precision of a position. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Returns the level of the test.
     *
     * @return The level.
     */
    private static Level level()
    {
        return LevelReader.read(new JsonReader().read(LEVEL.getBytes(StandardCharsets.UTF_8), "level.json"),
                                null,
                                null);
    }

    /**
     * Test the pick: the upper layer first; a point near an entry or a restart point; inside an exit before a
     * checkpoint; nothing elsewhere.
     */
    @Test
    void testPick()
    {
        final Level level = level();
        assertEquals(new PlaceItem(LevelTool.ENTRY, 1, 0), PlaceHits.pick(level, 1.1, 0.9, TOLERANCE));
        assertEquals(new PlaceItem(LevelTool.CHECKPOINT, 1, 0), PlaceHits.pick(level, 4.6, 1.0, TOLERANCE));
        assertEquals(new PlaceItem(LevelTool.EXIT, 1, 0), PlaceHits.pick(level, 5.5, 1.5, TOLERANCE));
        assertEquals(new PlaceItem(LevelTool.CHECKPOINT, 1, 0), PlaceHits.pick(level, 4.2, 2.5, TOLERANCE));
        assertNull(PlaceHits.pick(level, 8.0, 3.0, TOLERANCE));
        assertEquals("low", new PlaceItem(LevelTool.ENTRY, 0, 0).getEntry(level).name());
    }

    /**
     * Test the moves of each kind and the area of a drag.
     */
    @Test
    void testMoves()
    {
        final ObjectLayer front = (ObjectLayer) level().layers().get(1);
        final LevelEntry entry = PlaceHits.move(front.entries().get(0), 1.0, -0.5);
        assertEquals(2.0, entry.x(), EPSILON);
        assertEquals(0.5, entry.y(), EPSILON);
        final LevelCheckpoint checkpoint = PlaceHits.move(front.checkpoints().get(0), 1.0, 1.0);
        assertEquals(new LevelArea(5.0, 1.0, 2.0, 3.0), checkpoint.area());
        assertEquals(5.5, checkpoint.restartX(), EPSILON);
        assertEquals(0, checkpoint.order());
        final LevelExit exit = PlaceHits.move(front.exits().get(0), -1.0, 0.0);
        assertEquals(new LevelArea(4.0, 0.0, 2.0, 2.0), exit.area());
        assertEquals("start", exit.entry());

        assertEquals(new LevelArea(1.0, 2.0, 3.0, 1.0), PlaceHits.area(4.0, 3.0, 1.0, 2.0));
        assertNull(PlaceHits.area(1.0, 1.0, 1.0, 3.0));
        assertNull(PlaceHits.area(1.0, 1.0, 3.0, 1.0));
    }
}
