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
import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.HexagonalLayout;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileLayoutView;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileStagger;

/**
 * The map of a strategy game on hexagons: a click shows the cheapest way of a unit to the hexagon under the pointer,
 * round the water, through six neighbors, and the water rises hexagon by hexagon (REQ-MAP-026, REQ-MAP-029,
 * REQ-PATH-006, ADR-0610, ADR-0611, ADR-0616).
 *
 * <p>
 * The hexagons have their points up and their odd rows moved to the right: the {@link HexagonalLayout} of the drawing
 * and the {@link GridMoves} of the search are given the same shift, {@link TileStagger#ODD_ROWS} and
 * {@link GridMoves#HEXAGON_ODD_ROWS}. The way is drawn by a second map over the first, through the same layout. The
 * auto-tiling of the land has the shift too ({@link com.b3dgs.lionengine.tilemap.Tileset#setStagger(TileStagger)}): a
 * water with water on its six sides is deep.
 * </p>
 *
 * @since 11.0.0
 */
public final class HexagonalMapExample
{
    /** Columns of the map. */
    public static final int COLUMNS = 9;
    /** Rows of the map. */
    public static final int ROWS = 6;

    /** Tile of the grass. */
    private static final int GRASS = 0;
    /** Tile of the forest. */
    private static final int FOREST = 1;
    /** Tile of the water. */
    private static final int WATER = 2;
    /** Tile of the way. */
    private static final int WAY_TILE = 3;
    /** Tile of the deep water, with water on every side. */
    private static final int DEEP = 4;
    /** Terrain of the water. */
    private static final int WATER_TERRAIN = 2;
    /** The sides of a hexagon with its points up. */
    private static final int ALL_SIDES = AutoTileRules.NORTH_EAST | AutoTileRules.EAST | AutoTileRules.SOUTH_EAST
                                         | AutoTileRules.SOUTH_WEST | AutoTileRules.WEST | AutoTileRules.NORTH_WEST;
    /** Cost of the forest, the grass costing {@code 1}. */
    private static final double FOREST_COST = 2.0;
    /** The map, its top row first. */
    private static final String[] ROWS_OF_TILES =
    {
        "....f....", "..~~~~...", ".f...~ff.", "...~.~...", ".~~~...f.", "........."
    };

    /** The land. */
    private final TileMap land;
    /** The way found. */
    private final TileMap way;
    /** Where the hexagons are drawn. */
    private final TileLayout layout;
    /** Draws the land. */
    private final TileLayoutView landView;
    /** Draws the way. */
    private final TileLayoutView wayView;
    /** Finds the way. */
    private final GridPathFinder finder;
    /** The cells of the way. */
    private final GridPath path = new GridPath(COLUMNS * ROWS);

    /**
     * Creates the map, without any way.
     *
     * @param group The group that takes the tiles, from {@link ShapedTiles#createGroup}, released by the caller.
     */
    public HexagonalMapExample(SheetGroup group)
    {
        super();

        ShapedTiles.add(group, ShapedTiles.HEXAGONS, ShapedTiles.HEXAGON_WIDTH, ShapedTiles.HEXAGON_HEIGHT);
        land = new TileMap(group, ShapedTiles.HEXAGONS, COLUMNS, ROWS);
        way = new TileMap(group, ShapedTiles.HEXAGONS, COLUMNS, ROWS);
        for (int ty = 0; ty < ROWS; ty++)
        {
            for (int tx = 0; tx < COLUMNS; tx++)
            {
                land.set(tx, ty, switch (ROWS_OF_TILES[ROWS - 1 - ty].charAt(tx))
                {
                    case 'f' -> FOREST;
                    case '~' -> WATER;
                    default -> GRASS;
                });
            }
        }
        // #region hexagonal-map
        layout = new HexagonalLayout(COLUMNS,
                                     ROWS,
                                     ShapedTiles.HEXAGON_WIDTH,
                                     ShapedTiles.HEXAGON_HEIGHT,
                                     ShapedTiles.HEXAGON_SIDE,
                                     TileStagger.ODD_ROWS);
        landView = new TileLayoutView(land, layout);
        wayView = new TileLayoutView(way, layout);
        finder = new GridPathFinder(COLUMNS, ROWS, GridMoves.HEXAGON_ODD_ROWS);
        // #endregion hexagonal-map
        // #region hexagonal-water
        final AutoTileRules.Builder rules = new AutoTileRules.Builder();
        rules.terrain(GRASS, GRASS, GRASS).terrain(FOREST, FOREST, FOREST);
        rules.terrain(WATER_TERRAIN, WATER, WATER).terrain(WATER_TERRAIN, DEEP, DEEP);
        rules.add(WATER_TERRAIN, ALL_SIDES, ALL_SIDES, DEEP).add(WATER_TERRAIN, 0, 0, WATER);
        land.getTileset().setStagger(TileStagger.ODD_ROWS);
        land.getTileset().setAutoTileRules(rules.build());
        land.autoTile();
        // #endregion hexagonal-water
    }

    /**
     * Puts a hexagon under water; it and its neighbors are deep where water is all around.
     *
     * @param tx The column.
     * @param ty The row.
     */
    public void flood(int tx, int ty)
    {
        land.place(tx, ty, WATER);
    }

    /**
     * Tells whether a hexagon is under deep water, with water on its six sides.
     *
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if it is.
     */
    public boolean isDeep(int tx, int ty)
    {
        return land.get(tx, ty) == DEEP;
    }

    /**
     * Shows the way from a hexagon to the one under the pointer.
     *
     * @param tx The column of the unit.
     * @param ty The row of the unit.
     * @param x The horizontal position in the view, in pixels.
     * @param y The vertical position in the view, in pixels, Y down as a pointer gives it.
     * @return The way, empty when the pointer is outside the map or on a hexagon the unit cannot reach.
     */
    public GridPath click(int tx, int ty, double x, double y)
    {
        for (int i = 0; i < path.getLength(); i++)
        {
            way.clear(path.getX(i), path.getY(i));
        }
        final int cell = layout.getCellAt(x, getHeight() - y);
        if (cell == TileLayout.NONE)
        {
            path.clear();
        }
        else
        {
            finder.find(new Land(), tx, ty, layout.getColumn(cell), layout.getRow(cell), path);
        }
        for (int i = 0; i < path.getLength(); i++)
        {
            way.set(path.getX(i), path.getY(i), WAY_TILE);
        }
        return path;
    }

    /**
     * Draws the land and the way.
     *
     * @param commands The commands of the frame.
     */
    public void render(CommandBuffer commands)
    {
        landView.render(commands, 0, 0, getWidth(), getHeight());
        wayView.render(commands, 0, 0, getWidth(), getHeight());
    }

    /**
     * Returns the layout of the map.
     *
     * @return The layout.
     */
    public TileLayout getLayout()
    {
        return layout;
    }

    /**
     * Returns the width of the view.
     *
     * @return The width in pixels: the whole map.
     */
    public int getWidth()
    {
        return layout.getPixelWidth();
    }

    /**
     * Returns the height of the view.
     *
     * @return The height in pixels: the whole map.
     */
    public int getHeight()
    {
        return layout.getPixelHeight();
    }

    /**
     * Closes the maps.
     */
    public void close()
    {
        land.close();
        way.close();
    }

    /**
     * The costs of the land.
     */
    private final class Land implements CostGrid
    {
        /**
         * Creates the costs.
         */
        Land()
        {
            super();
        }

        @Override
        public int getWidth()
        {
            return COLUMNS;
        }

        @Override
        public int getHeight()
        {
            return ROWS;
        }

        @Override
        public boolean isPassable(int x, int y)
        {
            return land.get(x, y) != WATER && !isDeep(x, y);
        }

        @Override
        public double getCost(int x, int y)
        {
            return land.get(x, y) == FOREST ? FOREST_COST : 1.0;
        }
    }
}
