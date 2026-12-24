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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link MatchSettings}, {@link Side} and {@link Intent}.
 */
final class MatchSettingsTest
{
    /**
     * Test the settings of each side.
     */
    @Test
    void testSides()
    {
        final Loadout other = Loadout.DEFAULT.withWeapon(Weapon.AXE);
        final MatchSettings settings = new MatchSettings(Loadout.DEFAULT,
                                                         other,
                                                         null,
                                                         Difficulty.HARD,
                                                         Tuning.DEFAULT_ROUNDS,
                                                         0L);

        assertEquals(Loadout.DEFAULT, settings.getLoadout(Side.LEFT));
        assertEquals(other, settings.getLoadout(Side.RIGHT));
        assertNull(settings.getCpu(Side.LEFT));
        assertEquals(Difficulty.HARD, settings.getCpu(Side.RIGHT));
        assertEquals(Side.RIGHT, Side.LEFT.getOther());
        assertEquals(Side.LEFT, Side.RIGHT.getOther());
    }

    /**
     * Test that a match asks for one to three rounds.
     *
     * @param rounds The rounds refused.
     */
    @ParameterizedTest
    @ValueSource(ints = {0, Tuning.MAX_ROUNDS + 1})
    void testRounds(int rounds)
    {
        assertThrows(IllegalArgumentException.class,
                     () -> new MatchSettings(Loadout.DEFAULT, Loadout.DEFAULT, null, null, rounds, 0L));
    }

    /**
     * Test that an intent cuts the walk and forgets everything once cleared.
     */
    @Test
    void testIntent()
    {
        final Intent intent = new Intent();
        intent.setWalk(-3.0);
        intent.setAim(Zone.LOW);

        assertEquals(-1.0, intent.getWalk(), 0.0);

        intent.clear();

        assertEquals(0.0, intent.getWalk(), 0.0);
        assertEquals(Zone.MID, intent.getAim());
    }
}
