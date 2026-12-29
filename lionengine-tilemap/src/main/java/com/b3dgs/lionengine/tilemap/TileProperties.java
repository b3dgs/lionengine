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

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * The properties of the tiles of a {@link TilesetDefinition}, indexed by tile: the collision, the slope heights, the
 * solid sides, the marks and the animation of each tile, and the offset of their images in a layout (REQ-MAP-020,
 * REQ-MAP-021, REQ-MAP-023, REQ-MAP-026, ADR-0388, ADR-0424, ADR-0610).
 *
 * <p>
 * Created empty for a number of tiles and filled by its reader or by {@link TilesetDefinition#of(Tileset)}, then owned
 * by its definition, which never changes it.
 * </p>
 */
final class TileProperties
{
    /** The collision of each tile. */
    private final TileCollision[] collisions;
    /** The left then the right height of each slope tile, at {@code 2 * tile} and {@code 2 * tile + 1}. */
    private final double[] slopes;
    /** The solid sides of each tile, a mask of {@link TileSides}. */
    private final int[] sides;
    /** The marks of each tile. */
    private final int[] marks;
    /** The animation of each tile, {@code null} for a tile without one. */
    private final Animation[] animations;
    /** The pixels every image is moved to the right by, in a layout. */
    private int offsetX;
    /** The pixels every image is moved up by, in a layout. */
    private int offsetY;

    /**
     * Creates the properties of tiles that are empty, without sides, marks or animation.
     *
     * @param count The number of tiles, positive.
     */
    TileProperties(int count)
    {
        super();

        collisions = new TileCollision[count];
        Arrays.fill(collisions, TileCollision.EMPTY);
        slopes = new double[2 * count];
        sides = new int[count];
        marks = new int[count];
        animations = new Animation[count];
    }

    /**
     * Returns the number of tiles.
     *
     * @return The number of tiles.
     */
    int getCount()
    {
        return collisions.length;
    }

    /**
     * Sets the collision of a tile, its slope heights going back to {@code 0}.
     *
     * @param tile The tile.
     * @param collision The collision, not {@link TileCollision#SLOPE}.
     */
    void setCollision(int tile, TileCollision collision)
    {
        collisions[tile] = collision;
        slopes[2 * tile] = 0.0;
        slopes[2 * tile + 1] = 0.0;
    }

    /**
     * Makes a tile a slope.
     *
     * @param tile The tile.
     * @param left The height at the left edge, valid.
     * @param right The height at the right edge, valid.
     */
    void setSlope(int tile, double left, double right)
    {
        collisions[tile] = TileCollision.SLOPE;
        slopes[2 * tile] = left;
        slopes[2 * tile + 1] = right;
    }

    /**
     * Sets the sides of a tile.
     *
     * @param tile The tile.
     * @param mask The sides, valid for the collision of the tile.
     */
    void setSides(int tile, int mask)
    {
        sides[tile] = mask;
    }

    /**
     * Sets the marks of a tile.
     *
     * @param tile The tile.
     * @param mask The marks.
     */
    void setMarks(int tile, int mask)
    {
        marks[tile] = mask;
    }

    /**
     * Sets the animation of a tile.
     *
     * @param tile The tile.
     * @param animation The animation, {@code null} for none.
     */
    void setAnimation(int tile, Animation animation)
    {
        animations[tile] = animation;
    }

    /**
     * Sets the offset of the images of the tiles in a layout.
     *
     * @param x The pixels to the right.
     * @param y The pixels up.
     */
    void setImageOffset(int x, int y)
    {
        offsetX = x;
        offsetY = y;
    }

    /**
     * Returns the horizontal offset of the images.
     *
     * @return The pixels to the right.
     */
    int getImageOffsetX()
    {
        return offsetX;
    }

    /**
     * Returns the vertical offset of the images.
     *
     * @return The pixels up.
     */
    int getImageOffsetY()
    {
        return offsetY;
    }

    /**
     * Returns the collision of a tile.
     *
     * @param tile The tile.
     * @return The collision.
     */
    TileCollision getCollision(int tile)
    {
        return collisions[tile];
    }

    /**
     * Returns the left height of a slope tile.
     *
     * @param tile The tile.
     * @return The height, {@code 0} for a tile that is not a slope.
     */
    double getSlopeLeft(int tile)
    {
        return slopes[2 * tile];
    }

    /**
     * Returns the right height of a slope tile.
     *
     * @param tile The tile.
     * @return The height, {@code 0} for a tile that is not a slope.
     */
    double getSlopeRight(int tile)
    {
        return slopes[2 * tile + 1];
    }

    /**
     * Returns the sides of a tile.
     *
     * @param tile The tile.
     * @return The mask of {@link TileSides}.
     */
    int getSides(int tile)
    {
        return sides[tile];
    }

    /**
     * Returns the marks of a tile.
     *
     * @param tile The tile.
     * @return The mask of the marks.
     */
    int getMarks(int tile)
    {
        return marks[tile];
    }

    /**
     * Returns the animation of a tile.
     *
     * @param tile The tile.
     * @return The animation, {@code null} for none.
     */
    Animation getAnimation(int tile)
    {
        return animations[tile];
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final TileProperties other
               && offsetX == other.offsetX
               && offsetY == other.offsetY
               && Arrays.equals(collisions, other.collisions)
               && Arrays.equals(slopes, other.slopes)
               && Arrays.equals(sides, other.sides)
               && Arrays.equals(marks, other.marks)
               && Arrays.equals(animations, other.animations);
    }

    @Override
    public int hashCode()
    {
        int hash = TilesetDefinition.HASH * offsetX + offsetY;
        hash = TilesetDefinition.HASH * hash + Arrays.hashCode(collisions);
        hash = TilesetDefinition.HASH * hash + Arrays.hashCode(slopes);
        hash = TilesetDefinition.HASH * hash + Arrays.hashCode(sides);
        hash = TilesetDefinition.HASH * hash + Arrays.hashCode(marks);
        return TilesetDefinition.HASH * hash + Arrays.hashCode(animations);
    }
}
