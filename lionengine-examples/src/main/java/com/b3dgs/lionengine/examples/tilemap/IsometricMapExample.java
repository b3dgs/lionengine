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
package com.b3dgs.lionengine.examples.tilemap;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileLayoutView;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A small isometric town: ground with a hill, buildings placed and removed while the game runs, the cell under the
 * pointer, and a walker hidden by the buildings in front of it (REQ-MAP-026, ADR-0610).
 *
 * <p>
 * The game keeps two ordinary maps of the same size, the ground and the buildings, and one {@link IsometricLayout} that
 * tells where each cell is drawn. A {@link TileLayoutView} draws each map through it. The view of the buildings is
 * sorted by depth ({@link TileLayoutView#setDepthSorted(boolean)}), so the walker is drawn in the layer its feet are
 * at: over the buildings behind, under those in front. The hill raises the cells of both views
 * ({@link TileLayoutView#setHeight(int, int, int)}), and the picking follows it.
 * </p>
 *
 * <p>
 * The rules of the game stay on the grid: {@link #build(int, int, int)} is one {@link TileMap#set(int, int, int)}, and
 * the walker moves in cells, its place on the image being the one of the layout.
 * </p>
 *
 * @since 11.0.0
 */
public final class IsometricMapExample
{
    /** Columns and rows of the town. */
    public static final int SIZE = 8;
    /** Pixels the hill is raised by. */
    public static final int HILL = ShapedTiles.EARTH;
    /** First column and first row of the hill. */
    public static final int HILL_START = 4;
    /** Last column and last row of the hill. */
    public static final int HILL_END = 6;
    /** Tile of a house. */
    public static final int HOUSE = 0;
    /** Tile of a tower. */
    public static final int TOWER = 1;
    /** Width of the view in pixels: the whole town. */
    public static final int WIDTH = ShapedTiles.DIAMOND_WIDTH * SIZE;
    /** Height of the view in pixels: the whole town, its hill and its buildings. */
    public static final int HEIGHT = ShapedTiles.DIAMOND_HEIGHT * SIZE
                                     + ShapedTiles.EARTH
                                     + ShapedTiles.BUILDING_HEIGHT;

    /** The row of the road. */
    private static final int ROAD = 2;
    /** Half. */
    private static final double HALF = 0.5;

    /** The ground. */
    private final TileMap ground;
    /** The buildings. */
    private final TileMap buildings;
    /** Where the cells are drawn. */
    private final IsometricLayout layout = new IsometricLayout(SIZE,
                                                               SIZE,
                                                               ShapedTiles.DIAMOND_WIDTH,
                                                               ShapedTiles.DIAMOND_HEIGHT);
    /** Draws the ground. */
    private final TileLayoutView groundView;
    /** Draws the buildings. */
    private final TileLayoutView buildingView;
    /** The image of the walker. */
    private final SpriteSheet walker;
    /** The column of the walker, in cells, fractional while it walks. */
    private double walkerX;
    /** The row of the walker, in cells, fractional while it walks. */
    private double walkerY;

    /**
     * Creates the town, without any building, the walker at the start of the road.
     *
     * @param group The group that takes the tiles, from {@link ShapedTiles#createGroup}, released by the caller.
     */
    public IsometricMapExample(SheetGroup group)
    {
        super();

        ShapedTiles.add(group,
                        ShapedTiles.GROUND,
                        ShapedTiles.DIAMOND_WIDTH,
                        ShapedTiles.DIAMOND_HEIGHT + ShapedTiles.EARTH);
        ShapedTiles.add(group, ShapedTiles.BUILDINGS, ShapedTiles.DIAMOND_WIDTH, ShapedTiles.BUILDING_HEIGHT);
        walker = ShapedTiles.add(group, ShapedTiles.WALKER, ShapedTiles.WALKER_WIDTH, ShapedTiles.WALKER_HEIGHT);

        // #region isometric-map
        ground = new TileMap(group, ShapedTiles.GROUND, SIZE, SIZE);
        buildings = new TileMap(group, ShapedTiles.BUILDINGS, SIZE, SIZE);
        ground.getTileset().setImageOffset(0, -ShapedTiles.EARTH);
        groundView = new TileLayoutView(ground, layout);
        buildingView = new TileLayoutView(buildings, layout);
        buildings.setLayer(1);
        buildingView.setDepthSorted(true);
        // #endregion isometric-map
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                ground.set(tx, ty, ty == ROAD ? 1 : 0);
            }
        }
        for (int ty = HILL_START; ty <= HILL_END; ty++)
        {
            for (int tx = HILL_START; tx <= HILL_END; tx++)
            {
                groundView.setHeight(tx, ty, HILL);
                buildingView.setHeight(tx, ty, HILL);
            }
        }
        setWalker(HALF, ROAD + HALF);
    }

    /**
     * Places a building on a cell, over the one it had.
     *
     * @param tx The column.
     * @param ty The row.
     * @param building {@link #HOUSE} or {@link #TOWER}, {@link TileMap#EMPTY} to remove it.
     */
    public void build(int tx, int ty, int building)
    {
        buildings.set(tx, ty, building);
    }

    /**
     * Moves the walker.
     *
     * @param gx The column of its feet, in cells, {@code 0.5} at the middle of the first one.
     * @param gy The row of its feet, in cells.
     */
    public void setWalker(double gx, double gy)
    {
        walkerX = gx;
        walkerY = gy;
    }

    /**
     * Returns the cell under the pointer.
     *
     * @param x The horizontal position in the view, in pixels.
     * @param y The vertical position in the view, in pixels, Y down as a pointer gives it.
     * @return The cell, {@link TileLayout#NONE} outside the town; its column and row from {@link #getLayout()}.
     */
    public int pick(double x, double y)
    {
        // #region isometric-pick
        return groundView.getCellAt(x, HEIGHT - ShapedTiles.EARTH - y);
        // #endregion isometric-pick
    }

    /**
     * Draws the town and the walker.
     *
     * @param commands The commands of the frame.
     */
    public void render(CommandBuffer commands)
    {
        groundView.render(commands, 0, -ShapedTiles.EARTH, WIDTH, HEIGHT);
        buildingView.render(commands, 0, -ShapedTiles.EARTH, WIDTH, HEIGHT);
        final double feet = layout.toPixelY(walkerX, walkerY);
        walker.draw(commands, 0)
              .position((float) (layout.toPixelX(walkerX, walkerY) - ShapedTiles.WALKER_WIDTH * HALF),
                        (float) (HEIGHT - ShapedTiles.EARTH - feet - ShapedTiles.WALKER_HEIGHT))
              .layer(buildingView.getLayerAt(feet));
    }

    /**
     * Returns the layout of the town.
     *
     * @return The layout.
     */
    public TileLayout getLayout()
    {
        return layout;
    }

    /**
     * Closes the maps.
     */
    public void close()
    {
        ground.close();
        buildings.close();
    }
}
