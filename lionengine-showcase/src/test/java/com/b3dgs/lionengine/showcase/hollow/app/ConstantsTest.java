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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.hollow.Drops;
import com.b3dgs.lionengine.showcase.hollow.Events;
import com.b3dgs.lionengine.showcase.hollow.Tuning;

/**
 * Tests of the classes that only hold constants or functions: the tuning, the event flags and the loot tables cannot
 * be created, the events are distinct bits and the tuning agrees with the sizes of the game (REQ-DOC-001,
 * ADR-0183).
 */
final class ConstantsTest
{
    /** Farthest the soldier is from the middle of the view, in meters: the dead zone and the lag of the camera. */
    private static final double CAMERA_SLACK = 1.0;

    /**
     * Creates the test.
     */
    ConstantsTest()
    {
        super();
    }

    /**
     * Tries to create an instance of a class with a private constructor.
     *
     * @param type The class.
     * @return The exception thrown by its constructor.
     * @throws ReflectiveOperationException If the constructor cannot be called.
     */
    private static Throwable create(Class<?> type) throws ReflectiveOperationException
    {
        final Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return assertThrows(InvocationTargetException.class, constructor::newInstance).getCause();
    }

    /**
     * The classes of constants refuse to be created.
     *
     * @throws ReflectiveOperationException If a constructor cannot be called.
     */
    @Test
    void testPrivateConstructors() throws ReflectiveOperationException
    {
        assertInstanceOf(UnsupportedOperationException.class, create(Tuning.class));
        assertInstanceOf(UnsupportedOperationException.class, create(Events.class));
        assertInstanceOf(UnsupportedOperationException.class, create(Drops.class));
        assertInstanceOf(UnsupportedOperationException.class, create(Palette.class));
        assertInstanceOf(UnsupportedOperationException.class, create(Sounds.class));
    }

    /**
     * Every event is its own bit, so that they can be combined in the flags of a step.
     */
    @Test
    void testEvents()
    {
        final int[] flags =
        {
            Events.START, Events.SWING, Events.HIT, Events.HURT, Events.SLAIN, Events.DROP, Events.PICKUP,
            Events.GOLD, Events.EQUIP, Events.DRINK, Events.OPEN, Events.CLOSE, Events.TIRED, Events.REFUSE,
            Events.GROWL, Events.VICTORY, Events.DEFEAT, Events.SHOOT, Events.BREAK, Events.BURN, Events.RAIN,
            Events.THUNDER, Events.WIND, Events.FIRE, Events.PARRY
        };
        int all = 0;
        for (final int flag : flags)
        {
            assertEquals(1, Integer.bitCount(flag));
            assertEquals(0, all & flag);
            all |= flag;
        }
        assertEquals(flags.length, Integer.bitCount(all));
    }

    /**
     * The tuning agrees with itself: the steps of the foes, the thresholds of the endurance, the ranges and the times of
     * the blows, the speeds, the shield; a fire is heard only on screen: within the half-height of the view, less what
     * the dead zone and the lag of the camera take.
     */
    @Test
    void testTuning()
    {
        assertEquals(0, Tuning.MAX_FOES % Tuning.FOES_STEP);
        assertEquals(0, Tuning.DEFAULT_FOES % Tuning.FOES_STEP);
        assertTrue(Tuning.DEFAULT_FOES <= Tuning.MAX_FOES);
        assertTrue(Tuning.RECOVERED < Tuning.MAX_ENDURANCE);
        assertTrue(Tuning.SWING_HIT < Tuning.SWING_TIME);
        assertTrue(Tuning.STRIKE_HIT < Tuning.STRIKE_TIME);
        assertTrue(Tuning.STRIKE_RANGE < Tuning.STRIKE_REACH);
        assertTrue(Tuning.PICK_RADIUS < Tuning.LEAVE_RADIUS);
        assertTrue(Tuning.SIGHT < Tuning.LOSE);
        assertTrue(Tuning.STUN_TIME < Tuning.SAFE_TIME);
        assertTrue(Tuning.DROP_DELAY < Tuning.CORPSE_TIME);
        assertTrue(Tuning.RUN_SPEED > Tuning.WALK_SPEED);
        assertTrue(Tuning.SWING_SLOW < 1.0);
        assertTrue(Tuning.GUARD_SLOW < 1.0);
        assertTrue(Tuning.GUARD_KEEP > 0.0 && Tuning.GUARD_KEEP < 1.0);
        assertTrue(Tuning.PARRY_WINDOW > 0.0 && Tuning.PARRY_WINDOW < Tuning.STRIKE_HIT);
        assertTrue(Tuning.FIRE_HEARD + CAMERA_SLACK <= Tuning.VIEW_WIDTH * Game.HEIGHT / Game.WIDTH / 2.0);
    }
}
