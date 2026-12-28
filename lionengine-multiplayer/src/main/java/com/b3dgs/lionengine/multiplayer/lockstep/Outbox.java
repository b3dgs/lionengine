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
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * What the player of this machine does, kept until every machine has it.
 */
final class Outbox
{
    /** The steps not received by everyone yet. */
    private final StepRing steps;
    /** The same, as the only slot of a message. */
    private final StepRing[] slot;
    /** Writes a step. */
    private final NetWriter writer;
    /** The commands not in a step yet. */
    private final Commands commands = new Commands();
    /** The frame of the last call. */
    private final InputFrame frame;
    /** The frame before it. */
    private final InputFrame previous;
    /** The capture of the source, of its own actions. */
    private ActionFrame captured;
    /** The bindings of the capture. */
    private Bindings bindings;
    /** {@code true} if the last frame is in no step: its presses and releases go to the next one. */
    private boolean pending;

    /**
     * Creates an empty box.
     *
     * @param actions The actions sent.
     */
    Outbox(List<Action> actions)
    {
        frame = new InputFrame(actions);
        previous = new InputFrame(actions);
        final int size = frame.getSize() + LockstepConfig.STEP_COMMAND_BYTES;
        steps = new StepRing(size);
        slot = new StepRing[]
        {
            steps
        };
        writer = new NetWriter(size);
    }

    /**
     * Looks at the input of the player: what it pressed and released is kept until {@link #add(int)}.
     *
     * @param source The input, {@code null} for a player who does nothing.
     * @throws IllegalArgumentException If the bindings of the source lack an action.
     */
    void look(InputState source)
    {
        previous.copy(frame);
        if (source == null)
        {
            frame.release(previous, InputFrame.NO_TICK);
        }
        else
        {
            if (source.getBindings() != bindings)
            {
                bindings = source.getBindings();
                captured = new ActionFrame(bindings.getActions());
            }
            source.capture(captured);
            frame.set(InputFrame.NO_TICK, captured);
        }
        if (pending)
        {
            frame.mergeEdges(previous);
        }
        pending = true;
    }

    /**
     * Puts what the player did since the last step in a new one, with the commands that fit.
     *
     * @param step The step.
     */
    void add(int step)
    {
        writer.clear();
        frame.write(writer);
        commands.moveTo(writer);
        steps.set(step, writer);
        pending = false;
    }

    /**
     * Returns the commands not in a step yet.
     *
     * @return The commands.
     */
    Commands getCommands()
    {
        return commands;
    }

    /**
     * Returns the steps, as the slots of a message of the player.
     *
     * @return The only slot, always the same array.
     */
    StepRing[] getSlots()
    {
        return slot;
    }
}
