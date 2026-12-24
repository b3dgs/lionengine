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
package com.b3dgs.lionengine.showcase.fell.app.figure;

/**
 * What a small picture of a fight is, and how it moves.
 */
enum FleckKind
{
    /** A drop of blood, which leaves a spot where it falls. */
    DROP(2.0, 13.0, 0.0, 1, false, false),
    /** A clot of blood. */
    CLOT(2.0, 13.0, 0.0, 1, false, false),
    /** A splinter of a shield, its rim or its boss, which bounces and lies a while. */
    SPLINTER(5.0, 15.0, 0.36, 1, false, true),
    /** A puff of dust. */
    PUFF(0.42, 0.0, 0.0, 6, false, true),
    /** A splash of blood on the ground. */
    SPLASH(0.34, 0.0, 0.0, 6, false, false),
    /** The flash of two weapons that meet. */
    BURST(0.17, 0.0, 0.0, 5, true, false);

    /** Life, in seconds. */
    private final double life;
    /** Acceleration to the ground. */
    private final double gravity;
    /** Share of the speed kept by a bounce, {@code 0} for what ends on the ground. */
    private final double bounce;
    /** Cells played over the life. */
    private final int frames;
    /** {@code true} for what gives its own light. */
    private final boolean light;
    /** {@code true} for what fades at the end of its life. */
    private final boolean fading;

    /**
     * Creates a kind.
     *
     * @param life The life, in seconds.
     * @param gravity The acceleration to the ground.
     * @param bounce The share of the speed kept by a bounce, {@code 0} for what ends on the ground.
     * @param frames The cells played over the life.
     * @param light {@code true} for what gives its own light.
     * @param fading {@code true} for what fades at the end of its life.
     */
    FleckKind(double life, double gravity, double bounce, int frames, boolean light, boolean fading)
    {
        this.life = life;
        this.gravity = gravity;
        this.bounce = bounce;
        this.frames = frames;
        this.light = light;
        this.fading = fading;
    }

    /**
     * Returns the life.
     *
     * @return The life, in seconds.
     */
    double getLife()
    {
        return life;
    }

    /**
     * Returns the acceleration to the ground.
     *
     * @return The acceleration, in meters per second squared.
     */
    double getGravity()
    {
        return gravity;
    }

    /**
     * Returns the share of the speed kept by a bounce.
     *
     * @return The share, {@code 0} for what ends on the ground.
     */
    double getBounce()
    {
        return bounce;
    }

    /**
     * Returns the cells played over the life.
     *
     * @return The number of cells.
     */
    int getFrames()
    {
        return frames;
    }

    /**
     * Tells whether it gives its own light.
     *
     * @return {@code false} for what takes the light of the hour.
     */
    boolean isLight()
    {
        return light;
    }

    /**
     * Tells whether it fades.
     *
     * @return {@code true} for what fades at the end of its life.
     */
    boolean isFading()
    {
        return fading;
    }
}
