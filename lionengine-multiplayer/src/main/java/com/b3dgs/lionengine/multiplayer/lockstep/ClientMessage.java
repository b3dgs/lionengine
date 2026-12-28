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
 * What a client sends at each update: what it has, and its steps the server may lack.
 */
final class ClientMessage
{
    /** The steps. */
    private final StepBlock steps;
    /** The number of the match. */
    private int match;
    /** The next step the client waits for. */
    private int wanted;
    /** The step of the hash, {@link LockstepClient#NO_STEP} for none. */
    private int hashStep = LockstepClient.NO_STEP;
    /** The hash of the world after that step. */
    private long hash;

    /**
     * Creates a message.
     *
     * @param actions The actions of the frames.
     */
    ClientMessage(List<Action> actions)
    {
        steps = new StepBlock(actions);
    }

    /**
     * Sets the values beside the steps.
     *
     * @param matchNumber The number of the match.
     * @param wantedStep The next step the client waits for.
     * @param lastHashStep The step of the hash.
     * @param lastHash The hash.
     */
    void set(int matchNumber, int wantedStep, int lastHashStep, long lastHash)
    {
        match = matchNumber;
        wanted = wantedStep;
        hashStep = lastHashStep;
        hash = lastHash;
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
     * Returns the next step the client waits for.
     *
     * @return The step.
     */
    int getWanted()
    {
        return wanted;
    }

    /**
     * Returns the step of the hash.
     *
     * @return The step, {@link LockstepClient#NO_STEP} for none.
     */
    int getHashStep()
    {
        return hashStep;
    }

    /**
     * Returns the hash of the world.
     *
     * @return The hash.
     */
    long getHash()
    {
        return hash;
    }
}
