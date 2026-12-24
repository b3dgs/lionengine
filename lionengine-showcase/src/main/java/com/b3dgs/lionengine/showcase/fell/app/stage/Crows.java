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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.scenery.DepthLayer;

/**
 * The crows of the moor: some on the standing stones and on the dead tree, that a strong blow scatters, and one that
 * crosses the sky now and then. They caw when they are scared, and sometimes for no reason.
 */
final class Crows
{
    /** Number of crows. */
    static final int COUNT = 5;

    /** The perches: the place, the height and the depth of each, in meters. */
    private static final double[][] PERCHES =
    {
        {
            -3.7, 2.02, 13.99
        },
        {
            -4.76, 2.56, 7.39
        },
        {
            4.31, 3.16, 7.99
        },
        {
            6.84, 3.46, 7.99
        }
    };
    /** Strength of a blow that scatters the crows. */
    private static final double SCARE = 0.55;
    /** Chance that a crow caws when it moves on its perch. */
    private static final double CHATTER = 0.07;
    /** Shortest time between two passages in the sky, in seconds. */
    private static final double PASSAGE_MIN = 14.0;
    /** Longest time between two passages in the sky, in seconds. */
    private static final double PASSAGE_MAX = 34.0;
    /** Half the way of a passage, in meters. */
    private static final double PASSAGE_WAY = 17.0;
    /** Speed of a passage, in meters per second. */
    private static final double PASSAGE_SPEED = 4.2;
    /** Height of a passage, in meters. */
    private static final double PASSAGE_HEIGHT = 5.4;
    /** Depth of a passage, in meters. */
    private static final double PASSAGE_DEPTH = 16.0;
    /** Sway of a passage, in meters. */
    private static final double PASSAGE_SWAY = 0.35;
    /** Degrees of the sway in a meter. */
    private static final double PASSAGE_TURN = 55.0;
    /** Scale of the crow of a passage. */
    private static final double PASSAGE_SCALE = 1.4;
    /** A turn, in degrees. */
    private static final double TURN = 360.0;
    /** Frames of the wing beat. */
    private static final int BEAT = 6;
    /** Frames of the wing beat in a second. */
    private static final double RATE = 10.0;

    /** The source of everything they do. */
    private final RandomSource random = new RandomSource(0L);
    /** The layer they are drawn on. */
    private final DepthLayer layer;
    /** Those with a perch. */
    private final Crow[] perched = new Crow[PERCHES.length];
    /** The picture of the one that passes. */
    private final Sprite passing;
    /** Its handle in the layer. */
    private final int handle;
    /** Way of the one that passes since it appeared, in meters; below {@code 0} before. */
    private double way;
    /** Whether it goes to the left. */
    private boolean leftward;
    /** Place of the last caw, not a number for none. */
    private double caw = Double.NaN;

    /**
     * Puts the crows on their perches.
     *
     * @param pictures The pictures.
     * @param layer The layer they are drawn on, among the things of the moor.
     */
    Crows(Pictures pictures, DepthLayer layer)
    {
        super();

        this.layer = layer;
        final Sprite[] sprites = pictures.scenery("crow", COUNT);
        for (int i = 0; i < perched.length; i++)
        {
            perched[i] = new Crow(layer, sprites[i], PERCHES[i]);
        }
        passing = sprites[COUNT - 1];
        handle = layer.add(passing, 0.0, PASSAGE_HEIGHT, PASSAGE_DEPTH);
        start(0L);
    }

    /**
     * Puts every crow back on its perch.
     *
     * @param seed The seed of what they do.
     */
    void start(long seed)
    {
        random.reseed(seed);
        for (final Crow crow : perched)
        {
            crow.perch();
        }
        caw = Double.NaN;
        waitPassage();
    }

    /**
     * Draws the time and the side of the next passage.
     */
    private void waitPassage()
    {
        way = -random.nextDouble(PASSAGE_MIN, PASSAGE_MAX) * PASSAGE_SPEED;
        leftward = random.nextBoolean();
    }

    /**
     * Scatters the crows if a blow is strong enough.
     *
     * @param strength The strength of the blow, in {@code [0, 1]}.
     */
    void shake(double strength)
    {
        if (strength >= SCARE)
        {
            for (final Crow crow : perched)
            {
                if (crow.isPerched() && crow.isThere())
                {
                    crow.scare(random);
                    caw = crow.getPerchX();
                }
            }
        }
    }

    /**
     * Advances the crows by a step.
     *
     * @param step The step, in seconds.
     * @param stormy Whether there is a storm or a gale of dust: they leave the moor, and come back after it.
     */
    void update(double step, boolean stormy)
    {
        for (final Crow crow : perched)
        {
            crow.leave(step, stormy);
            final boolean moved = crow.update(step, random) && random.nextDouble() < CHATTER;
            if (moved && crow.isThere())
            {
                caw = crow.getPerchX();
            }
        }
        final double before = way;
        // None starts to cross the sky in a storm.
        way += stormy && way <= 0.0 ? 0.0 : PASSAGE_SPEED * step;
        if (before < PASSAGE_WAY && way >= PASSAGE_WAY)
        {
            caw = 0.0;
        }
        if (way > 2.0 * PASSAGE_WAY)
        {
            waitPassage();
        }
    }

    /**
     * Returns the place of the caw heard since the last call, and forgets it.
     *
     * @return The place along the arena, in meters; not a number for none.
     */
    double pollCaw()
    {
        final double place = caw;
        caw = Double.NaN;
        return place;
    }

    /**
     * Returns the number of crows that fly.
     *
     * @return The number, without the one that passes.
     */
    int getFlying()
    {
        int flying = 0;
        for (final Crow crow : perched)
        {
            if (!crow.isPerched())
            {
                flying++;
            }
        }
        return flying;
    }

    /**
     * Places the crows for a frame.
     *
     * @param lag The time of the frame after the last step, in seconds, {@code 0} or below.
     */
    void place(double lag)
    {
        for (final Crow crow : perched)
        {
            crow.place(lag);
        }
        final double at = way + lag * PASSAGE_SPEED;
        layer.setVisible(handle, at > 0.0);
        if (at > 0.0)
        {
            final double x = at - PASSAGE_WAY;
            passing.setFrame((int) (at / PASSAGE_SPEED * RATE) % BEAT);
            layer.setPosition(handle,
                              leftward ? -x : x,
                              PASSAGE_HEIGHT + PASSAGE_SWAY * Angles.sin(at * PASSAGE_TURN % TURN),
                              PASSAGE_DEPTH);
            layer.setScale(handle, leftward ? -PASSAGE_SCALE : PASSAGE_SCALE, PASSAGE_SCALE);
        }
    }
}
