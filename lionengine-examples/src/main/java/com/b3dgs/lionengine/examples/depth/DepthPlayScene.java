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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * A {@link DepthPlay} as the scene of the loop wiring, on the desktop and with OpenGL.
 */
final class DepthPlayScene implements Scene
{
    /** The scene of the depth example. */
    private final DepthPlay play;
    /** The input state, advanced by the wiring. */
    private final InputState input;
    /** The commands of the frame. */
    private final CommandBuffer commands;

    /**
     * Creates the scene.
     *
     * @param play The scene of the depth example.
     * @param input The input state, advanced by the wiring.
     * @param commands The commands of the frame.
     */
    DepthPlayScene(DepthPlay play, InputState input, CommandBuffer commands)
    {
        this.play = play;
        this.input = input;
        this.commands = commands;
    }

    @Override
    public void enter()
    {
        // The game loads its images before the start.
    }

    @Override
    public void update(double stepSeconds)
    {
        play.update(input, stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        play.render(commands, alpha);
    }

    @Override
    public void exit()
    {
        // The game releases its images once the loop has stopped.
    }
}
