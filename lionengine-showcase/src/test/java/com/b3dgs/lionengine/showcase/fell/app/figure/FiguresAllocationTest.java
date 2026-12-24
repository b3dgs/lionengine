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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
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
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that the soldiers of whole matches, with their blows, their cuts and what stays on the ground, allocate nothing
 * per step nor per frame, measured in steady state (REQ-RT-006).
 */
final class FiguresAllocationTest
{
    /** Steps of a round of measure. */
    private static final int STEPS = 6000;
    /** Tolerance of a round of measure, in bytes. */
    private static final long TOLERANCE = 1024L;

    /** Cuts seen, so that the measure covers them. */
    private int severed;

    /**
     * Creates the test.
     */
    FiguresAllocationTest()
    {
        super();
    }

    /**
     * Matches of two computer players, drawn at each step, and the soldiers of the menu.
     */
    @Test
    void testMatches()
    {
        final Figures figures = new Figures(Troupe.createResources(), new RecordingBackend());
        figures.setGore(true, true);
        figures.setView(320.0, 298.0, 64.0, CommandBuffer.NO_TINT);
        final Duel duel = new Duel();
        final Cpu left = new Cpu(Side.LEFT);
        final Cpu right = new Cpu(Side.RIGHT);
        final Intent one = new Intent();
        final Intent two = new Intent();
        final CommandBuffer commands = new CommandBuffer(Troupe.WIDTH, Troupe.HEIGHT, 4096);
        final MatchSettings settings = new MatchSettings(Loadout.DEFAULT,
                                                         Loadout.of(Weapon.GREATAXE, false, ArmorGrade.PLATE),
                                                         Difficulty.HARD,
                                                         Difficulty.HARD,
                                                         3,
                                                         1L);
        final Runnable round = () ->
        {
            duel.start(settings);
            left.start(Difficulty.HARD, 1L);
            right.start(Difficulty.HARD, 2L);
            figures.start(duel);
            for (int i = 0; i < STEPS; i++)
            {
                if (duel.getPhase() == Phase.MATCH_END && duel.getPhaseTime() > 1.0)
                {
                    duel.start(settings);
                    figures.start(duel);
                }
                left.update(duel, one, Fights.STEP);
                right.update(duel, two, Fights.STEP);
                duel.update(one, two, Fights.STEP);
                figures.update(duel, Fights.STEP);
                severed += figures.isSevered() ? 1 : 0;
                commands.clear();
                figures.render(commands, duel, 0.5, 1);
                figures.renderPreview(commands, Side.LEFT, settings.left(), i, 100.0, 300.0, 1.0, 1);
            }
        };

        final long bytes = AllocationMeasure.steadyState(round, TOLERANCE);

        assertTrue(bytes < TOLERANCE, "bytes " + bytes);
        assertTrue(severed > 0);
        figures.release();
    }
}
