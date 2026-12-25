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
package com.b3dgs.lionengine.showcase.fell.app.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Cpu;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Intent;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.MatchSettings;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;

/**
 * Tests that the display allocates nothing per step and per frame, over matches played one after the other, a notice,
 * the two shouts shown all along and a flash (REQ-RT-006, ADR-0504).
 */
final class HudAllocationTest
{
    /** Steps of a round of measure. */
    private static final int STEPS = 3_000;
    /** Steps between two notices. */
    private static final int NOTICE = 50;
    /** Tolerance of a round: nothing. */
    private static final long NOTHING = 1L;

    /**
     * Creates the test.
     */
    HudAllocationTest()
    {
        super();
    }

    /**
     * The steps and the frames of matches allocate nothing.
     */
    @Test
    void testMatches()
    {
        final HudRig rig = new HudRig();
        final Hud hud = rig.getHud();
        final Duel duel = new Duel();
        final Cpu left = new Cpu(Side.LEFT);
        final Cpu right = new Cpu(Side.RIGHT);
        final Intent one = new Intent();
        final Intent two = new Intent();
        final MatchSettings settings = new MatchSettings(Loadout.DEFAULT,
                                                         Loadout.of(Weapon.GREATAXE, false, ArmorGrade.PLATE),
                                                         Difficulty.NORMAL,
                                                         Difficulty.HARD,
                                                         2,
                                                         1L);
        hud.setName(Side.LEFT, "CRIMSON");
        hud.setName(Side.RIGHT, "AZURE");
        final Runnable round = () ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                if (duel.getPhase() == Phase.MATCH_END)
                {
                    duel.start(settings);
                    left.start(Difficulty.NORMAL, i);
                    right.start(Difficulty.HARD, i);
                    hud.start(duel);
                }
                if (i % NOTICE == 0)
                {
                    hud.announce("ROUND 1", 1.0, 0xFFFFFF);
                    hud.shout(Side.LEFT, "PARRY");
                    hud.shoutFeat(Side.RIGHT, "CRUSHER");
                    hud.flash(Side.RIGHT, 1.0);
                }
                left.update(duel, one, Fights.STEP);
                right.update(duel, two, Fights.STEP);
                duel.update(one, two, Fights.STEP);
                hud.update(duel, Fights.STEP);
                rig.getCommands().clear();
                hud.render(rig.getCommands(), rig.getText(), duel, Fights.STEP, HudRig.LAYER);
            }
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, NOTHING));
    }
}
