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

/**
 * What the server sends each client: the steps of everyone the client lacks, and who is waited for.
 */
final class ServerMessage
{
    /** The steps. */
    private final StepBlock steps;
    /** The number of the match. */
    private int match;
    /** The slots waited for, a bit each. */
    private long waited;
    /** The first step whose hashes differ, {@link LockstepClient#NO_STEP} for none. */
    private int divergence = LockstepClient.NO_STEP;

    /**
     * Creates a message.
     *
     * @param actions The actions of the frames.
     */
    ServerMessage(List<Action> actions)
    {
        steps = new StepBlock(actions);
    }

    /**
     * Sets the values beside the steps.
     *
     * @param matchNumber The number of the match.
     * @param waitedSlots The slots waited for.
     * @param divergenceStep The first step whose hashes differ.
     */
    void set(int matchNumber, long waitedSlots, int divergenceStep)
    {
        match = matchNumber;
        waited = waitedSlots;
        divergence = divergenceStep;
    }

    /**
     * Returns the steps.
     *
     * @return The steps.
     */
    StepBlock getSteps()
    {
        return steps;
    }

    /**
     * Returns the number of the match.
     *
     * @return The number.
     */
    int getMatch()
    {
        return match;
    }

    /**
     * Returns the slots waited for.
     *
     * @return The slots, a bit each.
     */
    long getWaited()
    {
        return waited;
    }

    /**
     * Returns the first step whose hashes differ.
     *
     * @return The step, {@link LockstepClient#NO_STEP} for none.
     */
    int getDivergence()
    {
        return divergence;
    }
}
