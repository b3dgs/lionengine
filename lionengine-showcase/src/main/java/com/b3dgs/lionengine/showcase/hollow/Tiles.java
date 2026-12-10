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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * The tiles of the tileset the game names: the indices are those the asset script gives them
 * ({@code generate-hollow-assets.py}), so both change together.
 */
final class Tiles
{
    /** First of the grass tiles. */
    static final int GRASS = 0;
    /** Count of grass tiles. */
    static final int GRASS_COUNT = 4;
    /** Board floor. */
    static final int PLANKS = 4;
    /** Old paving. */
    static final int COBBLE = 6;
    /** First of the dirt tiles: the mask of its sides that join the grass is added. */
    static final int DIRT = 8;
    /** First of the ash tiles: the mask of its sides that join the grass is added. */
    static final int ASH = 24;
    /**
     * First of the dirt tiles that round one corner, the grass lying only on the diagonal: north-east, south-east,
     * south-west, north-west. Drawn where no side of a dirt tile meets the grass.
     */
    static final int DIRT_CORNERS = 88;
    /** First of the ash tiles that round one corner, in the order of the dirt ones. */
    static final int ASH_CORNERS = 92;
    /** A rock. */
    static final int ROCK = 42;
    /** Smaller rocks. */
    static final int STONES = 43;
    /** A thorn bush. */
    static final int BUSH = 44;
    /** A stump. */
    static final int STUMP = 45;
    /** A grave. */
    static final int GRAVE = 46;
    /** A cross. */
    static final int CROSS = 47;
    /** The face of a wall. */
    static final int WALL = 48;
    /** A pillar. */
    static final int PILLAR = 50;
    /** A broken fence, which stops nobody. */
    static final int FENCE_BROKEN = 52;
    /** Rubble. */
    static final int RUBBLE = 53;
    /** Old bones. */
    static final int BONES = 54;
    /** The remains of a campfire. */
    static final int CAMPFIRE = 60;
    /** The face of a cliff. */
    static final int CLIFF = 61;
    /**
     * The top of a cliff; placed mirrored left to right (the orientation {@code FLIP_HORIZONTAL}) on every other cell,
     * the tile after it left empty (ADR-0268).
     */
    static final int CLIFF_TOP = 62;
    /** A peak, drawn over the walkers behind a cliff. */
    static final int PEAK = 66;
    /** The top of a wall. */
    static final int WALL_TOP = 67;
    /** The upper edge of a wall, drawn over the walkers behind it. */
    static final int WALL_TOP_EDGE = 68;
    /** A fallen beam, drawn over the walkers. */
    static final int BEAM = 70;
    /**
     * First of the water tiles: the mask of its sides where the bank lies is added. Each shimmers: an animated tile of
     * four frames of 0.3 s, its first frame itself, the others in the last six rows of the tileset (ADR-0268).
     */
    static final int WATER = 72;
    /**
     * First of the grass tiles with a detail (tall tufts, pebbles, flowers, fallen leaves, moss, clover, mushrooms, a
     * twig), mixed with the plain grass so that a large lawn does not look tiled (ADR-0313).
     */
    static final int GRASS_DETAILS = 144;
    /** Count of grass tiles with a detail. */
    static final int GRASS_DETAIL_COUNT = 8;
    /** First of the grass tiles of the bleak lands, dry in patches (ADR-0313). */
    static final int BLEAK_GRASSES = 152;
    /** First of the inner dirt tiles mixed with the plain one (ADR-0313). */
    static final int DIRT_VARIANTS = 156;
    /** First of the inner ash tiles mixed with the plain one (ADR-0313). */
    static final int ASH_VARIANTS = 160;
    /** Count of variants of the bleak grass, of the dirt and of the ash. */
    static final int VARIANT_COUNT = 4;
    /** First of the worn pavings mixed with the old paving (ADR-0313). */
    static final int COBBLE_VARIANTS = 164;
    /** Count of worn pavings. */
    static final int COBBLE_VARIANT_COUNT = 2;
    /** A board floor without its broken board, mixed with the plain one (ADR-0313). */
    static final int PLANKS_VARIANT = 166;
    /**
     * First of the upright parts of the low props, the tile without the shadow it drops on the ground: a rock, small
     * stones, a bush, a stump, a grave, a cross, then old bones ({@link #getUpright(int)}, ADR-0313).
     */
    static final int UPRIGHT = 168;
    /** Place of the old bones among the upright parts. */
    private static final int UPRIGHT_BONES = 6;
    /** Width of the base of the tile rock, in meters. */
    private static final double ROCK_WIDTH = 0.8;
    /** Height of the base of the tile rock, in meters. */
    private static final double ROCK_HEIGHT = 0.5;
    /** Width of the base of the tile stones, in meters. */
    private static final double STONES_WIDTH = 0.7;
    /** Height of the base of the tile stones, in meters. */
    private static final double STONES_HEIGHT = 0.35;
    /** Width of the base of the tile bush, in meters. */
    private static final double BUSH_WIDTH = 0.7;
    /** Height of the base of the tile bush, in meters. */
    private static final double BUSH_HEIGHT = 0.45;
    /** Width of the base of the tile stump, in meters. */
    private static final double STUMP_WIDTH = 0.6;
    /** Height of the base of the tile stump, in meters. */
    private static final double STUMP_HEIGHT = 0.4;
    /** Width of the base of the tile grave and cross, in meters. */
    private static final double GRAVE_WIDTH = 0.6;
    /** Height of the base of the tile grave and cross, in meters. */
    private static final double GRAVE_HEIGHT = 0.35;
    /** Count of masks of a tile that joins its neighbors. */
    static final int MASKS = 16;
    /** Bit of the north side in a mask. */
    static final int NORTH = 1;
    /** Bit of the east side in a mask. */
    static final int EAST = 1 << 1;
    /** Bit of the south side in a mask. */
    static final int SOUTH = 1 << 2;
    /** Bit of the west side in a mask. */
    static final int WEST = 1 << 3;

    /**
     * Tells whether a tile is water.
     *
     * @param tile The tile.
     * @return {@code true} for the water tiles.
     */
    static boolean isWater(int tile)
    {
        return tile >= WATER && tile < WATER + MASKS;
    }

    /**
     * Returns the width of the box that stops the walkers in a solid tile: the visible base of a simple prop, not the
     * whole cell.
     *
     * @param tile The tile.
     * @return The width, in meters: {@code 1} for the cell whole, less for a rock, small stones, a bush, a stump, a
     *         grave or a cross.
     */
    static double getFootprintWidth(int tile)
    {
        return switch (tile)
        {
            case ROCK -> ROCK_WIDTH;
            case STONES -> STONES_WIDTH;
            case BUSH -> BUSH_WIDTH;
            case STUMP -> STUMP_WIDTH;
            case GRAVE, CROSS -> GRAVE_WIDTH;
            default -> 1.0;
        };
    }

    /**
     * Returns the height of the box that stops the walkers in a solid tile, standing on the foot of the cell.
     *
     * @param tile The tile.
     * @return The height, in meters: {@code 1} for the cell whole, less for a rock, small stones, a bush, a stump, a
     *         grave or a cross.
     */
    static double getFootprintHeight(int tile)
    {
        return switch (tile)
        {
            case ROCK -> ROCK_HEIGHT;
            case STONES -> STONES_HEIGHT;
            case BUSH -> BUSH_HEIGHT;
            case STUMP -> STUMP_HEIGHT;
            case GRAVE, CROSS -> GRAVE_HEIGHT;
            default -> 1.0;
        };
    }

    /**
     * Returns the upright part of a low prop of the layer of what stands on the ground: the same pixels as its tile,
     * without the shadow it drops on the ground. The view draws it again among the walkers, sorted by the base of the
     * prop, so that a walker behind the prop has its feet hidden by it (ADR-0313).
     *
     * @param tile The tile.
     * @return The tile of its upright part, for a rock, small stones, a bush, a stump, a grave, a cross and old bones;
     *         a negative value for any other tile, which keeps under the walkers.
     */
    static int getUpright(int tile)
    {
        return switch (tile)
        {
            case ROCK, STONES, BUSH, STUMP, GRAVE, CROSS -> UPRIGHT + tile - ROCK;
            case BONES -> UPRIGHT + UPRIGHT_BONES;
            default -> -1;
        };
    }

    /**
     * Tells whether a tile is tall enough to stop an arrow: the walls, the pillars, the cliffs and the rocks. The
     * other solid tiles, water, fences and graves, stop the walkers only.
     *
     * @param tile The tile.
     * @return {@code true} if an arrow stops there.
     */
    static boolean isTall(int tile)
    {
        final boolean wall = tile == WALL || tile == WALL_TOP || tile == PILLAR;
        final boolean cliff = tile == CLIFF || tile == CLIFF_TOP;
        return wall || cliff || tile == ROCK;
    }

    /**
     * Not to be created.
     */
    private Tiles()
    {
        throw new UnsupportedOperationException();
    }
}
