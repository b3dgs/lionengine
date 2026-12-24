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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The stage of a match, as the scenes use it: the sky of the hour, the landscape, what stands on the moor and in front
 * of it, the camera that frames the two soldiers, and the hours that run (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * A step: {@link #frame(double, double, double, double)} with the places of the two soldiers, then
 * {@link #update(double)}. A frame: {@link #sample(double)} once, then {@link #renderBack(CommandBuffer, int)}, the
 * soldiers drawn by the caller at the place {@link #getOriginX()}, {@link #getGroundY()} and
 * {@link #getPixelsPerMeter()} give, then {@link #renderFront(CommandBuffer, int)}. The images are loaded by the
 * constructor, on the thread that creates the game, and released by {@link #release()}. Runtime thread only; a step
 * and a frame allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Stage
{
    /** Layers drawn behind the soldiers, counted from the layer given to {@link #renderBack(CommandBuffer, int)}. */
    public static final int BACK_LAYERS = 24;
    /** Layers drawn over the soldiers, counted from the layer given to {@link #renderFront(CommandBuffer, int)}. */
    public static final int FRONT_LAYERS = 4;

    /** Frame column of the middle of the arena at the closest view. */
    private static final double ORIGIN_X = 320.0;
    /** Frame line of the ground under the soldiers at the closest view. */
    private static final double GROUND_Y = 298.0;
    /** Frame pixels per meter at the depth of the fight, at the closest view. */
    private static final double PIXELS_PER_METER = 64.0;
    /** Color that leaves a picture as it is drawn. */
    private static final int NO_TINT = 0xFFFFFFFF;

    /** Position in the cycle of the hours, in {@code [0, 1)}. */
    private double hour;

    /**
     * Creates the stage and loads its files.
     *
     * @param resources The resources of the game, serving the files of the stage under {@code stage/}.
     * @param textures The texture store of the render backend.
     */
    public Stage(Resources resources, TextureStore textures)
    {
        super();
    }

    /**
     * Starts a match: the hour is drawn from the seed, the camera cuts to the middle of the arena at the closest view.
     *
     * @param seed The seed of the match.
     */
    public void start(long seed)
    {
        hour = (seed & Integer.MAX_VALUE) / (double) Integer.MAX_VALUE % 1.0;
    }

    /**
     * Gives the two points the camera keeps in view, before each {@link #update(double)}.
     *
     * @param leftX The place of the left soldier along the arena, in meters.
     * @param leftHeight The height of its feet over the ground, in meters.
     * @param rightX The place of the right soldier along the arena, in meters.
     * @param rightHeight The height of its feet over the ground, in meters.
     */
    public void frame(double leftX, double leftHeight, double rightX, double rightHeight)
    {
        // Scaffold: the stage is written by its own batch.
    }

    /**
     * Advances the hours, the camera and what lives on the stage by one step.
     *
     * @param stepSeconds The step, in seconds, positive.
     */
    public void update(double stepSeconds)
    {
        // Scaffold: the stage is written by its own batch.
    }

    /**
     * Shakes the camera, for a blow.
     *
     * @param strength The strength of the blow, in {@code [0, 1]}.
     */
    public void shake(double strength)
    {
        // Scaffold: the stage is written by its own batch.
    }

    /**
     * Brings the camera close to a place for a time, for the last blow of a match, then back to the framing.
     *
     * @param x The place along the arena, in meters.
     * @param seconds The time the camera stays close, in seconds, positive.
     */
    public void closeUp(double x, double seconds)
    {
        // Scaffold: the stage is written by its own batch.
    }

    /**
     * Reads the camera for a frame; every value read and drawn until the next call is of that instant.
     *
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    public void sample(double alpha)
    {
        // Scaffold: the stage is written by its own batch.
    }

    /**
     * Draws what is behind the soldiers: the sky, the landscape, the moor and what stands on it.
     *
     * @param commands The render commands.
     * @param layer The first of the {@value #BACK_LAYERS} layers to draw on.
     */
    public void renderBack(CommandBuffer commands, int layer)
    {
        // Scaffold: the stage is written by its own batch.
    }

    /**
     * Draws what is nearer than the soldiers, over them.
     *
     * @param commands The render commands.
     * @param layer The first of the {@value #FRONT_LAYERS} layers to draw on.
     */
    public void renderFront(CommandBuffer commands, int layer)
    {
        // Scaffold: the stage is written by its own batch.
    }

    /**
     * Returns the frame column of the middle of the arena ({@code x = 0}) at the depth of the fight.
     *
     * @return The column, in pixels of the frame, of the last {@link #sample(double)}.
     */
    public double getOriginX()
    {
        return ORIGIN_X;
    }

    /**
     * Returns the frame line of the ground under the soldiers.
     *
     * @return The line, in pixels of the frame, of the last {@link #sample(double)}.
     */
    public double getGroundY()
    {
        return GROUND_Y;
    }

    /**
     * Returns the scale of the depth of the fight: a soldier at {@code x} meters and {@code height} meters stands at
     * the column {@code getOriginX() + x * scale} and the line {@code getGroundY() - height * scale}.
     *
     * @return The pixels of the frame per meter, of the last {@link #sample(double)}.
     */
    public double getPixelsPerMeter()
    {
        return PIXELS_PER_METER;
    }

    /**
     * Returns the light of the hour on the soldiers.
     *
     * @return The color to multiply their pictures with, {@code 0xAARRGGBB}.
     */
    public int getFigureTint()
    {
        return NO_TINT;
    }

    /**
     * Returns the position in the cycle of the hours.
     *
     * @return The position, in {@code [0, 1)}: the cycle starts at dawn.
     */
    public double getHour()
    {
        return hour;
    }

    /**
     * Tells how much of the night is in the hour, for what is lit at night.
     *
     * @return {@code 0} by day, {@code 1} in the night, between them at dusk and before dawn.
     */
    public double getNight()
    {
        return 0.0;
    }

    /**
     * Releases the files of the stage; calling it again does nothing.
     */
    public void release()
    {
        // Scaffold: the stage is written by its own batch.
    }
}
