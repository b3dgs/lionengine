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
package com.b3dgs.lionengine.examples.debug;

import java.util.List;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The level model of {@link DebugTilesExample}: one object layer with a marker of every family, in meters from the
 * origin of the level, Y up: a rectangle, a polygon, a polyline and a point, an entry, a checkpoint and an exit
 * (REQ-DEBUG-005, ADR-0431).
 *
 * @since 11.0.0
 */
final class DebugTilesLevel
{
    /** Name of the entry, and the entry the exit leads to. */
    private static final String START = "START";
    /** Width of the level, in tiles. */
    private static final int WIDTH = 16;
    /** Height of the level, in tiles. */
    private static final int HEIGHT = 12;

    /**
     * Private constructor.
     */
    private DebugTilesLevel()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the level.
     *
     * @return The level, {@value #WIDTH} by {@value #HEIGHT} tiles of one meter.
     */
    static Level create()
    {
        final ObjectLayer objects = new ObjectLayer("objects",
                                                    List.of(),
                                                    Markers.SHAPES,
                                                    List.of(new LevelEntry(START, 1.0, 1.0)),
                                                    List.of(Markers.CHECKPOINT),
                                                    List.of(Markers.EXIT));
        return new Level(WIDTH, HEIGHT, 1.0, List.of(objects), null, null);
    }

    /**
     * The shapes, the checkpoint and the exit of the level.
     */
    private static final class Markers
    {
        /** The checkpoint. */
        private static final LevelCheckpoint CHECKPOINT = new LevelCheckpoint("GATE",
                                                                              new LevelArea(10.0, 2.0, 2.0, 3.0),
                                                                              11.0,
                                                                              1.5,
                                                                              2);
        /** The exit. */
        private static final LevelExit EXIT = new LevelExit("WARP",
                                                            new LevelArea(13.0, 0.0, 1.0, 2.0),
                                                            new ResourceKey("levels/next.json"),
                                                            START,
                                                            Transition.FADE);
        /** The shapes: a rectangle, a polygon, a polyline and a point. */
        private static final List<LevelShape> SHAPES =
                List.of(new LevelShape("ZONE", LevelShape.Kind.RECTANGLE, List.of(2.0, 3.0, 4.0, 2.0)),
                        new LevelShape("TRIANGLE", LevelShape.Kind.POLYGON, List.of(1.0, 1.0, 3.0, 1.0, 2.0, 3.0)),
                        new LevelShape("PATROL", LevelShape.Kind.POLYLINE, List.of(5.0, 5.0, 7.0, 5.0, 7.0, 7.0)),
                        new LevelShape("SPOT", LevelShape.Kind.POINT, List.of(9.0, 2.0)));

        /**
         * Private constructor.
         */
        private Markers()
        {
            throw new UnsupportedOperationException();
        }
    }
}
