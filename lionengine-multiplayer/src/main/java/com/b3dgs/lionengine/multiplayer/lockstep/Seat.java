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
package com.b3dgs.lionengine.multiplayer.lockstep;

import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.network.NetReader;

/**
 * One player of a match, seen by a client: its steps received, and its input in the current one.
 */
final class Seat
{
    /** The steps. */
    private final StepRing steps;
    /** Reads a step. */
    private final NetReader reader;
    /** The input of the current step. */
    private final InputState input;
    /** The frame of the current step. */
    private final InputFrame frame;
    /** The frame of the step before. */
    private final InputFrame previous;
    /** The frame decoded. */
    private final ActionFrame decoded;
    /** {@code true} while in the match. */
    private boolean present = true;

    /**
     * Creates a player who does nothing in the first steps.
     *
     * @param actions The actions.
     * @param delay The number of these steps.
     */
    Seat(List<Action> actions, int delay)
    {
        final BindingsBuilder bindings = new BindingsBuilder();
        for (final Action action : actions)
        {
            bindings.declare(action);
        }
        input = new InputState(bindings.build());
        decoded = new ActionFrame(actions);
        frame = new InputFrame(actions);
        previous = new InputFrame(actions);
        final int size = frame.getSize() + LockstepConfig.STEP_COMMAND_BYTES;
        steps = new StepRing(size);
        reader = new NetReader(size);
        for (int i = 0; i < delay; i++)
        {
            steps.setIdle(i, frame.getSize());
        }
    }

    /**
     * Goes to a step: the actions held by a player who leaves are released.
     *
     * @param step The step, received.
     * @param slot The slot of this player.
     * @param commands Filled with the commands of this player.
     */
    void advance(int step, int slot, Commands commands)
    {
        present = steps.getSize(step) != StepRing.GONE;
        if (present)
        {
            steps.load(step, reader);
            frame.read(step, reader);
            while (reader.getRemaining() > 0)
            {
                final byte[] command = new byte[reader.readVarInt()];
                reader.readBytes(command, 0, command.length);
                commands.add(slot, command);
            }
        }
        else
        {
            previous.copy(frame);
            frame.release(previous, step);
        }
        frame.decode(decoded);
        input.advance(decoded);
    }

    /**
     * Returns the steps.
     *
     * @return The steps.
     */
    StepRing getSteps()
    {
        return steps;
    }

    /**
     * Returns the input of the current step.
     *
     * @return The input.
     */
    InputState getInput()
    {
        return input;
    }

    /**
     * Tells whether the player is in the match at the current step.
     *
     * @return {@code false} once gone.
     */
    boolean isPresent()
    {
        return present;
    }
}
