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

import java.util.Arrays;

/**
 * Compares the hashes the clients give for the same step.
 */
final class HashCheck
{
    /** Mask of the index. */
    private static final int MASK = StepRing.SIZE - 1;

    /** The step of each hash kept. */
    private final int[] steps = new int[StepRing.SIZE];
    /** The first hash given for each step. */
    private final long[] hashes = new long[StepRing.SIZE];
    /** The first step whose hashes differ. */
    private int divergence = LockstepClient.NO_STEP;

    /**
     * Creates a check without hash.
     */
    HashCheck()
    {
        super();
        Arrays.fill(steps, LockstepClient.NO_STEP);
    }

    /**
     * Compares a hash with the first one given for its step.
     *
     * @param step The step, {@link LockstepClient#NO_STEP} for none.
     * @param hash The hash.
     */
    void add(int step, long hash)
    {
        if (step == LockstepClient.NO_STEP)
        {
            return;
        }
        final int index = step & MASK;
        if (step > steps[index])
        {
            steps[index] = step;
            hashes[index] = hash;
        }
        else if (step == steps[index] && hash != hashes[index])
        {
            divergence = divergence == LockstepClient.NO_STEP ? step : Math.min(step, divergence);
        }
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
