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

import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The tile map of {@link DebugTilesExample}: a cell of every kind (REQ-DEBUG-005, ADR-0431).
 *
 * <p>
 * The map is {@value #WIDTH} by {@value #HEIGHT} tiles of one meter over a tileset of eight tiles: rock
 * ({@link #ROCK}, solid), a one-way tile ({@link #ONE_WAY}), a tile solid on its left and bottom sides
 * ({@link #SIDED}), the slope of 1:1 ({@link #RISE}), the steep slope {@code (0, 2)} ({@link #STEEP}), the slope
 * {@code (-1, 1)} without floor on its left half ({@link #STEEP_TOP}), a tile solid on its right and top sides
 * ({@link #SIDED_OTHER}, placed flipped) and a tile of the mark {@link #LAVA} ({@link #MARKED}); the cell
 * {@code (1, 1)} has the own marks {@link #HURT} and {@link #SPIKES}.
 * </p>
 *
 * @since 11.0.0
 */
final class DebugTilesMap
{
    /** Id of the tileset sheet. */
    static final ResourceKey TILES = new ResourceKey("tiles/debug");
    /** Width of the map in tiles. */
    static final int WIDTH = 6;
    /** Height of the map in tiles. */
    static final int HEIGHT = 4;
    /** The solid tile. */
    static final int ROCK = 0;
    /** The one-way tile. */
    static final int ONE_WAY = 1;
    /** The tile solid on its left and bottom sides. */
    static final int SIDED = 2;
    /** The slope of 1:1. */
    static final int RISE = 3;
    /** The steep slope, {@code (0, 2)}, its line clipped at the top of its cell. */
    static final int STEEP = 4;
    /** The slope {@code (-1, 1)}, without floor on its left half. */
    static final int STEEP_TOP = 5;
    /** The tile solid on its right and top sides. */
    static final int SIDED_OTHER = 6;
    /** The tile with the mark {@link #LAVA}. */
    static final int MARKED = 7;
    /** The mark of a hurting cell. */
    static final int HURT = 0;
    /** The mark of the tile {@link #MARKED}. */
    static final int LAVA = 1;
    /** The mark of a cell of spikes. */
    static final int SPIKES = 3;
    /** The names of the marks. */
    static final String[] MARK_NAMES =
    {
        "HURT", "LAVA", null, "SPIKES"
    };

    /** Column of the cell with own marks. */
    private static final int MARKS_COLUMN = 1;
    /** Row of the cells with marks. */
    private static final int MARKS_ROW = 1;
    /** Column of the tile with a mark. */
    private static final int MARKED_COLUMN = 2;
    /** Row of the tile solid on its right and top sides. */
    private static final int SIDED_ROW = 2;
    /** Height of the high slope, in tiles. */
    private static final double HIGH = 2.0;

    /**
     * Private constructor.
     */
    private DebugTilesMap()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Sets the tiles of the tileset and fills the map, a cell of every kind.
     *
     * @param map The map, {@value #WIDTH} by {@value #HEIGHT} tiles over the tileset of eight tiles.
     * @return The marks of its cells, with the own marks of its cell {@code (1, 1)}.
     */
    static TileMarks build(TileMap map)
    {
        final Tileset tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setCollision(ONE_WAY, TileCollision.ONE_WAY);
        tileset.setSides(SIDED, TileSides.LEFT | TileSides.BOTTOM);
        tileset.setSlope(RISE, 0.0, 1.0);
        tileset.setSlope(STEEP, 0.0, HIGH);
        tileset.setSlope(STEEP_TOP, -1.0, 1.0);
        tileset.setSides(SIDED_OTHER, TileSides.RIGHT | TileSides.TOP);
        tileset.setMarks(MARKED, 1 << LAVA);
        map.set(0, 0, ROCK);
        map.set(1, 0, ONE_WAY);
        map.set(2, 0, SIDED);
        map.set(RISE, 0, RISE);
        map.set(STEEP, 0, STEEP);
        map.set(STEEP_TOP, 0, STEEP_TOP);
        map.set(0, 1, RISE, TileOrientation.FLIP_HORIZONTAL);
        map.set(MARKED_COLUMN, MARKS_ROW, MARKED);
        map.set(0, SIDED_ROW, SIDED_OTHER, TileOrientation.FLIP_HORIZONTAL);
        final TileMarks marks = new TileMarks(map);
        marks.set(MARKS_COLUMN, MARKS_ROW, 1 << HURT | 1 << SPIKES);
        return marks;
    }
}
