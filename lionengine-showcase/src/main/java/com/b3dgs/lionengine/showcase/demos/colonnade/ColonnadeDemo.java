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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * Moonlit Colonnade, the demo of depth for 2D sprites: each step reads the input and advances the walker and the walk;
 * each frame sets the camera of the projection where the walker is, then draws the scenery and the objects (ADR-0304),
 * after a first drawing from under the ground, whose picture is the reflection of the night on the wet stones
 * (ADR-0599).
 *
 * <p>
 * The view is {@link #VIEW_WIDTH} m wide at the reference depth: 32 pixels per meter there, the scale the images are
 * drawn at.
 * </p>
 *
 * @since 11.0.0
 */
public final class ColonnadeDemo implements Demo
{
    /** Width of the view at the reference depth, in meters. */
    static final double VIEW_WIDTH = 20.0;

    /** The projection. */
    private final Projection projection = new Projection(DemoKit.WIDTH, DemoKit.HEIGHT, VIEW_WIDTH);
    /** The walker. */
    private final Walk walk = new Walk();
    /** What lies behind the walk. */
    private final Scenery scenery;
    /** The walk. */
    private final Colonnade colonnade;
    /** The wet ground. */
    private final Reflection reflection;
    /** What the player asks of the walk. */
    private final Steering steering;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public ColonnadeDemo(DemoKit kit)
    {
        super();

        final Art art = new Art(kit.getImages());
        kit.own(art::release);
        steering = new Steering(kit.getControls());
        scenery = new Scenery(art, projection);
        colonnade = new Colonnade(art, projection);
        reflection = new Reflection(kit.getRenderer());
        kit.own(reflection::release);
    }

    /**
     * Returns the projection.
     *
     * @return The projection, its camera set at each frame.
     */
    Projection getProjection()
    {
        return projection;
    }

    /**
     * Returns the walker.
     *
     * @return The walker.
     */
    Walk getWalk()
    {
        return walk;
    }

    /**
     * Returns the walk.
     *
     * @return The walk.
     */
    Colonnade getColonnade()
    {
        return colonnade;
    }

    /**
     * Returns the wet ground.
     *
     * @return The reflection.
     */
    Reflection getReflection()
    {
        return reflection;
    }

    /**
     * Writes the commands of the reflection, seen from under the ground, then those of the frame.
     *
     * @param commands The commands of the frame.
     * @param alpha The interpolation factor.
     */
    void compose(CommandBuffer commands, double alpha)
    {
        final double x = walk.getX(alpha);
        final double y = walk.getY(alpha);
        final double z = walk.getZ(alpha);
        final CommandBuffer mirror = reflection.getCommands();
        mirror.clear();
        projection.setCamera(x, -y, z);
        scenery.render(mirror, projection);
        colonnade.render(mirror, alpha);
        projection.setCamera(x, y, z);
        scenery.render(commands, projection);
        reflection.render(commands, projection);
        colonnade.render(commands, alpha);
    }

    @Override
    public void update(double seconds)
    {
        steering.update();
        walk.update(steering.getSteer(), steering.getThrottle(), seconds);
        colonnade.update(seconds, walk.getZ());
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        compose(commands, alpha);
        reflection.draw();
    }
}
