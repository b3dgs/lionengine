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
package com.b3dgs.lionengine.input.android;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputState;

/**
 * Test the touch pointers on the JVM: the lowest free index per touch, the left pointer button of pointer {@code 0},
 * the positions converted at delivery, the exit at the end of a touch, the limit of ten touches and the cancel
 * (REQ-IN-002, REQ-IN-004, ADR-0098, ADR-0122).
 */
final class AndroidTouchesTest
{
    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** Events of the device. */
    private final DeviceEvents events = new DeviceEvents(inbox,
                                                         DeviceEvents.DEFAULT_CAPACITY,
                                                         AndroidFixtures.conversion());
    /** Touches under test. */
    private final AndroidTouches touches = new AndroidTouches(events);
    /** State of the device. */
    private final InputState state = AndroidFixtures.state();

    /**
     * Creates the test.
     */
    AndroidTouchesTest()
    {
        events.attach(state);
    }

    /**
     * Delivers the inbox and runs one step.
     */
    private void step()
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * Checks a pointer of the current step.
     *
     * @param pointer The pointer index.
     * @param x The expected logical X.
     * @param y The expected logical Y.
     * @param inside The expected inside flag.
     */
    private void assertPointer(int pointer, double x, double y, boolean inside)
    {
        assertEquals(x, state.getPointerX(pointer));
        assertEquals(y, state.getPointerY(pointer));
        assertEquals(inside, state.isPointerInside(pointer));
    }

    /**
     * The first touch is pointer 0 and the left pointer button: pressed with its position, moved, released and flagged
     * outside at its last position when it ends.
     */
    @Test
    void testFirstTouch()
    {
        touches.down(7, 60.0, 40.0);
        step();
        assertPointer(0, 10.0, 20.0, true);
        assertTrue(state.wasPressed(AndroidFixtures.TOUCH));

        touches.move(7, 100.0, 80.0);
        step();
        assertPointer(0, 30.0, 40.0, true);
        assertTrue(state.isDown(AndroidFixtures.TOUCH));
        assertFalse(state.wasPressed(AndroidFixtures.TOUCH));

        touches.up(7, 120.0, 80.0);
        step();
        assertPointer(0, 40.0, 40.0, false);
        assertTrue(state.wasReleased(AndroidFixtures.TOUCH));
        assertFalse(state.isDown(AndroidFixtures.TOUCH));
    }

    /**
     * A touch over the black bars is flagged outside the presented frame, unclamped.
     */
    @Test
    void testOutsideFrame()
    {
        touches.down(0, 20.0, 100.0);
        step();
        assertPointer(0, -10.0, 50.0, false);
        assertTrue(state.isDown(AndroidFixtures.TOUCH));
    }

    /**
     * Each new touch takes the lowest free index; only pointer 0 is the left pointer button.
     */
    @Test
    void testLowestFreeIndex()
    {
        touches.down(3, 40.0, 0.0);
        touches.down(5, 42.0, 2.0);
        step();
        assertPointer(0, 0.0, 0.0, true);
        assertPointer(1, 1.0, 1.0, true);

        touches.up(3, 40.0, 0.0);
        step();
        assertPointer(0, 0.0, 0.0, false);
        assertPointer(1, 1.0, 1.0, true);
        assertTrue(state.wasReleased(AndroidFixtures.TOUCH));

        touches.down(9, 44.0, 4.0);
        step();
        assertPointer(0, 2.0, 2.0, true);
        assertPointer(1, 1.0, 1.0, true);
        assertTrue(state.wasPressed(AndroidFixtures.TOUCH));

        touches.up(5, 42.0, 2.0);
        step();
        assertPointer(1, 1.0, 1.0, false);
        assertTrue(state.isDown(AndroidFixtures.TOUCH));
    }

    /**
     * Ten touches take the ten indexes; an eleventh is ignored until it ends, even when an index frees meanwhile.
     */
    @Test
    void testTenTouches()
    {
        for (int id = 0; id < InputState.POINTERS; id++)
        {
            touches.down(id, 40.0 + 2.0 * id, 0.0);
        }
        touches.down(InputState.POINTERS, 100.0, 100.0);
        step();
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            assertPointer(pointer, pointer, 0.0, true);
        }

        touches.up(4, 48.0, 0.0);
        touches.move(InputState.POINTERS, 102.0, 100.0);
        touches.up(InputState.POINTERS, 102.0, 100.0);
        step();
        assertPointer(4, 4.0, 0.0, false);
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            assertEquals(pointer != 4, state.isPointerInside(pointer));
        }
    }

    /**
     * A move to the same position posts nothing; a move or end of an unknown touch is ignored; a touch already down
     * keeps its index.
     */
    @Test
    void testIgnored()
    {
        touches.down(1, 60.0, 40.0);
        final int posted = inbox.getPosted().size();
        touches.move(1, 60.0, 40.0);
        touches.down(1, 70.0, 40.0);
        touches.move(2, 80.0, 40.0);
        touches.up(2, 80.0, 40.0);
        assertEquals(posted, inbox.getPosted().size());
        step();
        assertPointer(0, 10.0, 20.0, true);
        assertFalse(state.isPointerInside(1));
    }

    /**
     * A canceled gesture ends every touch: the left pointer button released, the pointers flagged outside.
     */
    @Test
    void testCancel()
    {
        touches.down(1, 60.0, 40.0);
        touches.down(2, 80.0, 40.0);
        step();
        touches.cancel();
        step();
        assertPointer(0, 10.0, 20.0, false);
        assertPointer(1, 20.0, 20.0, false);
        assertTrue(state.wasReleased(AndroidFixtures.TOUCH));

        touches.down(3, 60.0, 40.0);
        step();
        assertPointer(0, 10.0, 20.0, true);
        assertTrue(state.wasPressed(AndroidFixtures.TOUCH));
    }
}
