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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link AnimationStatesExample} (REQ-DOC-001, REQ-ANIM-004, REQ-FSM-001).
 */
final class AnimationStatesExampleTest
{
    /**
     * The hero enters its states at the steps of its input, the jump landing nine steps after it started, and the
     * attack going back to idle without a handler, two steps after its animation finished.
     */
    @Test
    void testEntries()
    {
        assertEquals("IDLE 0, RUN 8, JUMP 16, RUN 25, IDLE 32, ATTACK 40, IDLE 47",
                     AnimationStatesExample.run().entries());
    }

    /**
     * Each state shows its animation from its first cell; the jump holds its last cell until it lands; the attack
     * shows its three cells, finishes at step 45 and shows its last cell one step more while the return to idle is
     * requested, then the idle cells from the first.
     */
    @Test
    void testCells()
    {
        final String idle = "0 0 0 1 1 1 1";
        final String run = "2 3 3 4 4 5 5";
        final String jump = "6 7 7 8 8 8 8 8 8";
        final String attack = "9 10 10 11 11 11 11";

        assertEquals(String.join(" ", idle, run, "2", jump, run, idle, "0", attack, "0 0"),
                     AnimationStatesExample.run().cells());
    }
}
