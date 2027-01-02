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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileLayoutView;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileShadows;

/**
 * An isometric map: the ground with its hills, and what stands on it.
 *
 * @since 11.0.0
 */
final class Town implements CostGrid
{
    /** Cells of a side. */
    static final int SIZE = 12;
    /** Width of a cell, in pixels. */
    static final int CELL_WIDTH = 40;
    /** Height of a cell, in pixels. */
    static final int CELL_HEIGHT = 20;
    /** Earth under a cell, in pixels. */
    static final int EARTH = 8;

    /** The ground, a digit being the height and the tile, rows from the top. */
    private static final String GROUND_MAP = """
        000000000000
        000001110000
        000012221000
        000012321000
        000012221000
        000001110000
        000000000000
        000000000000
        000000011000
        000000011000
        000000000000
        000000000000
        """;
    /** What stands on the ground at first, rows from the top. */
    private static final String THINGS_MAP = """
        f.f......f.f
        ..........f.
        .h..........
        .....t......
        .h..........
        .......f....
        ............
        ..hh...t....
        ............
        .f......f...
        .ff...h...h.
        f.f.........
        """;
    /** Names of what stands on the ground, in the order of the image. */
    private static final String NAMES = "thf";
    /** Height of the walls that stop the light, by thing, in pixels. */
    private static final int[] WALLS =
    {
        30, 16, 10
    };

    /** The ground. */
    private final TileMap ground;
    /** What stands on it. */
    private final TileMap things;
    /** The places of the cells. */
    private final IsometricLayout layout = new IsometricLayout(SIZE, SIZE, CELL_WIDTH, CELL_HEIGHT);
    /** The drawing of the ground. */
    private final TileLayoutView groundView;
    /** The drawing of what stands on it. */
    private final TileLayoutView thingsView;
    /** The shadows. */
    private final TileShadows shadows;
    /** The hills. */
    private final TileHeights heights;

    /**
     * Creates the map.
     *
     * @param sheets The images.
     * @param groundId The images of the ground.
     * @param thingsId The images of what stands on it.
     */
    Town(SheetGroup sheets, ResourceKey groundId, ResourceKey thingsId)
    {
        super();

        ground = new TileMap(sheets, groundId, SIZE, SIZE);
        things = new TileMap(sheets, thingsId, SIZE, SIZE);
        final int[] steps = new int[SIZE * SIZE];
        for (int cell = 0; cell < steps.length; cell++)
        {
            final int tx = cell % SIZE;
            final int ty = cell / SIZE;
            final int place = (SIZE - 1 - ty) * (SIZE + 1) + tx;
            steps[cell] = Character.digit(GROUND_MAP.charAt(place), SIZE);
            final boolean odd = (tx + ty) % 2 == 1;
            final int low = odd ? 1 : 0;
            ground.set(tx, ty, steps[cell] > 1 ? steps[cell] : low);
            final int thing = NAMES.indexOf(THINGS_MAP.charAt(place));
            if (thing >= 0)
            {
                things.set(tx, ty, thing);
            }
        }
        heights = new TileHeights(SIZE, SIZE, EARTH, steps);
        ground.getTileset().setImageOffset(0, -EARTH);
        things.setLayer(1);
        groundView = new TileLayoutView(ground, layout);
        groundView.setHeights(heights);
        thingsView = new TileLayoutView(things, layout);
        thingsView.setHeights(heights);
        thingsView.setDepthSorted(true);
        for (int thing = 0; thing < WALLS.length; thing++)
        {
            things.getTileset().setCollision(thing, TileCollision.SOLID);
        }
        shadows = new TileShadows(thingsView, WALLS[0]);
        for (int thing = 1; thing < WALLS.length; thing++)
        {
            shadows.setWallHeight(thing, WALLS[thing]);
        }
    }

    /**
     * Changes what stands on a cell: nothing, a tower, a house, a tree, then nothing again.
     *
     * @param tx The column.
     * @param ty The row.
     */
    void change(int tx, int ty)
    {
        if (things.isEmpty(tx, ty))
        {
            things.set(tx, ty, 0);
        }
        else if (things.get(tx, ty) == WALLS.length - 1)
        {
            things.clear(tx, ty);
        }
        else
        {
            things.set(tx, ty, things.get(tx, ty) + 1);
        }
    }

    /**
     * Returns the cell at a place of the image, the hills being in front of what is behind.
     *
     * @param px The place, in pixels of the map.
     * @param py The place, in pixels of the map, up.
     * @return The cell, or {@link com.b3dgs.lionengine.tilemap.TileLayout#NONE}.
     */
    int getCellAt(double px, double py)
    {
        return groundView.getCellAt(px, py);
    }

    /**
     * Returns the places of the cells.
     *
     * @return The layout.
     */
    IsometricLayout getLayout()
    {
        return layout;
    }

    /**
     * Returns the height of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The height, in pixels.
     */
    int getPixels(int tx, int ty)
    {
        return heights.getPixels(tx, ty);
    }

    /**
     * Returns the layer of a walker.
     *
     * @param feet The place of its feet on a flat ground, in pixels of the map, up.
     * @return The layer.
     */
    int getLayerAt(double feet)
    {
        return thingsView.getLayerAt(feet);
    }

    /**
     * Returns the layer over everything.
     *
     * @return The layer.
     */
    int getTopLayer()
    {
        return things.getLayer() + thingsView.getLayerCount();
    }

    /**
     * Draws the map.
     *
     * @param commands The commands of the frame.
     * @param x The left edge of the frame, in pixels of the map.
     * @param y The bottom edge of the frame, in pixels of the map, up.
     */
    void render(CommandBuffer commands, int x, int y)
    {
        groundView.render(commands, x, y, DemoKit.WIDTH, DemoKit.HEIGHT);
        thingsView.render(commands, x, y, DemoKit.WIDTH, DemoKit.HEIGHT);
    }

    /**
     * Returns the shadows.
     *
     * @return The shadows.
     */
    TileShadows getShadows()
    {
        return shadows;
    }

    /**
     * Releases the maps.
     */
    void close()
    {
        ground.close();
        things.close();
    }

    @Override
    public int getWidth()
    {
        return SIZE;
    }

    @Override
    public int getHeight()
    {
        return SIZE;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        return things.isEmpty(x, y);
    }

    @Override
    public double getCost(int x, int y)
    {
        return 1.0 + heights.getSteps(x, y);
    }
}
