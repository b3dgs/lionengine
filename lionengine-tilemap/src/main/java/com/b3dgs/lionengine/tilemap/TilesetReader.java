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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Reads the root of a tileset file through the parameters of {@link TilesetSchema} into a {@link TilesetDefinition},
 * its rules file read by an {@link AutoTileRulesLoader} (REQ-MAP-020, REQ-MAP-021, REQ-MAP-023, ADR-0388, ADR-0424):
 * every value checked, each error a {@link DefinitionException} at the place of the value.
 */
final class TilesetReader
{
    /** Start of the message of a tile outside the tileset. */
    private static final String ERROR_TILE = "Tile outside the tileset: ";
    /** Start of the count of tiles of a message. */
    private static final String TILES_COUNT = " (tiles: ";

    /**
     * Private constructor.
     */
    private TilesetReader()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Reads a tileset file already parsed.
     *
     * @param root The root of the file.
     * @param rulesLoader The reader of the rules file, with the resources of the tileset file.
     * @return The definition.
     * @throws DefinitionException If the file or its rules file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the rules file is missing or cannot be read.
     */
    static TilesetDefinition read(Configuration root, AutoTileRulesLoader rulesLoader)
    {
        TilesetSchema.KIND.read(root);
        TilesetSchema.FILE_VERSION.readInt(root);
        final SheetGrid grid = new SheetGrid(TilesetSchema.CELL_WIDTH.readInt(root),
                                             TilesetSchema.CELL_HEIGHT.readInt(root),
                                             TilesetSchema.COLUMNS.readInt(root),
                                             TilesetSchema.ROWS.readInt(root),
                                             TilesetSchema.MARGIN.readInt(root),
                                             TilesetSchema.SPACING.readInt(root));
        final long cells = (long) grid.columns() * grid.rows();
        if (cells > TileMap.MAX_TILES)
        {
            throw root.createError(TilesetSchema.ROWS.getName(),
                                   "More tiles than " + TileMap.MAX_TILES + ": " + grid.columns() + 'x' + grid.rows());
        }
        final int count = (int) cells;
        final TileProperties tiles = new TileProperties(count);
        final boolean[] seen = new boolean[count];
        for (final Configuration tile : TilesetSchema.TILES.read(root))
        {
            final int index = readTile(tile, seen);
            readCollision(tile, tiles, index);
            tiles.setSides(index, readSides(tile, tiles.getCollision(index), index));
            tiles.setMarks(index, readMarks(tile));
            tiles.setAnimation(index, readAnimation(tile, count));
            tile.checkAllRead();
        }
        final String path = TilesetSchema.RULES.read(root);
        ResourceKey rulesKey = null;
        AutoTileRules rules = AutoTileRules.NONE;
        if (path != null)
        {
            rulesKey = readKey(root, TilesetSchema.RULES.getName(), path);
            rules = rulesLoader.load(rulesKey, count);
        }
        final ResourceKey image = readKey(root, TilesetSchema.IMAGE.getName(), TilesetSchema.IMAGE.read(root));
        root.checkAllRead();
        return new TilesetDefinition(image, grid, tiles, rulesKey, rules, root);
    }

    /**
     * Reads a resource key.
     *
     * @param object The object of the key, for the error.
     * @param name The member of the key.
     * @param path The path read.
     * @return The key.
     * @throws DefinitionException If the path is not a valid resource key.
     */
    private static ResourceKey readKey(Configuration object, String name, String path)
    {
        try
        {
            return new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = object.createError(name, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads the tile of an entry and marks it as seen.
     *
     * @param tile The entry.
     * @param seen The tiles already given, updated.
     * @return The tile.
     * @throws DefinitionException If the tile is missing, not an {@code int}, outside the tileset or already given.
     */
    private static int readTile(Configuration tile, boolean[] seen)
    {
        final int index = TilesetSchema.TILE_INDEX.readInt(tile);
        final String name = TilesetSchema.TILE_INDEX.getName();
        if (index >= seen.length)
        {
            throw tile.createError(name, ERROR_TILE + index + TILES_COUNT + seen.length + ')');
        }
        if (seen[index])
        {
            throw tile.createError(name, "Tile given twice: " + index);
        }
        seen[index] = true;
        return index;
    }

    /**
     * Reads the collision of an entry, and the heights of a slope tile.
     *
     * @param tile The entry.
     * @param tiles The properties of the tiles, receiving the collision and the heights of the tile.
     * @param index The tile of the entry.
     * @throws DefinitionException If the collision is not valid, a height of a slope tile is missing, or a height is
     *             given on another tile.
     */
    private static void readCollision(Configuration tile, TileProperties tiles, int index)
    {
        final TileCollision collision = toCollision(TilesetSchema.COLLISION.read(tile));
        if (collision == TileCollision.SLOPE)
        {
            final double left = readHeight(tile, TilesetSchema.SLOPE_LEFT);
            tiles.setSlope(index, left, readHeight(tile, TilesetSchema.SLOPE_RIGHT));
        }
        else
        {
            refuseHeight(tile, TilesetSchema.SLOPE_LEFT, index);
            refuseHeight(tile, TilesetSchema.SLOPE_RIGHT, index);
            tiles.setCollision(index, collision);
        }
    }

    /**
     * Reads the solid sides of an entry, each at most once.
     *
     * @param tile The entry.
     * @param collision The collision of the tile.
     * @param index The tile of the entry.
     * @return The mask of {@link TileSides}.
     * @throws DefinitionException If a side is not a side or is given twice, sides are given on a solid or one-way
     *             tile, or the top on a slope tile.
     */
    private static int readSides(Configuration tile, TileCollision collision, int index)
    {
        final String name = TilesetSchema.SIDES.getName();
        final List<String> names = TilesetSchema.SIDES.read(tile);
        int sides = TileSides.NONE;
        for (int i = 0; i < names.size(); i++)
        {
            final int side = toSide(names.get(i));
            if ((sides & side) != 0)
            {
                throw new DefinitionException("Side given twice: " + names.get(i),
                                              tile.getArray(name).get(i),
                                              null,
                                              name);
            }
            sides |= side;
        }
        try
        {
            Tileset.checkSides(collision, sides, index);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = tile.createError(name, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
        return sides;
    }

    /**
     * Gives the side of its name in a file.
     *
     * @param name The name, one of the choices of {@link TilesetSchema#SIDES}.
     * @return The side, one bit of {@link TileSides}.
     */
    private static int toSide(String name)
    {
        return switch (name)
        {
            case TilesetDefinition.LEFT -> TileSides.LEFT;
            case TilesetDefinition.RIGHT -> TileSides.RIGHT;
            case TilesetDefinition.TOP -> TileSides.TOP;
            default -> TileSides.BOTTOM;
        };
    }

    /**
     * Reads the marks of an entry.
     *
     * @param tile The entry.
     * @return The mask of the marks, a mark given twice counted once.
     * @throws DefinitionException If a mark is not an integer in {@code [0, 31]}.
     */
    private static int readMarks(Configuration tile)
    {
        int marks = 0;
        for (final Integer mark : TilesetSchema.MARKS.read(tile))
        {
            marks |= 1 << mark.intValue();
        }
        return marks;
    }

    /**
     * Reads a height of a slope tile, required.
     *
     * @param tile The entry.
     * @param height The parameter of the height.
     * @return The height, in {@code [-1, 2]} as its parameter checks.
     * @throws DefinitionException If the height is missing, not a number or outside {@code [-1, 2]}.
     */
    private static double readHeight(Configuration tile, Parameter<Double> height)
    {
        if (!height.isPresent(tile))
        {
            throw tile.createError(height.getName(), "Slope tile without its height " + height.getName());
        }
        return height.readDouble(tile);
    }

    /**
     * Refuses a height on a tile that is not a slope.
     *
     * @param tile The entry.
     * @param height The parameter of the height.
     * @param index The tile of the entry.
     * @throws DefinitionException If the entry has the height.
     */
    private static void refuseHeight(Configuration tile, Parameter<Double> height, int index)
    {
        if (height.isPresent(tile))
        {
            throw tile.createError(height.getName(), "Slope height on a tile that is not a slope: " + index);
        }
    }

    /**
     * Gives the collision of its name in a file.
     *
     * @param name The name, one of the choices of {@link TilesetSchema#COLLISION}.
     * @return The collision.
     */
    private static TileCollision toCollision(String name)
    {
        return switch (name)
        {
            case TilesetDefinition.SOLID -> TileCollision.SOLID;
            case TilesetDefinition.ONE_WAY -> TileCollision.ONE_WAY;
            case TilesetDefinition.SLOPE -> TileCollision.SLOPE;
            default -> TileCollision.EMPTY;
        };
    }

    /**
     * Reads the animation of an entry, its frames checked against the tileset.
     *
     * @param tile The entry.
     * @param count The number of tiles.
     * @return The animation, {@code null} if the entry has none.
     * @throws DefinitionException If the animation is not valid or a frame is outside the tileset.
     */
    private static Animation readAnimation(Configuration tile, int count)
    {
        final Configuration animation = TilesetSchema.ANIMATION_OF.read(tile);
        Animation result = null;
        if (animation != null)
        {
            final List<Integer> list = TilesetSchema.FRAMES.read(animation);
            final JsonArray values = animation.getArray(TilesetSchema.FRAMES.getName());
            final int[] frames = new int[list.size()];
            for (int i = 0; i < frames.length; i++)
            {
                frames[i] = list.get(i).intValue();
                if (frames[i] >= count)
                {
                    final JsonValue value = values.get(i);
                    throw new DefinitionException(ERROR_TILE + frames[i] + TILES_COUNT + count + ')',
                                                  value,
                                                  null,
                                                  TilesetSchema.FRAMES.getName());
                }
            }
            final double duration = TilesetSchema.FRAME_DURATION.readDouble(animation);
            final List<Double> durations = TilesetSchema.FRAME_DURATIONS.read(animation);
            final AnimationLoop loop = toLoop(TilesetSchema.LOOP.read(animation));
            animation.checkAllRead();
            result = createAnimation(frames, duration, durations, loop);
        }
        return result;
    }

    /**
     * Creates an animation.
     *
     * @param frames The frames.
     * @param duration The duration of every frame, in seconds.
     * @param durations The duration of each frame, in seconds, over {@code duration}; {@code null} for none.
     * @param loop The loop mode.
     * @return The animation.
     */
    private static Animation createAnimation(int[] frames, double duration, List<Double> durations, AnimationLoop loop)
    {
        final Animation animation;
        if (durations == null)
        {
            animation = new Animation(frames, duration, loop);
        }
        else
        {
            final double[] each = new double[durations.size()];
            for (int i = 0; i < each.length; i++)
            {
                each[i] = durations.get(i).doubleValue();
            }
            animation = new Animation(frames, each, loop);
        }
        return animation;
    }

    /**
     * Gives the loop mode of its name in a file.
     *
     * @param name The name, one of the choices of {@link TilesetSchema#LOOP}.
     * @return The loop mode.
     */
    private static AnimationLoop toLoop(String name)
    {
        AnimationLoop result = AnimationLoop.LOOP;
        for (final AnimationLoop loop : AnimationLoop.values())
        {
            if (loop.getName().equals(name))
            {
                result = loop;
            }
        }
        return result;
    }
}
