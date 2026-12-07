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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The particles of the flight, kept together: the sparks of the hits ({@link Sparks}), the glow of the engine of the
 * moth ({@link Trail}) and the shards of the explosions ({@link Debris}) (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * Each is advanced by the drawing with the update steps, and drawn here in one call. Runtime thread only.
 * </p>
 */
final class Particles
{
    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     * @return The particles.
     */
    static Particles create(Resources resources, TextureStore textures)
    {
        return new Particles(Sparks.create(resources, textures),
                             Trail.create(resources, textures),
                             Debris.create(resources, textures));
    }

    /** The sparks of the hits. */
    private final Sparks sparks;
    /** The glow of the engine of the moth. */
    private final Trail trail;
    /** The shards of the explosions. */
    private final Debris debris;

    /**
     * Creates the particles.
     *
     * @param sparks The sparks of the hits.
     * @param trail The glow of the engine of the moth.
     * @param debris The shards of the explosions.
     */
    private Particles(Sparks sparks, Trail trail, Debris debris)
    {
        this.sparks = sparks;
        this.trail = trail;
        this.debris = debris;
    }

    /**
     * Removes every particle, before a flight.
     */
    void reset()
    {
        sparks.reset();
        trail.reset();
        debris.reset();
    }

    /**
     * Throws the particles of a step, then advances every particle by the step.
     *
     * @param stage The flight, just updated.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double seconds)
    {
        sparks.update(stage, seconds);
        trail.update(stage, seconds);
        debris.update(stage, seconds);
    }

    /**
     * Adds every particle to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param transform The view transform of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, ViewTransform transform, double alpha)
    {
        trail.render(commands, transform, alpha);
        debris.render(commands, transform, alpha);
        sparks.render(commands, transform, alpha);
    }

    /**
     * Returns the sparks of the hits.
     *
     * @return The sparks.
     */
    Sparks getSparks()
    {
        return sparks;
    }

    /**
     * Returns the glow of the engine of the moth.
     *
     * @return The glow.
     */
    Trail getTrail()
    {
        return trail;
    }

    /**
     * Returns the shards of the explosions.
     *
     * @return The shards.
     */
    Debris getDebris()
    {
        return debris;
    }

    /**
     * Releases every emitter and its texture.
     */
    void release()
    {
        sparks.release();
        trail.release();
        debris.release();
    }
}
