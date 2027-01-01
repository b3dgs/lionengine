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
package com.b3dgs.lionengine.showcase.colonnade;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * The one scene of the demo: each step reads the input and advances the walker and the walk; each frame sets the camera
 * of the projection where the walker is, then draws the scenery and the objects (ADR-0304), after a first drawing from
 * under the ground, whose picture is the reflection of the night on the wet stones (ADR-0599).
 *
 * <p>
 * The frame is {@link Game#WIDTH} by {@link Game#HEIGHT} pixels and the view {@link #VIEW_WIDTH} m wide at the
 * reference depth: 32 pixels per meter there, the scale the images are drawn at.
 * </p>
 */
final class WalkScene implements Scene
{
    /** Width of the view at the reference depth, in meters. */
    static final double VIEW_WIDTH = 20.0;

    /** The projection. */
    private final Projection projection = new Projection(Game.WIDTH, Game.HEIGHT, VIEW_WIDTH);
    /** The walker. */
    private final Walk walk = new Walk();
    /** What lies behind the walk. */
    private final Scenery scenery;
    /** The walk. */
    private final Colonnade colonnade;
    /** The wet ground. */
    private final Reflection reflection;
    /** The input of the demo. */
    private final InputState input;
    /** What the player asks of the walk. */
    private final Steering steering;
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** Called when the player ends the demo. */
    private final Runnable quit;

    /**
     * Creates the scene.
     *
     * @param art The images of the demo.
     * @param renderer The renderer of the demo.
     * @param input The input of the demo, advanced before each step.
     * @param commands The render commands of the frame.
     * @param quit Called when the player ends the demo.
     */
    WalkScene(Art art, RenderBackend renderer, InputState input, CommandBuffer commands, Runnable quit)
    {
        super();

        this.input = input;
        this.commands = commands;
        this.quit = quit;
        steering = new Steering(input);
        scenery = new Scenery(art, projection);
        colonnade = new Colonnade(art, projection);
        reflection = new Reflection(renderer);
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
     * Returns the render commands of the frame.
     *
     * @return The commands the scene draws into.
     */
    CommandBuffer getCommands()
    {
        return commands;
    }

    /**
     * Writes the commands of the reflection, seen from under the ground, then those of the frame.
     *
     * @param alpha The interpolation factor.
     */
    void compose(double alpha)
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

    /**
     * Releases the texture of the reflection.
     */
    void release()
    {
        reflection.release();
    }

    @Override
    public void enter()
    {
        // Everything is created with the scene.
    }

    @Override
    public void update(double stepSeconds)
    {
        if (input.wasPressed(Keys.QUIT))
        {
            quit.run();
        }
        steering.update();
        walk.update(steering.getSteer(), steering.getThrottle(), stepSeconds);
        colonnade.update(stepSeconds, walk.getZ());
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        compose(alpha);
        reflection.draw();
    }

    @Override
    public void exit()
    {
        // Nothing to stop: the demo has no sound, and releases the images once it ends.
    }
}
