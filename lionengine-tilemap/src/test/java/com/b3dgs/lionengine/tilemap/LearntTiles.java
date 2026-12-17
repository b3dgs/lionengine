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
package com.b3dgs.lionengine.tilemap;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The maps of the tests of the learnt tiling and of the blocks (ADR-0434): a tileset of 8 tiles of 1 pixel, maps
 * written as text rows, and their tilesets given the same properties.
 *
 * <p>
 * Tiles: {@link #ROCK} and {@link #GRASS} solid, {@link #SKY} and {@link #CLOUD} without collision, {@link #PLANK}
 * one-way, {@link #HILL} a slope from {@code 0} to {@code 1}, {@link #WALL} sided on its left, {@link #SPIKE} without
 * collision but marked.
 * </p>
 */
final class LearntTiles
{
    /** Key of the tileset image. */
    static final ResourceKey IMAGE = new ResourceKey("tiles/learnt.png");
    /** Id of the tileset sheet. */
    static final ResourceKey TILES = new ResourceKey("tiles/learnt");
    /** Id of another sheet. */
    static final ResourceKey OTHER = new ResourceKey("tiles/other");
    /** Tiles of the tileset. */
    static final int COUNT = 8;
    /** A solid tile. */
    static final int ROCK = 0;
    /** Another solid tile. */
    static final int GRASS = 1;
    /** A tile without collision. */
    static final int SKY = 2;
    /** Another tile without collision. */
    static final int CLOUD = 3;
    /** A one-way tile. */
    static final int PLANK = 4;
    /** A slope tile. */
    static final int HILL = 5;
    /** A sided tile. */
    static final int WALL = 6;
    /** A marked tile. */
    static final int SPIKE = 7;
    /** The mark of the spike. */
    static final int HURT = 1 << 3;

    /** The group of the sheets. */
    private final SheetGroup group;
    /** The maps created, closed by {@link #close()}. */
    private final List<TileMap> maps = new ArrayList<>();

    /**
     * Creates the sheets of the tests.
     */
    LearntTiles()
    {
        super();

        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(COUNT, 1, new int[COUNT]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        group.add(OTHER, IMAGE, new SheetGrid(1, 1));
    }

    /**
     * Creates a map from rows of text, the top row first: {@code .} for an empty cell, else the tile and {@code h} for
     * the horizontal flip, the cells separated by spaces.
     *
     * @param rows The rows, the top row first.
     * @return The map, its tileset given the properties of the tests.
     */
    TileMap map(String... rows)
    {
        return map(TILES, rows);
    }

    /**
     * Creates a map of a sheet from rows of text, the top row first.
     *
     * @param id The sheet.
     * @param rows The rows, the top row first.
     * @return The map, its tileset given the properties of the tests.
     */
    TileMap map(ResourceKey id, String... rows)
    {
        final int width = rows[0].split(" ").length;
        final TileMap map = new TileMap(group, id, width, rows.length);
        configure(map.getTileset());
        for (int i = 0; i < rows.length; i++)
        {
            final String[] cells = rows[i].split(" ");
            final int ty = rows.length - 1 - i;
            for (int tx = 0; tx < width; tx++)
            {
                final String cell = cells[tx];
                if (!".".equals(cell))
                {
                    final boolean flipped = cell.endsWith("h");
                    final int tile = Integer.parseInt(flipped ? cell.substring(0, cell.length() - 1) : cell);
                    map.set(tx, ty, tile, flipped ? TileOrientation.FLIP_HORIZONTAL : TileOrientation.NONE);
                }
            }
        }
        maps.add(map);
        return map;
    }

    /**
     * Writes the rows of a map as text, the top row first.
     *
     * @param map The map.
     * @return The rows.
     */
    static String text(TileMap map)
    {
        final StringBuilder text = new StringBuilder();
        for (int ty = map.getHeight() - 1; ty >= 0; ty--)
        {
            for (int tx = 0; tx < map.getWidth(); tx++)
            {
                if (tx > 0)
                {
                    text.append(' ');
                }
                final int tile = map.get(tx, ty);
                text.append(tile == TileMap.EMPTY ? "." : String.valueOf(tile));
                if (map.getOrientation(tx, ty) == TileOrientation.FLIP_HORIZONTAL)
                {
                    text.append('h');
                }
            }
            text.append('\n');
        }
        return text.toString();
    }

    /**
     * Gives a tileset the properties of the tests.
     *
     * @param tileset The tileset.
     */
    static void configure(Tileset tileset)
    {
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setCollision(GRASS, TileCollision.SOLID);
        tileset.setCollision(PLANK, TileCollision.ONE_WAY);
        tileset.setSlope(HILL, 0.0, 1.0);
        tileset.setSides(WALL, TileSides.LEFT);
        tileset.setMarks(SPIKE, HURT);
    }

    /**
     * Closes the maps and releases the group.
     */
    void close()
    {
        for (final TileMap map : maps)
        {
            if (!map.isClosed())
            {
                map.close();
            }
        }
        group.release();
    }
}
