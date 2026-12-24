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
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * What floats over the moor: dry leaves in the wind while there is light, fireflies in the night. Each one is a place
 * read from the time, so nothing is kept between two frames.
 */
final class Motes
{
    /** Leaves behind the soldiers. */
    private static final int LEAVES = 6;
    /** Leaves nearer than the soldiers. */
    private static final int NEAR_LEAVES = 2;
    /** Fireflies. */
    private static final int FIREFLIES = 9;
    /** Part of a turn between two motes: they never look alike. */
    private static final double SPREAD = 0.618;
    /** Half the way of a leaf, in meters. */
    private static final double WAY = 9.0;
    /** Speed of the slowest leaf, in meters per second. */
    private static final double WIND = 1.5;
    /** Speed added to the fastest leaf, in meters per second. */
    private static final double GUST = 0.9;
    /** Height of a leaf at rest, in meters. */
    private static final double LEAF_LOW = 0.25;
    /** Height of its leaps, in meters. */
    private static final double LEAP = 1.3;
    /** Degrees of its leaps in a meter. */
    private static final double LEAF_TURN = 44.0;
    /** Frames of a leaf in a second. */
    private static final double LEAF_RATE = 8.0;
    /** Nearest depth of the motes behind the soldiers, in meters. */
    private static final double DEPTH = 0.8;
    /** Depth between the nearest and the farthest, in meters. */
    private static final double DEPTH_RANGE = 5.0;
    /** Depth of the leaves nearer than the soldiers, in meters. */
    private static final double NEAR = -1.6;
    /** Half the width the fireflies are in, in meters. */
    private static final double FIELD = 6.5;
    /** Way a firefly wanders around its place, in meters. */
    private static final double WANDER = 0.7;
    /** Height of a firefly, in meters. */
    private static final double FLY_HEIGHT = 0.75;
    /** Height a firefly wanders, in meters. */
    private static final double FLY_RISE = 0.45;
    /** Slowest turn of a firefly around its place, in degrees per second. */
    private static final double FLY_TURN = 24.0;
    /** Speed of its light, in degrees per second. */
    private static final double BLINK = 130.0;
    /** A turn, in degrees. */
    private static final double TURN = 360.0;

    /** The cycle of the hours. */
    private final ThemeCycle cycle;
    /** The projection. */
    private final Projection projection;
    /** The leaves. */
    private final Sprite leaf;
    /** The fireflies. */
    private final Sprite firefly;

    /**
     * Loads the motes.
     *
     * @param pictures The pictures.
     * @param cycle The cycle of the hours.
     * @param projection The projection.
     */
    Motes(Pictures pictures, ThemeCycle cycle, Projection projection)
    {
        super();

        this.cycle = cycle;
        this.projection = projection;
        leaf = new Sprite(pictures.sheet("leaves"));
        firefly = new Sprite(pictures.sheet("fireflies"));
    }

    /**
     * Draws the motes behind the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     * @param time The time of the stage, in seconds.
     */
    void renderBack(CommandBuffer commands, int layer, double time)
    {
        final double night = cycle.getPresence(Hours.NIGHT);
        if (night < 1.0)
        {
            startLeaves(layer + Layers.MOTES, 1.0 - night);
            for (int i = 0; i < LEAVES; i++)
            {
                renderLeaf(commands, i, DEPTH + DEPTH_RANGE * (i * SPREAD % 1.0), time);
            }
        }
        if (night > 0.0)
        {
            firefly.setLayer(layer + Layers.MOTES);
            firefly.setAlpha(night);
            for (int i = 0; i < FIREFLIES; i++)
            {
                renderFirefly(commands, i, time);
            }
        }
    }

    /**
     * Draws the leaves nearer than the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer over the soldiers.
     * @param time The time of the stage, in seconds.
     */
    void renderFront(CommandBuffer commands, int layer, double time)
    {
        final double night = cycle.getPresence(Hours.NIGHT);
        if (night < 1.0)
        {
            startLeaves(layer + Layers.NEAR_MOTES, 1.0 - night);
            for (int i = 0; i < NEAR_LEAVES; i++)
            {
                renderLeaf(commands, LEAVES + i, NEAR, time);
            }
        }
    }

    /**
     * Prepares the leaves.
     *
     * @param layer Their layer.
     * @param alpha Their opacity.
     */
    private void startLeaves(int layer, double alpha)
    {
        leaf.setLayer(layer);
        leaf.setAlpha(alpha);
        leaf.setTint(cycle.getTintColor("particles"));
    }

    /**
     * Draws a leaf.
     *
     * @param commands The render commands.
     * @param index Its number.
     * @param z Its depth, in meters.
     * @param time The time of the stage, in seconds.
     */
    private void renderLeaf(CommandBuffer commands, int index, double z, double time)
    {
        final double own = index * SPREAD % 1.0;
        final double way = (own * 2.0 * WAY + time * (WIND + GUST * own)) % (2.0 * WAY);
        final double leap = Angles.sin((way * LEAF_TURN + own * TURN) % TURN);
        final double scale = projection.getScale(z);
        leaf.setFrame((int) (time * LEAF_RATE + index) % leaf.getFrameCount());
        leaf.setScale(scale, scale);
        leaf.render(commands,
                    projection.toScreenX(way - WAY, z),
                    projection.toScreenY(LEAF_LOW + LEAP * own * leap * leap, z));
    }

    /**
     * Draws a firefly.
     *
     * @param commands The render commands.
     * @param index Its number.
     * @param time The time of the stage, in seconds.
     */
    private void renderFirefly(CommandBuffer commands, int index, double time)
    {
        final double own = index * SPREAD % 1.0;
        final double z = DEPTH + DEPTH_RANGE * own;
        final double angle = (time * FLY_TURN * (1.0 + own) + own * TURN) % TURN;
        final double place = (index + own) / FIREFLIES * 2.0 * FIELD - FIELD;
        final double light = (1.0 + Angles.sin((time * BLINK + own * TURN * 2.0) % TURN)) / 2.0;
        firefly.setFrame((int) Math.rint(light * (firefly.getFrameCount() - 1)));
        firefly.render(commands,
                       projection.toScreenX(place + WANDER * Angles.sin(angle), z),
                       projection.toScreenY(FLY_HEIGHT + FLY_RISE * Angles.sin(angle * 2.0 % TURN), z));
    }
}
