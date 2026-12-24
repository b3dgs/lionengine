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
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.scenery.DepthLayer;

/**
 * A crow on its perch: it looks around, takes off when it is scared, turns over the moor and comes back.
 */
final class Crow
{
    /** First frame of a perched crow, after those of the wing beat. */
    private static final int BEAT = 6;
    /** Poses of a perched crow: standing, looking back, pecking. */
    private static final int POSES = 3;
    /** Frames of the wing beat in a second. */
    private static final double RATE = 11.0;
    /** Distance the picture is drawn for, in meters. */
    private static final double DISTANCE = 14.0;
    /** Part of a flight taken to leave the perch, and to come back to it. */
    private static final double LEAVE = 0.3;
    /** Shortest and longest flight, in seconds. */
    private static final double[] FLIGHT =
    {
        5.5, 8.5
    };
    /** Longest time before a scared crow takes off, in seconds. */
    private static final double SURPRISE = 0.35;
    /** Shortest and longest radius of the circle, in meters. */
    private static final double[] RADIUS =
    {
        2.2, 4.0
    };
    /** Lowest and highest rise over the perch, in meters. */
    private static final double[] RISE =
    {
        1.4, 2.8
    };
    /** Shortest and longest time in a pose, in seconds. */
    private static final double[] POSE =
    {
        0.6, 3.2
    };
    /** Depth of the circle, for its width. */
    private static final double DEPTH = 0.4;
    /** Degrees of a flight: two turns. */
    private static final double TURNS = 720.0;
    /** A turn, in degrees. */
    private static final double TURN = 360.0;
    /** Seconds a crow takes to leave the moor, and to come back. */
    private static final double JOURNEY = 3.2;
    /** Way it goes, in meters: out of the widest view. */
    private static final double FAR = 17.0;
    /** Height it climbs, in meters. */
    private static final double HIGH = 3.6;
    /** Time between two places compared for the way the crow looks, in seconds. */
    private static final double AHEAD = 0.05;

    /**
     * Draws a number of a range.
     *
     * @param random The source.
     * @param range The lowest and the highest number.
     * @return The number.
     */
    private static double draw(RandomSource random, double... range)
    {
        return random.nextDouble(range[0], range[1]);
    }

    /** The layer it is drawn on. */
    private final DepthLayer layer;
    /** Its picture. */
    private final Sprite sprite;
    /** Its handle in the layer. */
    private final int handle;
    /** Place of the perch, in meters. */
    private final double perchX;
    /** Height of the perch, in meters. */
    private final double perchY;
    /** Depth of the perch, in meters. */
    private final double perchZ;
    /** Seconds since it took off, below {@code 0} before. */
    private double flown;
    /** Seconds of its flight, {@code 0} when it is perched. */
    private double airTime;
    /** Radius of its circle, in meters, below {@code 0} the other way around. */
    private double turnRadius;
    /** Rise over the perch, in meters. */
    private double climb;
    /** Seconds it keeps its pose. */
    private double still;
    /** Its pose. */
    private int stance;
    /** How far it is from the moor, {@code 1} when it is gone. */
    private double gone;

    /**
     * Puts a crow on its perch.
     *
     * @param layer The layer it is drawn on.
     * @param sprite Its picture, its own.
     * @param perch The place, the height and the depth of the perch, in meters.
     */
    Crow(DepthLayer layer, Sprite sprite, double... perch)
    {
        super();

        this.layer = layer;
        this.sprite = sprite;
        perchX = perch[0];
        perchY = perch[1];
        perchZ = perch[2];
        handle = layer.add(sprite, perchX, perchY, perchZ);
    }

    /**
     * Puts the crow back on its perch.
     */
    void perch()
    {
        airTime = 0.0;
        still = 0.0;
        stance = 0;
        gone = 0.0;
    }

    /**
     * Makes the crow leave the moor, or come back to it.
     *
     * @param step The step, in seconds.
     * @param leaving Whether it leaves.
     */
    void leave(double step, boolean leaving)
    {
        gone = Math.clamp(gone + (leaving ? step : -step) / JOURNEY, 0.0, 1.0);
    }

    /**
     * Tells whether the crow is on the moor.
     *
     * @return {@code false} once it is gone.
     */
    boolean isThere()
    {
        return gone < 1.0;
    }

    /**
     * Tells whether the crow is on its perch.
     *
     * @return {@code false} from the moment it is scared until it is back.
     */
    boolean isPerched()
    {
        return airTime <= 0.0;
    }

    /**
     * Returns the place of the crow.
     *
     * @return The place of its perch along the arena, in meters.
     */
    double getPerchX()
    {
        return perchX;
    }

    /**
     * Makes the crow take off, unless it flies.
     *
     * @param random The source of its flight.
     */
    void scare(RandomSource random)
    {
        if (isPerched())
        {
            airTime = draw(random, FLIGHT);
            flown = -random.nextDouble() * SURPRISE;
            turnRadius = draw(random, RADIUS) * (random.nextBoolean() ? 1.0 : -1.0);
            climb = draw(random, RISE);
        }
    }

    /**
     * Advances the crow by a step.
     *
     * @param step The step, in seconds.
     * @param random The source of its poses.
     * @return {@code true} if it takes another pose on its perch at this step.
     */
    boolean update(double step, RandomSource random)
    {
        boolean moved = false;
        if (isPerched())
        {
            still -= step;
            if (still <= 0.0)
            {
                still = draw(random, POSE);
                stance = random.nextInt(POSES);
                moved = true;
            }
        }
        else
        {
            flown += step;
            if (flown >= airTime)
            {
                perch();
            }
        }
        return moved;
    }

    /**
     * Places the crow for a frame.
     *
     * @param lag The time of the frame after the last step, in seconds, {@code 0} or below.
     */
    void place(double lag)
    {
        final double scale = DISTANCE / StageCamera.DISTANCE;
        final double at = flown + lag;
        layer.setVisible(handle, isThere());
        if (gone > 0.0)
        {
            travel();
        }
        else if (isPerched() || at <= 0.0)
        {
            sprite.setFrame(BEAT + stance);
            layer.setPosition(handle, perchX, perchY, perchZ);
            layer.setScale(handle, perchX > 0.0 ? -scale : scale, scale);
        }
        else
        {
            final double part = at / airTime;
            final double away = getAway(part);
            final double angle = part * TURNS;
            final double x = getOffset(part);
            sprite.setFrame((int) (at * RATE) % BEAT);
            layer.setPosition(handle,
                              perchX + x,
                              perchY + away * (climb + DEPTH * Angles.sin(angle)),
                              perchZ + away * Math.abs(turnRadius) * DEPTH * (1.0 - Angles.cos(angle)));
            layer.setScale(handle, getOffset(part + AHEAD / airTime) < x ? -scale : scale, scale);
        }
    }

    /**
     * Places the crow on its way to or from the moor.
     */
    private void travel()
    {
        final double scale = DISTANCE / StageCamera.DISTANCE;
        final double away = gone * gone;
        final double side = perchX > 0.0 ? 1.0 : -1.0;
        sprite.setFrame((int) (gone * JOURNEY * RATE) % BEAT);
        layer.setPosition(handle, perchX + side * away * FAR, perchY + gone * HIGH, perchZ);
        layer.setScale(handle, side * scale, scale);
    }

    /**
     * Returns how far from its perch a flying crow is.
     *
     * @param part The part of the flight done.
     * @return {@code 0} on the perch, {@code 1} on its circle.
     */
    private static double getAway(double part)
    {
        return Easing.SMOOTHSTEP.apply(Math.clamp(Math.min(part, 1.0 - part) / LEAVE, 0.0, 1.0));
    }

    /**
     * Returns the place of a flying crow along the arena.
     *
     * @param part The part of the flight done.
     * @return The place from the perch, in meters.
     */
    private double getOffset(double part)
    {
        return getAway(part) * turnRadius * Angles.sin(part * TURNS % TURN);
    }
}
