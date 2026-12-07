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

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.Animator;

/**
 * The animations of the tiles of a {@link Tileset} and their clock (REQ-MAP-013, REQ-ANIM-003, ADR-0229, ADR-0235).
 *
 * <p>
 * Each tile has at most one {@link Animation}, played by its own {@link Animator}: every cell of the map holding the
 * tile shows the same frame, a tile of the tileset drawn as its cell of the sheet. The frame shown for each tile is
 * kept in an array read by the rendering ({@link #getFrames()}), the tile itself for a tile without animation, so a
 * cell finds its frame with one read. {@link #update(double)} advances every animation by a step of game time; nothing
 * else advances them. A set or removed animation counts a change ({@link #getChanges()}), which the chunks of the map
 * follow to bake again. Allocates nothing per step; the list of animated tiles grows when an animation is set.
 * </p>
 */
final class TileAnimations
{
    /** Message of a refused step. */
    static final String ERROR_STEP = "Step not zero or positive and finite, in seconds: ";

    /** The animator of each tile, {@code null} for a tile without animation. */
    private final Animator[] animators;
    /** The tile shown by each tile: its current frame, or the tile itself without animation. */
    private final int[] frames;
    /** The animated tiles, in the order their animation was set, from {@code 0} to {@link #count} excluded. */
    private int[] animated = new int[1];
    /** The number of animated tiles. */
    private int count;
    /** The number of animations set or removed. */
    private int changes;

    /**
     * Creates the animations of a tileset, none set.
     *
     * @param tileCount The number of tiles of the tileset, positive.
     */
    TileAnimations(int tileCount)
    {
        super();

        animators = new Animator[tileCount];
        frames = new int[tileCount];
        for (int tile = 0; tile < tileCount; tile++)
        {
            frames[tile] = tile;
        }
    }

    /**
     * Checks a step of game time.
     *
     * @param stepSeconds The step, in seconds.
     * @throws IllegalArgumentException If the step is negative, infinite or not a number.
     */
    static void checkStep(double stepSeconds)
    {
        final boolean valid = stepSeconds >= 0.0 && stepSeconds < Double.POSITIVE_INFINITY;
        if (!valid)
        {
            throw new IllegalArgumentException(ERROR_STEP + stepSeconds);
        }
    }

    /**
     * Sets or removes the animation of a tile; a set animation starts at its first frame.
     *
     * @param tile The tile, a tile of the tileset.
     * @param animation The animation, its frames tiles of the tileset, or {@code null} to remove it.
     */
    void set(int tile, Animation animation)
    {
        if (animation == null)
        {
            remove(tile);
        }
        else
        {
            Animator animator = animators[tile];
            if (animator == null)
            {
                animator = new Animator();
                animators[tile] = animator;
                add(tile);
            }
            animator.play(animation);
            frames[tile] = animator.getFrame();
            changes++;
        }
    }

    /**
     * Returns the animation of a tile.
     *
     * @param tile The tile, a tile of the tileset.
     * @return The animation, {@code null} if none.
     */
    Animation get(int tile)
    {
        final Animator animator = animators[tile];
        if (animator == null)
        {
            return null;
        }
        return animator.getAnimation();
    }

    /**
     * Tells whether a tile has an animation.
     *
     * @param tile The tile, a tile of the tileset.
     * @return {@code true} if the tile has an animation.
     */
    boolean isAnimated(int tile)
    {
        return animators[tile] != null;
    }

    /**
     * Advances every animation by a step of game time. Allocates nothing.
     *
     * @param stepSeconds The step, in seconds, zero or positive and finite.
     * @throws IllegalArgumentException If the step is negative, infinite or not a number; nothing is changed.
     */
    void update(double stepSeconds)
    {
        checkStep(stepSeconds);
        for (int i = 0; i < count; i++)
        {
            final int tile = animated[i];
            final Animator animator = animators[tile];
            animator.update(stepSeconds);
            frames[tile] = animator.getFrame();
        }
    }

    /**
     * Returns the tile shown by each tile, indexed by tile: its current frame, or the tile itself without animation.
     * The array is read by the rendering and never changed by it.
     *
     * @return The frames, shared.
     */
    int[] getFrames()
    {
        return frames;
    }

    /**
     * Returns the number of animations set or removed so far.
     *
     * @return The number of changes.
     */
    int getChanges()
    {
        return changes;
    }

    /**
     * Adds a tile to the animated tiles.
     *
     * @param tile The tile, not animated yet.
     */
    private void add(int tile)
    {
        if (count == animated.length)
        {
            final int[] grown = new int[count * 2];
            System.arraycopy(animated, 0, grown, 0, count);
            animated = grown;
        }
        animated[count] = tile;
        count++;
    }

    /**
     * Removes the animation of a tile, if any; the tile shows itself again.
     *
     * @param tile The tile.
     */
    private void remove(int tile)
    {
        if (animators[tile] != null)
        {
            animators[tile] = null;
            frames[tile] = tile;
            int index = 0;
            while (animated[index] != tile)
            {
                index++;
            }
            count--;
            System.arraycopy(animated, index + 1, animated, index, count - index);
            changes++;
        }
    }
}
