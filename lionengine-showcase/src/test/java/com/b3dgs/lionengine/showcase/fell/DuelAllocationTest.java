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
package com.b3dgs.lionengine.showcase.fell;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test that a duel, its two computer players and the reading of its state allocate nothing (REQ-RT-006), measured in
 * steady state by {@link AllocationMeasure} of the core tests.
 */
final class DuelAllocationTest
{
    /** Steps of a round of measure. */
    private static final int STEPS = 20_000;
    /** Tolerance of a round of measure, in bytes. */
    private static final long TOLERANCE = 1024L;

    /** Sum of what is read, so that the reading is not removed. */
    private double sum;

    /**
     * Reads the state of a duel as a view does.
     *
     * @param duel The duel.
     */
    private void read(Duel duel)
    {
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            final DuelEvent event = duel.getEvent(i);
            sum += event.getStrength() + event.getX() + event.getHeight() + event.getZone().ordinal();
        }
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            sum += duel.getFeat(i).getStrength() + duel.getFeat(i).getX() + duel.getFeat(i).getKind().ordinal();
        }
        final Soldier left = duel.getSoldier(Side.LEFT);
        final Soldier right = duel.getSoldier(Side.RIGHT);
        sum += left.getProgress() + left.getStride() + left.getX() + left.getMove().ordinal() + left.getShield();
        final Technique technique = left.getTechnique();
        sum += technique.getTimeLeft() + technique.getCounterShare() + technique.getProgress(Combo.LUNGE);
        sum += technique.getReady() == null ? 0.0 : 1.0;
        sum += right.getProgress() + right.getHeight() + right.getEndurance() + right.getFacing() + duel.getTimeLeft();
    }

    /**
     * Test the steps of matches played one after the other.
     */
    @Test
    void testDuel()
    {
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
        final Runnable round = () ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                if (duel.getPhase() == Phase.MATCH_END)
                {
                    duel.start(settings);
                    left.start(Difficulty.NORMAL, i);
                    right.start(Difficulty.HARD, i);
                }
                left.update(duel, one, Fights.STEP);
                right.update(duel, two, Fights.STEP);
                duel.update(one, two, Fights.STEP);
                read(duel);
            }
        };

        final long bytes = AllocationMeasure.steadyState(round, TOLERANCE);

        assertTrue(bytes < TOLERANCE, "bytes " + bytes);
        assertTrue(sum > 0.0);
    }
}
