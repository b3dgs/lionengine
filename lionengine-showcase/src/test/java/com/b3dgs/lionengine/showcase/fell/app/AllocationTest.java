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
package com.b3dgs.lionengine.showcase.fell.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * Tests that Crimson Fell allocates nothing per step and per frame: the duel behind the menu, the panel that arms a
 * soldier, and a match of a player against the computer with its blows, its notices and its pause, each step with the
 * drawing of its frame, measured in steady state (REQ-RT-006).
 */
final class AllocationTest
{
    /** Steps of a round of measure. */
    private static final int STEPS = 900;
    /** Tolerance of a round of measure: nothing. */
    private static final long NOTHING = 1L;

    /**
     * The duel behind the menu allocates nothing, nor does the panel that arms a soldier.
     */
    @Test
    void testMenu()
    {
        try (FellRig rig = new FellRig())
        {
            final Attract attract = rig.getGame().getAttract();
            final Armory armory = new Armory(rig.getGame());
            final CommandBuffer commands = rig.getGame().getCommands();
            final Runnable round = () ->
            {
                attract.start();
                for (int i = 0; i < STEPS; i++)
                {
                    attract.update(Fights.STEP);
                    armory.update(Fights.STEP);
                    commands.clear();
                    attract.render(1.0);
                    armory.render(Side.RIGHT);
                }
            };
            // What starting a duel allocates, its loadouts and its settings, is not part of a step
            final Runnable start = attract::start;
            final long started = AllocationMeasure.steadyState(start, NOTHING);

            assertEquals((double) started, (double) AllocationMeasure.steadyState(round, NOTHING), 512.0);
        }
    }

    /**
     * A match allocates nothing from its introduction, the crimson soldier walking on its opponent and striking.
     */
    @Test
    void testMatch()
    {
        try (FellRig rig = new FellRig())
        {
            final PlayScene scene = rig.play();
            final CommandBuffer commands = rig.getGame().getCommands();
            rig.getGame().getInput().press(Key.D);
            final Runnable round = () ->
            {
                for (int i = 0; i < STEPS; i++)
                {
                    if (i % 30 == 0)
                    {
                        rig.getGame().getInput().press(Key.F);
                    }
                    else if (i % 30 == 1)
                    {
                        rig.getGame().getInput().release(Key.F);
                    }
                    rig.getGame().getControls().advance();
                    scene.update(Fights.STEP);
                    commands.clear();
                    scene.render(1.0, Fights.STEP);
                }
            };

            assertEquals(0L, AllocationMeasure.steadyState(round, NOTHING));
        }
    }
}
