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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.composition.LoopHook;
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
 * The control of the hero of {@link PlatformGameExample}: a system of the world, before the jump system, that turns the
 * input state of the step into the horizontal velocity and the jump held flag of the hero.
 */
final class HillsControl implements GameSystem
{
    /** The slot of the system: input and intent, below the jump system (ADR-0034). */
    static final int SLOT = 500;
    /** Run action: left and right. */
    static final Action RUN = new Action(0, "run", ActionKind.ANALOG);
    /** Jump action. */
    static final Action JUMP = new Action(1, "jump", ActionKind.DIGITAL);
    /** Quit action. */
    static final Action QUIT = new Action(2, "quit", ActionKind.DIGITAL);
    /** The keyboard bindings: A and D or the arrows to run, the space bar, W or up to jump, escape to quit. */
    static final Bindings BINDINGS = new BindingsBuilder().bindNegative(RUN, Key.A)
                                                          .bind(RUN, Key.D)
                                                          .bindNegative(RUN, Key.LEFT)
                                                          .bind(RUN, Key.RIGHT)
                                                          .bind(JUMP, Key.SPACE, Key.W, Key.UP)
                                                          .bind(QUIT, Key.ESCAPE)
                                                          .build();

    /**
     * Creates the hook that ends the game on {@link #QUIT}, read at the end of each step whatever the scene does.
     *
     * @param input The input state of the player.
     * @param wiring The wiring of the game.
     * @return The hook, to set on the wiring.
     */
    static LoopHook createQuit(InputState input, GameWiring wiring)
    {
        return new LoopHook()
        {
            @Override
            public void afterStep()
            {
                if (input.wasPressed(QUIT))
                {
                    wiring.stop();
                }
            }
        };
    }

    /** The input state of the player. */
    private final InputState input;
    /** The velocities. */
    private final TraitStorage<Movable> movables;
    /** The jumps. */
    private final TraitStorage<Jumpable> jumpables;
    /** The hero. */
    private final long hero;
    /** The run speed, in meters per second. */
    private final double speed;
    /** {@code 1} facing right, {@code -1} facing left. */
    private int facing = 1;

    /**
     * Creates the control.
     *
     * @param input The input state of the player.
     * @param movables The velocities.
     * @param jumpables The jumps.
     * @param hero The hero.
     * @param speed The run speed, in meters per second.
     */
    HillsControl(InputState input,
                 TraitStorage<Movable> movables,
                 TraitStorage<Jumpable> jumpables,
                 long hero,
                 double speed)
    {
        super();

        this.input = input;
        this.movables = movables;
        this.jumpables = jumpables;
        this.hero = hero;
        this.speed = speed;
    }

    /**
     * Returns the facing of the hero.
     *
     * @return {@code 1} facing right, {@code -1} facing left.
     */
    int getFacing()
    {
        return facing;
    }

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
        final Movable movable = movables.get(hero);
        movable.setVelocity(run * speed, movable.getVelocityY());
        jumpables.get(hero).setJumpHeld(input.isDown(JUMP));
    }
}
