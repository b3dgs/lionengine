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
package com.b3dgs.lionengine.showcase.fell.app.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.showcase.PackagedResources;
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
 * Tests that playing the sounds of the steps of matches, under a weather and a battle that come and go, allocates
 * nothing (REQ-RT-006, ADR-0504).
 */
final class SoundsAllocationTest
{
    /** Steps of a round of measure. */
    private static final int STEPS = 10_000;
    /** Steps a storm or a clear sky lasts. */
    private static final int WEATHER = 100;
    /** Tolerance of a round: nothing. */
    private static final long NOTHING = 1L;

    /**
     * Creates the test.
     */
    SoundsAllocationTest()
    {
        super();
    }

    /**
     * The sounds of matches and of their weather allocate nothing.
     */
    @Test
    void testMatches()
    {
        final Sounds sounds = new Sounds(PackagedResources.create(Duel.class));
        final QuietBackend backend = new QuietBackend();
        sounds.attach(backend);
        sounds.startMusic();
        final Duel duel = new Duel();
        final Cpu left = new Cpu(Side.LEFT);
        final Cpu right = new Cpu(Side.RIGHT);
        final Intent one = new Intent();
        final Intent two = new Intent();
        final MatchSettings settings = new MatchSettings(Loadout.DEFAULT,
                                                         Loadout.of(Weapon.GREATAXE, false, ArmorGrade.PLATE),
                                                         Difficulty.NORMAL,
                                                         Difficulty.HARD,
                                                         1,
                                                         1L);
        final int[] heard = new int[1];
        final Runnable round = () ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                if (duel.getPhase() == Phase.MATCH_END && duel.getPhaseTime() >= 1.0)
                {
                    duel.start(settings);
                    left.start(Difficulty.NORMAL, i);
                    right.start(Difficulty.HARD, i);
                }
                left.update(duel, one, Fights.STEP);
                right.update(duel, two, Fights.STEP);
                duel.update(one, two, Fights.STEP);
                sounds.play(duel, 0.0, SoundRig.HALF, true);
                final int hour = i / WEATHER % 2;
                sounds.setWeather(hour, hour);
                sounds.setBattle(1.0 - hour);
                if (i % WEATHER == 0)
                {
                    sounds.playCheer(hour, 1.0);
                    sounds.playHorn(1.0);
                    sounds.playThunder((i / WEATHER % 10 + 1) / 10.0);
                }
                backend.endOldest();
                heard[0] = Math.max(heard[0], sounds.getAudio().getPlayingCount());
            }
        };
        duel.start(settings);

        assertEquals(0L, AllocationMeasure.steadyState(round, NOTHING));
        assertTrue(heard[0] > 0);
        assertEquals(5, sounds.getAudio().getLongPlayingCount(), "The loops play to the end");
    }
}
