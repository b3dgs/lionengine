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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;

/**
 * The particles of the game (ADR-0311): the dust at the feet of the fox and the sparkles of the coins taken. Updated by
 * the play scene after each step of the stage, never while it is paused, and drawn with the stage.
 */
final class Particles
{
    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param assets The assets, for the frames of a sparkle.
     * @param textures The texture store of the render backend, for the white pixel of the dust.
     * @return The particles.
     */
    static Particles create(Resources resources, Assets assets, TextureStore textures)
    {
        return new Particles(Dust.create(resources, textures), Sparkles.create(resources, assets.getSparkles()));
    }

    /** The dust at the feet of the fox. */
    private final Dust dust;
    /** The sparkles of the coins taken. */
    private final Sparkles sparkles;

    /**
     * Creates the particles.
     *
     * @param dust The dust at the feet of the fox.
     * @param sparkles The sparkles of the coins taken.
     */
    private Particles(Dust dust, Sparkles sparkles)
    {
        this.dust = dust;
        this.sparkles = sparkles;
    }

    /**
     * Removes every particle, before a game.
     */
    void reset()
    {
        dust.reset();
        sparkles.reset();
    }

    /**
     * Advances the particles by a step of the stage and throws those of the step: the dust of the fox of the current
     * life, none while it runs round a loop and no landing puff where it leaves the loop, and the sparkles of the coins
     * taken.
     *
     * @param stage The stage, after its step.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double seconds)
    {
        final Actors actors = stage.getActors();
        final long fox = actors.getHero();
        dust.update(actors.getTransformables().get(fox),
                    actors.getJumpables().get(fox).isGrounded(),
                    stage.getState() == StageState.PLAYING && !actors.isOnLoop(),
                    stage.getWaterHeight(),
                    seconds);
        sparkles.update(stage, seconds);
    }

    /**
     * Adds every particle to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param view The view of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, ViewTransform view, double alpha)
    {
        dust.render(commands, view, alpha);
        sparkles.render(commands, view, alpha);
    }

    /**
     * Returns the dust at the feet of the fox.
     *
     * @return The dust.
     */
    Dust getDust()
    {
        return dust;
    }

    /**
     * Returns the sparkles of the coins taken.
     *
     * @return The sparkles.
     */
    Sparkles getSparkles()
    {
        return sparkles;
    }

    /**
     * Releases the emitters; the frames of a sparkle belong to the sheets of the game.
     */
    void release()
    {
        dust.release();
        sparkles.release();
    }
}
