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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;

/**
 * The control of the fox: a system of the world that turns the actions of the player into the velocity and the jump of
 * the fox, at each step.
 *
 * <p>
 * The game never reads a key: it reads actions. The bindings map the keys to two actions, {@link #RUN}, an analog value
 * from {@code -1} (left) to {@code 1} (right), and {@link #JUMP}, held or not. The input state is advanced once per
 * step by the wiring, before the scene updates, so every system of the step sees the same input. The control runs
 * before the jump system ({@link #SLOT}): it sets the horizontal velocity and tells whether the jump is held, and the
 * jump system starts a jump when the fox stands on a floor, a longer press making a higher jump.
 * </p>
 *
 * @since 11.0.0
 */
public final class FoxControl implements GameSystem
{
    /** The slot of the system: input and intent, before the jump system (ADR-0034). */
    public static final int SLOT = 500;
    // #region control-bindings
    /** Run action: from {@code -1}, left, to {@code 1}, right. */
    public static final Action RUN = new Action(0, "run", ActionKind.ANALOG);
    /** Jump action: held or not. */
    public static final Action JUMP = new Action(1, "jump", ActionKind.DIGITAL);
    /** The keyboard bindings: the arrows or A and D to run, the space bar, up or W to jump. */
    public static final Bindings BINDINGS = new BindingsBuilder().bind(RUN, Key.LEFT, -1)
                                                                 .bind(RUN, Key.RIGHT, 1)
                                                                 .bind(RUN, Key.A, -1)
                                                                 .bind(RUN, Key.D, 1)
                                                                 .bind(JUMP, Key.SPACE)
                                                                 .bind(JUMP, Key.UP)
                                                                 .bind(JUMP, Key.W)
                                                                 .build();

    /**
     * Creates the input state of the player over {@link #BINDINGS}, for the input adapter of the platform.
     *
     * @return The input state.
     */
    public static InputState createInput()
    {
        return new InputState(BINDINGS);
    }
    // #endregion control-bindings

    /** The input state of the player. */
    private final InputState input;
    /** The velocities. */
    private final TraitStorage<Movable> movables;
    /** The jumps. */
    private final TraitStorage<Jumpable> jumpables;
    /** The fox. */
    private final long fox;
    /** The run speed, in meters per second. */
    private final double speed;
    /** {@code 1} facing right, {@code -1} facing left. */
    private int facing = 1;

    /**
     * Creates the control.
     *
     * @param input The input state of the player.
     * @param world The world of the fox.
     * @param fox The fox.
     * @param speed The run speed, in meters per second.
     */
    public FoxControl(InputState input, LevelWorld world, long fox, double speed)
    {
        super();

        this.input = input;
        movables = world.getMovables();
        jumpables = world.getJumpables();
        this.fox = fox;
        this.speed = speed;
    }

    /**
     * Returns the facing of the fox, the direction of its last run.
     *
     * @return {@code 1} facing right, {@code -1} facing left.
     */
    public int getFacing()
    {
        return facing;
    }

    // #region control-update
    @Override
    public void update(double stepSeconds)
    {
        final double run = input.getValue(RUN);
        if (run > 0.0)
        {
            facing = 1;
        }
        else if (run < 0.0)
        {
            facing = -1;
        }
        final Movable movable = movables.get(fox);
        movable.setVelocity(run * speed, movable.getVelocityY());
        jumpables.get(fox).setJumpHeld(input.isDown(JUMP));
    }
    // #endregion control-update
}
