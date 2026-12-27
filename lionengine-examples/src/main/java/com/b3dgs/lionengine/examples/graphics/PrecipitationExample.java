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
package com.b3dgs.lionengine.examples.graphics;

import java.util.function.Consumer;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleRange;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.scenery.Precipitation;

/**
 * A rain that fills what a camera shows, with a splash where each drop lands, and a snow in two depths (REQ-PART-009,
 * REQ-PART-010, ADR-0509, ADR-0510).
 *
 * <p>
 * Rain: the camera moves to the right and back out, a gust blows, and the frame stays full of drops at the same
 * density: the precipitation is given, at each step, the rectangle of the world the camera shows. The drops are drawn
 * from a streak that points to the right, turned where each drop goes
 * ({@link ParticleDefinitionBuilder#aligned(boolean)}), so that they lean with the wind. The long drops fall faster
 * than the short ones ({@link Precipitation#setFallSpread(double)}), and a long drop makes a larger splash
 * ({@link ParticleEmitter#getLandingSize(int)}).
 * </p>
 *
 * <p>
 * Snow: one emitter and one precipitation by depth, each given the rectangle the projection of the scene shows at its
 * depth and drawn at the scale of its depth: the far flakes are smaller and slower on the screen, and move less with
 * the camera. Headless; each frame is given to the caller.
 * </p>
 *
 * @since 11.0.0
 */
public final class PrecipitationExample
{
    /** Density of the rain, in drops by square meter. */
    public static final double RAIN_DENSITY = 1.5;
    /** Density of the snow, in flakes by square meter. */
    public static final double SNOW_DENSITY = 1.0;
    /** Height of the ground, in meters. */
    public static final double GROUND = 0.0;
    /** Wind of the gust, in meters per second. */
    public static final double GUST = 6.0;
    /** Capacity of the emitters: the density over the largest view, with room for the margin. */
    public static final int CAPACITY = 2048;
    /** Share of the fall the longest drops have more, and the shortest less. */
    public static final double FALL_SPREAD = 0.2;
    /** Droplets of the splash of a long drop, one more than that of a short one. */
    public static final int DROPLETS = 2;
    /** Steps run, at 60 steps per second. */
    public static final int STEPS = 180;
    /** Layer of the drops and of the flakes. */
    public static final int FALL_LAYER = 1;
    /** Layer of the splashes. */
    public static final int SPLASH_LAYER = 2;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Seed of the random sources. */
    private static final long SEED = 7L;
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.8;
    /** Drag of a drop, per second: it falls at 12.25 meters per second. */
    private static final double DROP_DRAG = 0.8;
    /** Drag of a flake, per second: it falls at 1.4 meters per second. */
    private static final double FLAKE_DRAG = 7.0;
    /** Life of a drop, a flake and a droplet, in seconds, longer than the time to cross the view or to fall back. */
    private static final double LIFE = 30.0;
    /** Mean length of a drop, in meters. */
    private static final double DROP_SIZE = 0.5;
    /** Lengths of the drops, in meters. */
    private static final ParticleRange DROP_SIZES = new ParticleRange(DROP_SIZE * 0.6, DROP_SIZE * 1.4);
    /** Size of a flake, in meters. */
    private static final double FLAKE_SIZE = 0.08;
    /** Color of the water. */
    private static final int WATER = 0xA0B8D8;
    /** Direction of the droplets, in degrees. */
    private static final double UP = 90.0;
    /** Spread of the droplets, in degrees. */
    private static final double SPREAD = 120.0;
    /** Move of the camera, in meters per step. */
    private static final double PAN = 0.05;
    /** Zoom the camera moves back to. */
    private static final double ZOOM = 0.5;
    /** Steps before the gust. */
    private static final int CALM_STEPS = STEPS / 2;

    /**
     * Private constructor.
     */
    private PrecipitationExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the builder of what the air holds: it takes the wind in a time that depends on its drag.
     *
     * @param drag The drag, per second.
     * @param size The size, in meters.
     * @return The builder.
     */
    private static ParticleDefinitionBuilder falling(double drag, double size)
    {
        return new ParticleDefinitionBuilder().gravity(0.0, GRAVITY)
                                              .drag(drag)
                                              .life(ParticleRange.of(LIFE))
                                              .size(ParticleRange.of(size), ParticleRange.of(size));
    }

    /**
     * Returns the definition of the drops, of several lengths, turned where they go.
     *
     * @return The definition.
     */
    private static ParticleDefinition drop()
    {
        return falling(DROP_DRAG, DROP_SIZE).size(DROP_SIZES, DROP_SIZES).color(WATER, WATER).aligned(true).build();
    }

    /**
     * Lets the rain fall over a camera that moves.
     *
     * @param camera The camera, moved by the example.
     * @param streak The sheet of a drop drawn pointing to the right.
     * @param textures The textures of the render backend.
     * @param presenter Receives the commands of each frame.
     * @return The number of drops that landed.
     */
    public static int runRain(Camera camera,
                              SpriteSheet streak,
                              TextureStore textures,
                              Consumer<CommandBuffer> presenter)
    {
        final CommandBuffer commands = new CommandBuffer(camera.getFrameWidth(), camera.getFrameHeight(), CAPACITY);
        final RandomSource random = new RandomSource(SEED);
        final CameraView view = new CameraView();
        final ParticleDefinition droplet = falling(0.0, FLAKE_SIZE).color(WATER, WATER).direction(UP, SPREAD).build();
        int landed = 0;
        // #region precipitation
        try (ParticleEmitter rain = new ParticleEmitter(drop(), CAPACITY, random, streak);
             ParticleEmitter splashes = new ParticleEmitter(droplet, CAPACITY, random, textures))
        {
            rain.setLayer(FALL_LAYER);
            rain.setGround(GROUND);
            splashes.setLayer(SPLASH_LAYER);
            splashes.setGround(GROUND);
            final Precipitation shower = new Precipitation(rain);
            shower.setDensity(RAIN_DENSITY);
            shower.setFallSpread(FALL_SPREAD);
            camera.getZoom().animate(ZOOM, STEPS * STEP);
            for (int step = 0; step < STEPS; step++)
            {
                camera.capture();
                camera.translate(PAN, 0.0);
                camera.update(STEP);
                view.sample(camera, 1.0);
                rain.setWind(step < CALM_STEPS ? 0.0 : GUST, 0.0);
                shower.update(STEP, view.getLeft(), view.getBottom(), view.getWidth(), view.getHeight());
                splashes.update(STEP);
                for (int i = 0; i < rain.getLandingCount(); i++)
                {
                    splashes.setPosition(rain.getLandingX(i), rain.getLandingY(i));
                    splashes.burst(rain.getLandingSize(i) > DROP_SIZE ? DROPLETS : DROPLETS - 1);
                }
                landed += rain.getLandingCount();
                commands.clear();
                rain.render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), 1.0);
                splashes.render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), 1.0);
                presenter.accept(commands);
            }
        }
        // #endregion precipitation
        return landed;
    }

    /**
     * Lets the snow fall at two depths of a scene whose camera moves.
     *
     * @param projection The projection of the scene, its camera moved by the example.
     * @param near The depth of the near flakes, in meters.
     * @param far The depth of the far flakes, in meters.
     * @param textures The textures of the render backend.
     * @param presenter Receives the commands of each frame: the far flakes, then the near ones.
     */
    public static void runSnow(Projection projection,
                               double near,
                               double far,
                               TextureStore textures,
                               Consumer<CommandBuffer> presenter)
    {
        final CommandBuffer commands = new CommandBuffer(projection.getFrameWidth(),
                                                         projection.getFrameHeight(),
                                                         CAPACITY);
        final RandomSource random = new RandomSource(SEED);
        final ParticleDefinition flake = falling(FLAKE_DRAG, FLAKE_SIZE).build();
        try (ParticleEmitter farFlakes = new ParticleEmitter(flake, CAPACITY, random, textures);
             ParticleEmitter nearFlakes = new ParticleEmitter(flake, CAPACITY, random, textures))
        {
            final Precipitation farSnow = new Precipitation(farFlakes);
            final Precipitation nearSnow = new Precipitation(nearFlakes);
            farSnow.setDensity(SNOW_DENSITY);
            nearSnow.setDensity(SNOW_DENSITY);
            for (int step = 0; step < STEPS; step++)
            {
                projection.setCamera(projection.getCameraX() + PAN, projection.getCameraY(), projection.getCameraZ());
                update(farSnow, projection, far);
                update(nearSnow, projection, near);
                commands.clear();
                render(farFlakes, commands, projection, far);
                render(nearFlakes, commands, projection, near);
                presenter.accept(commands);
            }
        }
    }

    // #region precipitation-depth
    /**
     * Updates a precipitation over what a projection shows at a depth.
     *
     * @param snow The precipitation.
     * @param projection The projection.
     * @param z The depth, in meters.
     */
    private static void update(Precipitation snow, Projection projection, double z)
    {
        final double left = projection.toWorldX(0.0, z);
        final double bottom = projection.toWorldY(projection.getFrameHeight(), z);
        final double width = projection.toWorldX(projection.getFrameWidth(), z) - left;
        final double height = projection.toWorldY(0.0, z) - bottom;
        snow.update(STEP, left, bottom, width, height);
    }

    /**
     * Draws the flakes of a depth at its scale.
     *
     * @param flakes The flakes.
     * @param commands The commands of the frame.
     * @param projection The projection.
     * @param z The depth, in meters.
     */
    private static void render(ParticleEmitter flakes, CommandBuffer commands, Projection projection, double z)
    {
        flakes.render(commands,
                      projection.getScale(z) * projection.getPixelsPerUnit(),
                      projection.toScreenX(0.0, z),
                      projection.toScreenY(0.0, z),
                      1.0);
    }
    // #endregion precipitation-depth
}
