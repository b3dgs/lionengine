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
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileLayoutView;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileShadows;

/**
 * A small isometric town: ground with a hill, buildings and roads placed and removed while the game runs, the cell
 * under the pointer, a walker hidden by the buildings in front of it, and a night where the buildings cast shadows
 * (REQ-MAP-026, REQ-MAP-029, REQ-MAP-030, REQ-SPRITE-023, ADR-0610, ADR-0628).
 *
 * <p>
 * The game keeps two ordinary maps of the same size, the ground and the buildings, and one {@link IsometricLayout} that
 * tells where each cell is drawn. A {@link TileLayoutView} draws each map through it. The view of the buildings is
 * sorted by depth ({@link TileLayoutView#setDepthSorted(boolean)}), so the walker is drawn in the layer its feet are
 * at: over the buildings behind, under those in front. The hill raises the cells of both views
 * ({@link TileLayoutView#setHeights(TileHeights)}), and the picking follows it.
 * </p>
 *
 * <p>
 * The ground has the auto-tiling rules of a square map ({@link AutoTileRules}): the neighbor to the north of a diamond
 * is up to its right on the image, the one to the east down to its right. A road placed or removed joins its neighbors
 * by itself ({@link #placeRoad(int, int)}).
 * </p>
 *
 * <p>
 * At night ({@link #renderNight(CommandBuffer, float, float)}) a lamp lights the town. The buildings are solid tiles
 * ({@link TileCollision#SOLID}), so {@link TileShadows} gives the lighting their borders, from their foot to their roof
 * by the height of each building, and one placed or removed changes the shadows of the next frame.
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
    /** Pixels the hill is raised by, its middle twice. */
    public static final int HILL = ShapedTiles.EARTH;
    /** First column and first row of the hill. */
    public static final int HILL_START = 4;
    /** Last column and last row of the hill. */
    public static final int HILL_END = 6;
    /** Column and row of the middle of the hill. */
    public static final int HILL_TOP = 5;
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

    /** Color of the night, {@code 0xRRGGBB}. */
    public static final int NIGHT = 0x202848;
    /** Radius of the light of the lamp, in pixels. */
    public static final float LAMP_RADIUS = 140.0F;

    /** Color of the light of the lamp. */
    private static final int LAMP_COLOR = 0xFFD890;
    /** Intensity of the lamp. */
    private static final float LAMP_INTENSITY = 1.5F;
    /** Half length of the source of the lamp, in pixels. */
    private static final float LAMP_SIZE = 2.0F;
    /** Height of the walls of a house, in pixels. */
    private static final int HOUSE_WALL = 16;
    /** Height of the walls of a tower, in pixels. */
    private static final int TOWER_WALL = 24;
    /** The row of the road. */
    private static final int ROAD = 2;
    /** Tile of the grass, alone in its terrain. */
    private static final int GRASS_TILE = 0;
    /** Tile of the road that goes to no side, the first of the roads. */
    private static final int ROAD_TILE = 1;
    /** Terrain of the grass. */
    private static final int GRASS_TERRAIN = 0;
    /** Terrain of the roads. */
    private static final int ROAD_TERRAIN = 1;
    /** The sides a road goes to, in the order of the bits of its tile. */
    private static final int[] SIDES =
    {
        AutoTileRules.NORTH, AutoTileRules.EAST, AutoTileRules.SOUTH, AutoTileRules.WEST
    };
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
    /** The shadows of the buildings. */
    private final TileShadows shadows;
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
        ground.getTileset().setAutoTileRules(createRules());
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                ground.set(tx, ty, ty == ROAD ? ROAD_TILE : GRASS_TILE);
            }
        }
        ground.autoTile();
        // #region isometric-heights
        final int[] steps = new int[SIZE * SIZE];
        for (int ty = HILL_START; ty <= HILL_END; ty++)
        {
            for (int tx = HILL_START; tx <= HILL_END; tx++)
            {
                steps[ty * SIZE + tx] = tx == HILL_TOP && ty == HILL_TOP ? 2 : 1;
            }
        }
        final TileHeights heights = new TileHeights(SIZE, SIZE, HILL, steps);
        groundView.setHeights(heights);
        buildingView.setHeights(heights);
        // #endregion isometric-heights
        // #region isometric-shadows
        buildings.getTileset().setCollision(HOUSE, TileCollision.SOLID);
        buildings.getTileset().setCollision(TOWER, TileCollision.SOLID);
        shadows = new TileShadows(buildingView, HOUSE_WALL);
        shadows.setWallHeight(TOWER, TOWER_WALL);
        // #endregion isometric-shadows
        setWalker(HALF, ROAD + HALF);
    }

    /**
     * Creates the rules of the ground: a road takes the tile of the sides where its neighbor is a road.
     *
     * @return The rules.
     */
    private static AutoTileRules createRules()
    {
        // #region isometric-roads
        final int count = 1 << SIDES.length;
        final AutoTileRules.Builder rules = new AutoTileRules.Builder();
        rules.terrain(GRASS_TERRAIN, GRASS_TILE, GRASS_TILE);
        rules.terrain(ROAD_TERRAIN, ROAD_TILE, ROAD_TILE + count - 1);
        final int care = AutoTileRules.NORTH | AutoTileRules.EAST | AutoTileRules.SOUTH | AutoTileRules.WEST;
        for (int i = 0; i < count; i++)
        {
            int joined = 0;
            for (int side = 0; side < SIDES.length; side++)
            {
                if ((i & 1 << side) != 0)
                {
                    joined |= SIDES[side];
                }
            }
            rules.add(ROAD_TERRAIN, joined, care, ROAD_TILE + i);
        }
        return rules.build();
        // #endregion isometric-roads
    }

    /**
     * Places a road on a cell; it joins the roads around it, which join it.
     *
     * @param tx The column.
     * @param ty The row.
     */
    public void placeRoad(int tx, int ty)
    {
        // #region isometric-place
        ground.place(tx, ty, ROAD_TILE);
        // #endregion isometric-place
    }

    /**
     * Gives a cell its grass back; the roads around it forget it.
     *
     * @param tx The column.
     * @param ty The row.
     */
    public void removeRoad(int tx, int ty)
    {
        ground.place(tx, ty, GRASS_TILE);
    }

    /**
     * Tells which sides the road of a cell goes to.
     *
     * @param tx The column.
     * @param ty The row.
     * @return A bit per side, {@code 1} north, {@code 2} east, {@code 4} south and {@code 8} west, {@code -1} for the
     *         grass.
     */
    public int getRoad(int tx, int ty)
    {
        return ground.get(tx, ty) - ROAD_TILE;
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
     * Draws the town and the walker at night, lit by a lamp the buildings hide.
     *
     * @param commands The commands of the frame.
     * @param x The horizontal place of the lamp on the ground, in the view, in pixels.
     * @param y The vertical place of the lamp on the ground, in the view, in pixels, Y down.
     */
    public void renderNight(CommandBuffer commands, float x, float y)
    {
        render(commands);
        // #region isometric-night
        commands.lighting(buildings.getLayer() + buildingView.getLayerCount(), NIGHT);
        commands.light(x, y, LAMP_RADIUS, LAMP_COLOR, LAMP_INTENSITY).lightSize(LAMP_SIZE);
        // The whole town is in view: no building outside it can cast a shadow into it.
        shadows.render(commands, 0, -ShapedTiles.EARTH, WIDTH, HEIGHT, 0);
        // #endregion isometric-night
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
