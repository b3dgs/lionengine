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
package com.b3dgs.lionengine.examples.launcher;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionSet;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneFlow;

/**
 * A scene of {@link LaunchExample}: a color over the whole frame, left by a trigger of the scene flow.
 */
final class ColorScene implements Scene
{
    /** Trigger, and action, that goes to the other scene. */
    static final String NEXT = "next";
    /** Trigger, and action, that ends the game. */
    static final String QUIT = "quit";

    /** The shapes of the game. */
    private final Shapes shapes;
    /** The color. */
    private final int color;
    /** The commands of the frame. */
    private final CommandBuffer commands;
    /** The controls of the player. */
    private final Controls controls;

    /**
     * Creates the scene.
     *
     * @param shapes The shapes of the game.
     * @param color The color, packed ARGB.
     * @param commands The commands of the frame.
     * @param controls The controls of the player.
     */
    ColorScene(Shapes shapes, int color, CommandBuffer commands, Controls controls)
    {
        this.shapes = shapes;
        this.color = color;
        this.commands = commands;
        this.controls = controls;
    }

    @Override
    public void enter()
    {
        // The shapes are those of the game.
    }

    @Override
    public void update(double stepSeconds)
    {
        controls.update();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        shapes.layer(0).color(color).fillRectangle(commands, 0.0F, 0.0F, LaunchExample.WIDTH, LaunchExample.HEIGHT);
    }

    @Override
    public void exit()
    {
        // The game releases the shapes.
    }

    /**
     * The controls of the player: the input state of the game, and the triggers of the scene flow its actions fire.
     */
    static final class Controls
    {
        /** The action that goes to the other scene. */
        private final Action next;
        /** The action that ends the game. */
        private final Action quit;
        /** The input state, advanced by the wiring. */
        private final InputState input;
        /** The scene flow. */
        private SceneFlow<GameContext> flow;

        /**
         * Creates the controls: the keyboard and any gamepad.
         */
        Controls()
        {
            final ActionSet actions = new ActionSet();
            next = actions.digital(NEXT);
            quit = actions.digital(QUIT);
            input = new InputState(new BindingsBuilder().bind(next, Key.ENTER)
                                                        .bind(next, GamepadButton.A)
                                                        .bind(quit, Key.ESCAPE)
                                                        .build());
        }

        /**
         * Returns the input state, to attach the devices to.
         *
         * @return The input state.
         */
        InputState getInput()
        {
            return input;
        }

        /**
         * Sets the scene flow, built after its scenes.
         *
         * @param built The scene flow.
         */
        void setFlow(SceneFlow<GameContext> built)
        {
            flow = built;
        }

        /**
         * Fires the trigger of the action pressed in this step.
         */
        void update()
        {
            if (input.wasPressed(quit))
            {
                flow.trigger(QUIT);
            }
            else if (input.wasPressed(next))
            {
                flow.trigger(NEXT);
            }
        }
    }
}
