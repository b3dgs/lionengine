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
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;

/**
 * A layer of an LDtk level that has tiles, read and checked: its tileset and the cells of its map and of the extra maps
 * of its stacked tiles (REQ-MAP-015, ADR-0229, ADR-0264).
 *
 * <p>
 * Fields read: {@code __identifier}, {@code __type} ({@code Tiles}, {@code AutoLayer}, {@code IntGrid} or
 * {@code Entities}, others refused), {@code __tilesetDefUid} (the tileset, {@code null} for none), {@code __cWid} and
 * {@code __cHei} (the size in cells, the maps of a layer having at most {@link TileMap#MAX_CELLS} cells together),
 * {@code __gridSize} (the size of a cell in pixels, that of the tileset), and the
 * tiles: {@code gridTiles} for a {@code Tiles} layer, {@code autoLayerTiles} for the others, each with its position
 * {@code px}, its tile {@code t} and its flips {@code f}. Other fields are ignored.
 * </p>
 */
final class LdtkLayer
{
    /** Field of the identifier. */
    private static final String FIELD_IDENTIFIER = "__identifier";
    /** Field of the type. */
    private static final String TYPE = "__type";
    /** Field of the width in cells. */
    private static final String FIELD_WIDTH = "__cWid";
    /** Field of the height in cells. */
    private static final String FIELD_HEIGHT = "__cHei";
    /** Field of the size of a cell. */
    private static final String GRID = "__gridSize";
    /** Field of the uid of the tileset. */
    private static final String FIELD_TILESET = "__tilesetDefUid";
    /** Field of the tiles of a tiles layer. */
    private static final String GRID_TILES = "gridTiles";
    /** Field of the tiles of an auto layer. */
    private static final String AUTO_TILES = "autoLayerTiles";
    /** Type of a tiles layer. */
    private static final String TYPE_TILES = "Tiles";
    /** Type of an auto layer. */
    private static final String TYPE_AUTO = "AutoLayer";
    /** Type of an integer grid layer. */
    private static final String TYPE_INT_GRID = "IntGrid";
    /** Type of an entities layer. */
    private static final String TYPE_ENTITIES = "Entities";
    /** Field of the position of a tile. */
    private static final String POSITION = "px";
    /** Field of the tile. */
    private static final String TILE = "t";
    /** Field of the flips of a tile. */
    private static final String FLIP = "f";
    /** Separator of the stack number in the name of an extra map. */
    private static final char STACK = '#';
    /** Separator of a message and its values. */
    private static final String SEPARATOR = ": ";
    /** The flip bits of a tile. */
    private static final int FLIPS = TileOrientation.FLIP_HORIZONTAL | TileOrientation.FLIP_VERTICAL;

    /** The identifier. */
    private final String name;
    /** The tileset. */
    private final LdtkTileset tileset;
    /** The width in cells. */
    private final int width;
    /** The height in cells. */
    private final int height;
    /** The cells of the map of the layer, then of each extra map, from the bottom row. */
    private final List<int[]> cells = new ArrayList<>();

    /**
     * Reads a layer that has a tileset.
     *
     * @param layer The layer instance.
     * @param tileset The tileset of the layer.
     * @param field The field of its tiles.
     * @throws com.b3dgs.lionengine.DefinitionException If a field or a tile is not valid.
     */
    private LdtkLayer(Configuration layer, LdtkTileset tileset, String field)
    {
        super();

        name = layer.getString(FIELD_IDENTIFIER);
        this.tileset = tileset;
        width = TiledTileset.readPositive(layer, FIELD_WIDTH);
        height = TiledTileset.readPositive(layer, FIELD_HEIGHT);
        TileCells.checkMapSize(layer, FIELD_WIDTH, width, height, 1);
        final int grid = TiledTileset.readPositive(layer, GRID);
        if (grid != tileset.getGridSize())
        {
            throw layer.createError(GRID,
                                    "Grid differs from the tileset "
                                          + tileset.getIdentifier()
                                          + SEPARATOR
                                          + grid
                                          + " and "
                                          + tileset.getGridSize());
        }
        cells.add(createCells());
        final JsonArray tiles = layer.getArray(field);
        final int count = tiles.size();
        for (int i = 0; i < count; i++)
        {
            final Configuration tile = new Configuration(tiles.get(i).asObject());
            final int index = readIndex(tile, grid);
            final int value = readTile(tile);
            place(layer, index, TileCells.cellOf(value, readFlip(tile)));
        }
    }

    /**
     * Reads the layers of a level that have tiles, from the bottom one: LDtk lists them from the top one.
     *
     * @param instances The layer instances of the level.
     * @param project The project, for the tilesets.
     * @return The layers that have a tileset, from the bottom one.
     * @throws com.b3dgs.lionengine.DefinitionException If a layer, its tileset or a tile is not valid.
     */
    static List<LdtkLayer> read(JsonArray instances, LdtkProject project)
    {
        final List<LdtkLayer> layers = new ArrayList<>();
        for (int i = instances.size() - 1; i >= 0; i--)
        {
            final JsonObject raw = instances.get(i).asObject();
            final Configuration layer = new Configuration(raw);
            final String field = tilesField(layer);
            if (field != null)
            {
                readLayer(raw, layer, field, project, layers);
            }
        }
        return layers;
    }

    /**
     * Reads a layer of a type that has tiles: a layer with a tileset is a map, even without tiles; a layer without
     * tileset is ignored when it has no tiles (an integer grid without auto tiles) and refused otherwise.
     *
     * @param raw The layer instance.
     * @param layer The layer instance, for the reads and the errors.
     * @param field The field of its tiles.
     * @param project The project, for the tilesets.
     * @param layers The layers read, receiving the layer.
     * @throws com.b3dgs.lionengine.DefinitionException If the layer, its tileset or a tile is not valid.
     */
    private static void readLayer(JsonObject raw,
                                  Configuration layer,
                                  String field,
                                  LdtkProject project,
                                  List<LdtkLayer> layers)
    {
        if (LdtkProject.isSet(raw, FIELD_TILESET))
        {
            final LdtkTileset tileset = project.getTileset(layer, FIELD_TILESET, layer.getInt(FIELD_TILESET));
            layers.add(new LdtkLayer(layer, tileset, field));
        }
        else if (layer.getArray(field).size() > 0)
        {
            throw layer.createError(field,
                                    "Tiles without a tileset in the layer: " + layer.getString(FIELD_IDENTIFIER));
        }
    }

    /**
     * Returns the field of the tiles of a layer, by its type.
     *
     * @param layer The layer instance.
     * @return The field of its tiles, {@code null} for an entities layer.
     * @throws com.b3dgs.lionengine.DefinitionException If the type is missing or unknown.
     */
    private static String tilesField(Configuration layer)
    {
        final String type = layer.getString(TYPE);
        return switch (type)
        {
            case TYPE_TILES -> GRID_TILES;
            case TYPE_AUTO, TYPE_INT_GRID -> AUTO_TILES;
            case TYPE_ENTITIES -> null;
            default -> throw layer.createError(TYPE, "Unknown layer type: " + type);
        };
    }

    /**
     * Reads the flips of a tile.
     *
     * @param tile The tile.
     * @return The orientation, {@link TileOrientation#NONE} without the field.
     * @throws com.b3dgs.lionengine.DefinitionException If the field is not an integer or has other bits than the two
     *             flips.
     */
    private static int readFlip(Configuration tile)
    {
        final int flip = tile.getInt(FLIP, TileOrientation.NONE);
        if ((flip & ~FLIPS) != 0)
        {
            throw tile.createError(FLIP, "Unsupported flip bits: " + flip);
        }
        return flip;
    }

    /**
     * Returns the text of a tile position for a message.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels, Y down.
     * @return The text, starting with its separator.
     */
    private static String position(int x, int y)
    {
        return SEPARATOR + x + ", " + y;
    }

    /**
     * Returns the cell index of a tile: its position is a multiple of the grid, inside the layer; the rows are turned
     * so that the bottom row of the editor is the bottom row of the map.
     *
     * @param tile The tile.
     * @param grid The size of a cell, in pixels.
     * @return The index of its cell, from the bottom row.
     * @throws com.b3dgs.lionengine.DefinitionException If the position is missing, not two integers, off the grid or
     *             outside the layer.
     */
    private int readIndex(Configuration tile, int grid)
    {
        final JsonArray position = tile.getArray(POSITION);
        if (position.size() != 2)
        {
            throw tile.createError(POSITION, "Tile position not two integers");
        }
        final int x = position.get(0).asInt();
        final int y = position.get(1).asInt();
        if (x % grid != 0 || y % grid != 0)
        {
            throw tile.createError(POSITION, "Tile position not on the grid of " + grid + position(x, y));
        }
        final int tx = x / grid;
        final int row = y / grid;
        if (x < 0 || y < 0 || tx >= width || row >= height)
        {
            throw tile.createError(POSITION, "Tile outside the layer" + position(x, y));
        }
        return (height - 1 - row) * width + tx;
    }

    /**
     * Reads the tile of a tile.
     *
     * @param tile The tile.
     * @return The tile, in {@code [0, tile count)}.
     * @throws com.b3dgs.lionengine.DefinitionException If the field is missing, not an integer or outside the tileset.
     */
    private int readTile(Configuration tile)
    {
        final int value = tile.getInt(TILE);
        if (value < 0 || value >= tileset.getTileCount())
        {
            final String message = "Tile id outside the tileset: " + value + " (tiles: " + tileset.getTileCount() + ')';
            throw tile.createError(TILE, message);
        }
        return value;
    }

    /**
     * Places a cell in the first map whose cell is empty, adding an extra map when every one is taken.
     *
     * @param layer The layer instance, for the error.
     * @param index The index of the cell.
     * @param cell The value of the cell.
     * @throws com.b3dgs.lionengine.DefinitionException If the maps of the layer would have more than
     *             {@link TileMap#MAX_CELLS} cells together.
     */
    private void place(Configuration layer, int index, int cell)
    {
        final int count = cells.size();
        for (int i = 0; i < count; i++)
        {
            final int[] stack = cells.get(i);
            if (stack[index] == TileMap.EMPTY)
            {
                stack[index] = cell;
                return;
            }
        }
        TileCells.checkMapSize(layer, FIELD_WIDTH, width, height, count + 1);
        final int[] extra = createCells();
        extra[index] = cell;
        cells.add(extra);
    }

    /**
     * Creates the empty cells of a map of the layer.
     *
     * @return The cells, all {@link TileMap#EMPTY}.
     */
    private int[] createCells()
    {
        final int[] created = new int[width * height];
        Arrays.fill(created, TileMap.EMPTY);
        return created;
    }

    /**
     * Returns the tileset.
     *
     * @return The tileset of the layer.
     */
    LdtkTileset getTileset()
    {
        return tileset;
    }

    /**
     * Returns the width.
     *
     * @return The width in cells.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height in cells.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Returns the cells of the map of the layer, then of each extra map.
     *
     * @return The cells of each map, from the bottom row, at least one.
     */
    List<int[]> getCells()
    {
        return cells;
    }

    /**
     * Returns the name of a map of the layer.
     *
     * @param stack The index of the map, {@code 0} for the map of the layer.
     * @return The identifier, with the suffix {@code #n} for the extra map {@code n - 1}.
     */
    String getName(int stack)
    {
        if (stack == 0)
        {
            return name;
        }
        return name + STACK + (stack + 1);
    }
}
