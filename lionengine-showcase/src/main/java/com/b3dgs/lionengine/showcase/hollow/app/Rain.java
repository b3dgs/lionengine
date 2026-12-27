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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticlePainter;
import com.b3dgs.lionengine.graphics.ParticleRange;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.Precipitation;

/**
 * The drops of the rain over the hollow: a {@link Precipitation} that fills the frame, as dense as the rain of the
 * {@link Weather} asks and carried by its wind (REQ-PART-010).
 *
 * <p>
 * The rain is drawn over the frame at its own size, whatever the zoom of the camera, and stays with the ground when the
 * camera moves (ADR-0352): a meter of its emitter is a pixel of the frame, from the world origin, Y up. The hollow is
 * seen from above, so that the drops have no ground: they cross the frame, and the splashes are those of
 * {@link Particles}. The drops have a random source of their own, seeded by the hunt: they change neither the weather
 * nor the hunt. Runtime thread only.
 * </p>
 */
final class Rain
{
    /** Fall of a drop without wind, in pixels per second. */
    static final double FALL = 685.0;
    /** Drift the full wind gives to a drop, in pixels per second. */
    static final double DRIFT = 320.0;
    /** Lean of a drop under the full wind, in degrees. */
    static final double LEAN = 22.0;
    /** Length of a drop, in pixels. */
    static final double LENGTH = 9.0;

    /** Share of the fall the fastest drops have more, and the slowest less. */
    private static final double SPREAD = 0.11;
    /** Sizes of the drops, in pixels: they only spread the fall, every drop being drawn with the same length. */
    private static final ParticleRange SIZES = new ParticleRange(LENGTH - 1.0, LENGTH + 1.0);
    /** Drag that brings a drop to its fall and to the wind, per second. */
    private static final double DRAG = 10.0;
    /** Life of a drop, in seconds: far more than the time to cross the frame. */
    private static final double LIFE = 5.0;
    /** Most drops alive: those of the frame, of its margins and of what a zoom adds to it in a step. */
    private static final int CAPACITY = 5 * Weather.DROPS;
    /** Color of a drop. */
    private static final int COLOR = 0xFFB4C8E0;
    /** Opacity of a drop. */
    private static final float ALPHA = 0.55F;

    /** The white pixel the drops are drawn with. */
    private final SpriteSheet speck;
    /** The random source of the drops. */
    private final RandomSource random = new RandomSource(0L);
    /** The drops. */
    private final ParticleEmitter emitter;
    /** What fills the frame with them. */
    private final Precipitation precipitation;
    /** What the camera shows at the end of a step. */
    private final CameraView view = new CameraView();
    /** Draws a drop. */
    private final ParticlePainter painter = this::paint;
    /** Lean of the drops in the frame drawn, in degrees. */
    private float angle;

    /**
     * Creates a rain without drop.
     *
     * @param speck The sheet of one white pixel the drops are drawn with, packed with the images of the game.
     */
    Rain(SpriteSheet speck)
    {
        super();

        this.speck = speck;
        emitter = new ParticleEmitter(new ParticleDefinitionBuilder().speed(ParticleRange.of(0.0))
                                                                     .life(ParticleRange.of(LIFE))
                                                                     .gravity(0.0, -FALL * DRAG)
                                                                     .drag(DRAG)
                                                                     .size(SIZES, SIZES)
                                                                     .build(),
                                      CAPACITY,
                                      random,
                                      speck);
        precipitation = new Precipitation(emitter);
        precipitation.setFallSpread(SPREAD);
    }

    /**
     * Clears the drops, before a hunt.
     *
     * @param seed The seed of the hunt: the same seed gives the same drops.
     */
    void reset(long seed)
    {
        random.reseed(RandomSource.mix64(seed));
        precipitation.clear();
    }

    /**
     * Advances the drops by a step, over what the camera shows at the end of the step.
     *
     * @param weather The weather, after its step.
     * @param camera The camera, after its step.
     * @param seconds The time of the step, in seconds; {@code 0} while paused, for the drops to follow the camera.
     */
    void update(Weather weather, Camera camera, double seconds)
    {
        final double strength = weather.getRain();
        if (strength > 0.0 || emitter.getCount() > 0)
        {
            view.sample(camera, 1.0);
            emitter.setWind(weather.getWind() * DRIFT, 0.0);
            precipitation.setDensity(strength * Weather.DROPS / (Game.WIDTH * Game.HEIGHT));
            precipitation.update(seconds, view.getPixelX(), view.getPixelY(), Game.WIDTH, Game.HEIGHT);
        }
        else
        {
            precipitation.clear();
        }
    }

    /**
     * Draws the drops.
     *
     * @param commands The render commands of the frame.
     * @param wind The wind, from {@code 0} to {@code 1}: the drops lean with it.
     * @param pixelX The left edge of the frame, in pixels of the frame from the world origin, the zoom included.
     * @param pixelY The bottom edge of the frame, in pixels of the frame from the world origin, Y up.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, double wind, int pixelX, int pixelY, double alpha)
    {
        angle = (float) (wind * LEAN);
        emitter.render(commands, 1.0, -pixelX, (double) pixelY + Game.HEIGHT, alpha, painter);
    }

    /**
     * Draws a drop: a thin streak that leans under the wind.
     *
     * @param commands The render commands of the frame.
     * @param drops The drops.
     * @param index The drop.
     * @param x The horizontal position of the drop, in pixels of the frame.
     * @param y The vertical position of the drop, in pixels of the frame, Y down.
     */
    private void paint(CommandBuffer commands, ParticleEmitter drops, int index, double x, double y)
    {
        speck.draw(commands, 0)
             .position((float) x, (float) y)
             .scale(1.0F, (float) LENGTH)
             .rotation(angle)
             .tint(COLOR)
             .alpha(ALPHA)
             .layer(View.SKY_LAYER);
    }

    /**
     * Returns the drops.
     *
     * @return The emitter, for the tests.
     */
    ParticleEmitter getEmitter()
    {
        return emitter;
    }

    /**
     * Releases the drops; the white pixel belongs to the sheets of the game.
     */
    void release()
    {
        emitter.close();
    }
}
