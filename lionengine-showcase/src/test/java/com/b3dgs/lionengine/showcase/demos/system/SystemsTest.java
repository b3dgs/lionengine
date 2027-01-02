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
package com.b3dgs.lionengine.showcase.demos.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.replay.ReplayPlayback;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoFixture;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests the demos of the systems.
 */
final class SystemsTest
{
    /** The demo played. */
    private final DemoFixture fixture = new DemoFixture();

    /**
     * Creates the test.
     */
    SystemsTest()
    {
        super();
    }

    /**
     * Releases the demo.
     */
    @AfterEach
    void close()
    {
        fixture.close();
    }

    /**
     * Presses and releases a key, one step each.
     *
     * @param code The key.
     */
    private void type(int code)
    {
        fixture.press(code);
        fixture.step();
        fixture.release(code);
        fixture.step();
    }

    /**
     * Test the widgets: the keys change the values, which another language and the mirror keep.
     */
    @Test
    void testWidgets()
    {
        final WidgetsDemo demo = fixture.open(WidgetsDemo::new);
        fixture.step();
        final double scale = demo.getPage().getScale();
        final int color = demo.getPage().getColor();
        type(Key.DOWN);
        type(Key.RIGHT);
        type(Key.DOWN);
        type(Key.RIGHT);
        type(Key.DOWN);
        type(Key.SPACE);
        final String name = demo.getPage().getName();
        final double larger = demo.getPage().getScale();
        final int other = demo.getPage().getColor();

        assertFalse(name.isEmpty());
        assertTrue(larger > scale);
        assertNotEquals(color, other);
        assertTrue(demo.getPage().isTurning());

        fixture.getKit().getGame().getStrings().cycle(1);
        fixture.step();
        fixture.tap(DemoControls.SECOND);
        fixture.getKit().getGame().getStrings().cycle(1);
        fixture.step();

        assertEquals(name, demo.getPage().getName());
        assertEquals(larger, demo.getPage().getScale());
        assertEquals(other, demo.getPage().getColor());
        assertTrue(demo.getPage().isTurning());
        assertNotNull(demo.getScreen().getPage());
    }

    /**
     * Test the devices: the last key is named, and the bindings of the demos come back after.
     */
    @Test
    void testInput()
    {
        final InputDemo demo = fixture.open(InputDemo::new);
        final DemoControls controls = fixture.getKit().getControls();
        type(Key.K);

        assertEquals("K", demo.getLast());

        fixture.press(Key.N);
        controls.getInput().advance();

        assertFalse(controls.wasPressed(DemoControls.NEXT));

        fixture.release(Key.N);
        fixture.getKit().close();
        fixture.press(Key.N);
        controls.getInput().advance();

        assertTrue(controls.wasPressed(DemoControls.NEXT));
    }

    /**
     * Test the actions of the keys: one by key, none shared with the demos.
     */
    @Test
    void testKeyActions()
    {
        final KeyActions actions = new KeyActions();
        actions.extend(fixture.getKit().getControls().getInput().getState().getBindings());
        final Set<Integer> ids = new HashSet<>();
        int keys = 0;
        for (final int[] row : KeyboardView.CODES)
        {
            for (final int code : row)
            {
                keys++;
                ids.add(Integer.valueOf(actions.get(code).id()));

                assertTrue(actions.get(code).id() > DemoControls.CLICK.id());
            }
        }

        assertEquals(keys, ids.size());
        assertEquals(2, actions.getAll(Key.A, Key.B).length);
    }

    /**
     * Test the sounds: the head under the water muffles them.
     */
    @Test
    void testSound()
    {
        final SoundDemo demo = fixture.open(SoundDemo::new);
        fixture.step();

        assertFalse(demo.isUnderWater());

        final String dry = fixture.getLine(2);
        fixture.press(Key.RIGHT);
        fixture.press(Key.DOWN);
        for (int i = 0; i < 300 && !demo.isUnderWater(); i++)
        {
            fixture.step();
        }

        assertTrue(demo.isUnderWater());
        assertNotEquals(dry, fixture.getLine(2));

        final String room = fixture.getLine(0);
        fixture.tap(DemoControls.SECOND);

        assertNotEquals(room, fixture.getLine(0));
    }

    /**
     * Test the tweens: the picture ends at rest, and starts again with the action.
     */
    @Test
    void testTweens()
    {
        fixture.open(TweensDemo::new);
        fixture.step();
        final String speed = fixture.getLine(0);
        fixture.tap(DemoControls.SECOND);

        assertNotEquals(speed, fixture.getLine(0));

        fixture.play(3.0);

        assertTrue(fixture.getFrame().size() > 12 * 24);
    }

    /**
     * Test the flight: the same start and the same moves give the same flight, another start gives another one.
     */
    @Test
    void testFlight()
    {
        final Flight first = new Flight(3L);
        final Flight second = new Flight(3L);
        final Flight other = new Flight(4L);
        for (int i = 0; i < 300; i++)
        {
            for (final Flight flight : new Flight[]
            {
                first, second, other
            })
            {
                flight.steerAlone();
                flight.update();
            }

            assertEquals(first.getHash(), second.getHash());
        }

        assertNotEquals(first.getHash(), other.getHash());
        assertTrue(first.getX() >= 0.0 && first.getX() <= Flight.WIDTH);
        assertTrue(first.getY() >= 0.0 && first.getY() <= Flight.HEIGHT);
    }

    /**
     * Test the replay: played again it is the same flight, but not from another start.
     */
    @Test
    void testReplay()
    {
        final ReplayDemo demo = fixture.open(ReplayDemo::new);
        fixture.press(Key.UP);
        fixture.play(1.0);
        fixture.release(Key.UP);
        fixture.play(3.0);

        assertNull(demo.getPlayback());

        fixture.tap(DemoControls.FIRST);
        fixture.play(5.0);

        assertEquals(ReplayPlayback.NO_STEP, demo.getPlayback().getDivergence());
        assertFalse(demo.getPlayback().hasNext());
        assertEquals(demo.getFlight(0).getHash(), demo.getFlight(1).getHash());

        fixture.tap(DemoControls.SECOND);
        fixture.play(5.0);

        assertNotEquals(ReplayPlayback.NO_STEP, demo.getPlayback().getDivergence());

        fixture.tap(DemoControls.FIRST);

        assertNull(demo.getPlayback());
        assertNull(demo.getFlight(1));
    }

    /**
     * Test the network: the other computer shows each boat near its place, whatever the link.
     */
    @Test
    void testNetwork()
    {
        final NetworkDemo demo = fixture.open(NetworkDemo::new);
        for (int link = 0; link < 3; link++)
        {
            fixture.play(3.0);
            for (int i = 0; i < Fleet.BOAT_COUNT; i++)
            {
                final Transformable real = demo.getFleet().getPlace(i);
                final Transformable seen = demo.getLookout().getPlace(demo.getFleet().getNumber(i));

                assertNotNull(seen);

                final double far = Math.hypot(seen.getX() - real.getX(), seen.getY() - real.getY());

                assertTrue(far > 0.0 && far < 6.0, "Boat " + i + " off by " + far);
            }
            fixture.tap(DemoControls.FIRST);
        }
    }
}
