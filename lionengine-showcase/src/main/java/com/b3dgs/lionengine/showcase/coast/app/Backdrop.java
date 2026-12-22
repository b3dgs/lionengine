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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.PerspectiveLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.coast.Course;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * What lies behind the road: the sky of the stretch, its clouds and its far scenery (ADR-0455).
 *
 * <p>
 * Each stretch has a sky that repeats sideways, a ceiling of clouds in perspective ({@link PerspectiveLayer}, its far
 * rows slower than its near ones, drifting by itself) and a line of far scenery standing on the horizon
 * ({@link ParallaxLayer}). A bend turns the three, by the angle the roadster turns each step: the far scenery by that
 * angle, the sky by a part of it. A slope moves them up or down, as the nose of the roadster goes down or up.
 * Runtime thread only; nothing is allocated after the creation.
 * </p>
 */
final class Backdrop
{
    /** Layer of the sky. */
    static final int SKY_LAYER = 0;
    /** Layer of the clouds. */
    static final int CLOUDS_LAYER = 1;
    /** Layer of the far scenery. */
    static final int FAR_LAYER = 2;

    /** Row of a sky image that falls on the horizon. */
    private static final int SKY_HORIZON = 174;
    /** Rows between the far edge of the clouds and the horizon. */
    private static final int CLOUDS_GAP = 30;
    /**
     * Pixels the backdrop turns per meter driven in a bend of 1 m per segment squared: the focal length over the
     * square of a segment.
     */
    private static final double TURN = Projector.FOCAL / (Tuning.SEGMENT * Tuning.SEGMENT);
    /** Part of the turn the sky follows. */
    private static final double SKY_FACTOR = 0.4;
    /** Part of the turn the near edge of the clouds follows. */
    private static final double CLOUDS_FACTOR = 1.4;
    /** Scale of the far edge of the clouds, in pixels per texel. */
    private static final double CLOUDS_FAR = 1.0;
    /** Scale of the near edge of the clouds, in pixels per texel. */
    private static final double CLOUDS_NEAR = 3.5;
    /** Speed of the clouds by themselves, in pixels per second at their near edge. */
    private static final double CLOUDS_DRIFT = 9.0;
    /** Part of a slope the backdrop follows: {@code 1} as a camera fixed to the roadster. */
    private static final double PITCH = 0.7;
    /** Most rows the backdrop moves up or down. */
    private static final double PITCH_LIMIT = 24.0;
    /** How fast the backdrop follows the slope, per second. */
    private static final double PITCH_RATE = 4.0;

    /** Skies, by stretch. */
    private final ParallaxLayer[] skies = new ParallaxLayer[Assets.STAGES];
    /** Far sceneries, by stretch. */
    private final ParallaxLayer[] fars = new ParallaxLayer[Assets.STAGES];
    /** Clouds, by stretch. */
    private final PerspectiveLayer[] clouds = new PerspectiveLayer[Assets.STAGES];
    /** Turn of the backdrop, in pixels, positive to the right. */
    private double scroll;
    /** Turn of the backdrop before the last step. */
    private double previousScroll;
    /** Rows the backdrop is moved down by the slope. */
    private double shift;
    /** Rows the backdrop was moved down before the last step. */
    private double previousShift;

    /**
     * Creates the backdrop over the images of the game.
     *
     * @param assets The images.
     */
    Backdrop(Assets assets)
    {
        for (int stage = 0; stage < Assets.STAGES; stage++)
        {
            skies[stage] = new ParallaxLayer(assets.getSky(stage));
            skies[stage].setFactor(SKY_FACTOR, 1.0);
            skies[stage].setOffset(0.0, Projector.HORIZON - (double) SKY_HORIZON);
            skies[stage].setLayer(SKY_LAYER);
            final int farHeight = assets.getFar(stage).getHeight();
            fars[stage] = new ParallaxLayer(assets.getFar(stage));
            fars[stage].setFactor(1.0, 1.0);
            fars[stage].setOffset(0.0, Projector.HORIZON - (double) farHeight);
            fars[stage].setLayer(FAR_LAYER);
            final int cloudsHeight = assets.getClouds(stage).getHeight();
            clouds[stage] = new PerspectiveLayer(assets.getClouds(stage));
            clouds[stage].setOrientation(PerspectiveLayer.Orientation.CEILING);
            clouds[stage].setScale(CLOUDS_FAR, CLOUDS_NEAR);
            clouds[stage].setFactor(CLOUDS_FACTOR, 1.0);
            clouds[stage].setOffset(0.0, Projector.HORIZON - (double) CLOUDS_GAP - cloudsHeight);
            clouds[stage].setDrift(CLOUDS_DRIFT);
            clouds[stage].setLayer(CLOUDS_LAYER);
        }
    }

    /**
     * Puts the backdrop back where a run starts.
     */
    void reset()
    {
        scroll = 0.0;
        previousScroll = 0.0;
        shift = 0.0;
        previousShift = 0.0;
    }

    /**
     * Turns the backdrop by one update step of the roadster.
     *
     * @param race The run.
     * @param stepSeconds The step, in seconds.
     */
    void update(Race race, double stepSeconds)
    {
        final Course course = race.getCourse();
        final int segment = course.getSegment(race.getZ());
        previousScroll = scroll;
        previousShift = shift;
        scroll += course.getBend(segment) * race.getSpeed() * stepSeconds * TURN;
        final double slope = (course.getHeight(segment + 1) - course.getHeight(segment)) / Tuning.SEGMENT;
        final double target = Math.clamp(-slope * Projector.FOCAL * PITCH, -PITCH_LIMIT, PITCH_LIMIT);
        shift += (target - shift) * Math.min(1.0, PITCH_RATE * stepSeconds);
        for (final PerspectiveLayer layer : clouds)
        {
            layer.advance(stepSeconds);
        }
    }

    /**
     * Draws the backdrop of a stretch.
     *
     * @param commands The render commands of the frame.
     * @param stage The stretch, from {@code 0}.
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    void render(CommandBuffer commands, int stage, double alpha)
    {
        final double turn = previousScroll + (scroll - previousScroll) * alpha;
        final double rows = previousShift + (shift - previousShift) * alpha;
        skies[stage].render(commands, turn, rows, Game.WIDTH, Game.HEIGHT);
        clouds[stage].render(commands, turn, rows, Game.WIDTH, Game.HEIGHT);
        fars[stage].render(commands, turn, rows, Game.WIDTH, Game.HEIGHT);
    }

    /**
     * Returns the rows the backdrop is moved down by the slope.
     *
     * @return The rows, negative up.
     */
    double getShift()
    {
        return shift;
    }

    /**
     * Returns the turn of the backdrop.
     *
     * @return The turn, in pixels, positive to the right.
     */
    double getScroll()
    {
        return scroll;
    }
}
