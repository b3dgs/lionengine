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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The tiles of the tileset, 32 by 32 pixels, one meter each, and how the level characters become tiles of the map.
 *
 * <p>
 * The ground joins its neighbors: grass on top when nothing solid is above, dirt under it, with a rounded edge on a
 * side left open ({@link #GROUND} plus {@code 1} for the left side, {@code 2} for the right side, {@code 4} for dirt).
 * A plank has its left and right ends. The ground, the stone and the blocks are {@code SOLID}, the planks
 * {@code ONE_WAY}, the decorations {@code EMPTY}. {@link #HIDDEN} is solid and drawn empty: a block takes it while the
 * stage draws it bumping.
 * </p>
 */
final class Tiles
{
    /** First ground tile: grass with both sides joined. */
    static final int GROUND = 0;
    /** Stone. */
    static final int STONE = 8;
    /** Brick. */
    static final int BRICK = 9;
    /** Bonus block, not hit yet. */
    static final int BONUS = 10;
    /** Bonus block once hit. */
    static final int USED = 11;
    /** Left end of a plank. */
    static final int PLANK_LEFT = 12;
    /** Middle of a plank. */
    static final int PLANK = 13;
    /** Right end of a plank. */
    static final int PLANK_RIGHT = 14;
    /** Solid and drawn empty, while a block bumps. */
    static final int HIDDEN = 15;
    /** Red flower. */
    static final int FLOWER = 16;
    /** Yellow flower. */
    static final int FLOWER_YELLOW = 17;
    /** Tall grass. */
    static final int GRASS = 18;
    /** Bush. */
    static final int BUSH = 19;
    /** Sign. */
    static final int SIGN = 20;
    /** Plank with both ends. */
    static final int PLANK_SINGLE = 21;

    /** Ground tile offset of an open left side. */
    private static final int OPEN_LEFT = 1;
    /** Ground tile offset of an open right side. */
    private static final int OPEN_RIGHT = 2;
    /** Ground tile offset of dirt, under another ground tile. */
    private static final int DIRT = 4;

    /**
     * Sets the collision of the tiles.
     *
     * @param tileset The tileset.
     */
    static void setCollisions(Tileset tileset)
    {
        for (int tile = GROUND; tile <= HIDDEN; tile++)
        {
            tileset.setCollision(tile, TileCollision.SOLID);
        }
        for (int tile = PLANK_LEFT; tile <= PLANK_RIGHT; tile++)
        {
            tileset.setCollision(tile, TileCollision.ONE_WAY);
        }
        tileset.setCollision(PLANK_SINGLE, TileCollision.ONE_WAY);
    }

    /**
     * Fills a map with the tiles of a level.
     *
     * @param map The map, the size of the level.
     * @param level The level.
     */
    static void fill(TileMap map, Level level)
    {
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                final int tile = of(level, x, y);
                if (tile == TileMap.EMPTY)
                {
                    map.clear(x, y);
                }
                else
                {
                    map.set(x, y, tile);
                }
            }
        }
    }

    /**
     * Returns the tile of a level character.
     *
     * @param level The level.
     * @param x The column.
     * @param y The row from the bottom.
     * @return The tile, {@link TileMap#EMPTY} for nothing.
     */
    static int of(Level level, int x, int y)
    {
        return switch (level.get(x, y))
        {
            case Level.GROUND -> ground(level, x, y);
            case Level.STONE -> STONE;
            case Level.BRICK -> BRICK;
            case Level.COIN_BLOCK, Level.HEART_BLOCK -> BONUS;
            case Level.PLANK -> plank(level, x, y);
            default -> decoration(level.get(x, y), x);
        };
    }

    /**
     * Returns the tile of a decoration.
     *
     * @param symbol The level character.
     * @param x The column, for the color of the flowers.
     * @return The tile, {@link TileMap#EMPTY} for nothing.
     */
    private static int decoration(char symbol, int x)
    {
        return switch (symbol)
        {
            case 'f' -> x % 2 == 0 ? FLOWER : FLOWER_YELLOW;
            case 'w' -> GRASS;
            case 'u' -> BUSH;
            case 's' -> SIGN;
            default -> TileMap.EMPTY;
        };
    }

    /**
     * Returns the ground tile joining its neighbors.
     *
     * @param level The level.
     * @param x The column.
     * @param y The row from the bottom.
     * @return The tile.
     */
    private static int ground(Level level, int x, int y)
    {
        int tile = level.get(x, y + 1) == Level.GROUND ? DIRT : GROUND;
        tile += level.get(x - 1, y) == Level.GROUND || x == 0 ? 0 : OPEN_LEFT;
        return tile + (level.get(x + 1, y) == Level.GROUND || x == level.getWidth() - 1 ? 0 : OPEN_RIGHT);
    }

    /**
     * Returns the plank tile joining its neighbors.
     *
     * @param level The level.
     * @param x The column.
     * @param y The row from the bottom.
     * @return The tile.
     */
    private static int plank(Level level, int x, int y)
    {
        final boolean left = level.get(x - 1, y) == Level.PLANK;
        final boolean right = level.get(x + 1, y) == Level.PLANK;
        final int tile;
        if (left)
        {
            tile = right ? PLANK : PLANK_RIGHT;
        }
        else
        {
            tile = right ? PLANK_LEFT : PLANK_SINGLE;
        }
        return tile;
    }

    /**
     * Private constructor.
     */
    private Tiles()
    {
        throw new UnsupportedOperationException();
    }
}
