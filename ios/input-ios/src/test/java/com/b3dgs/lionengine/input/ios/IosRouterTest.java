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
package com.b3dgs.lionengine.input.ios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * Test the routing of the keys, of the typed characters and of the focus on the JVM (REQ-IN-002, REQ-IN-008, ADR-0543).
 */
final class IosRouterTest
{
    /** Usage of space. */
    private static final int SPACE = 44;
    /** Usage of the up arrow. */
    private static final int ARROW = 82;

    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** Events of the keys and touches. */
    private final DeviceEvents events = new DeviceEvents(inbox, IosFixtures.conversion());
    /** Gamepads. */
    private final IosGamepads gamepads = new IosGamepads(inbox);
    /** Routing under test. */
    private final IosRouter router = new IosRouter(events, gamepads);
    /** State of the devices. */
    private final InputState state = IosFixtures.state();

    /**
     * Creates the test.
     */
    IosRouterTest()
    {
        events.attach(state);
        gamepads.getDevice(0).attach(state);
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
     * Each usage gives the key at its place, and a usage out of the table none.
     */
    @Test
    void testKeys()
    {
        assertEquals(Key.A, IosKeys.code(4));
        assertEquals(Key.DIGIT_0, IosKeys.code(39));
        assertEquals(Key.UP, IosKeys.code(ARROW));
        assertEquals(Key.SUPER_RIGHT, IosKeys.code(231));
        assertEquals(IosKeys.NONE, IosKeys.code(0));
        assertEquals(IosKeys.NONE, IosKeys.code(-1));
        assertEquals(IosKeys.NONE, IosKeys.code(232));
    }

    /**
     * A key is held from its press to its release, and types its character once, at the press.
     */
    @Test
    void testKeyAndText()
    {
        router.onKey(SPACE, true, " ");
        step();
        assertTrue(state.wasPressed(IosFixtures.JUMP));
        assertEquals(1, state.getTypedText().getCount());
        assertEquals(' ', state.getTypedText().get(0));

        router.onKey(SPACE, false, " ");
        step();
        assertTrue(state.wasReleased(IosFixtures.JUMP));
        assertEquals(0, state.getTypedText().getCount());
    }

    /**
     * A character beyond the first plane is one character; the name iOS gives to an arrow and a control character are
     * not typed.
     */
    @Test
    void testTextFiltered()
    {
        router.onKey(4, true, new String(Character.toChars(0x1F600)));
        router.onKey(ARROW, true, "UIKeyInputUpArrow");
        router.onKey(40, true, "\r");
        step();
        assertEquals(1, state.getTypedText().getCount());
        assertEquals(0x1F600, state.getTypedText().get(0));
    }

    /**
     * The text field types, erases and composes; the loss of the focus empties the composition.
     */
    @Test
    void testInputMethod()
    {
        router.onText("a\u00e9b");
        router.onErase(1);
        router.onComposition("ka", 1);
        step();
        assertEquals("a\u00e9", state.getTypedText().applyTo(new StringBuilder()).toString());
        assertEquals("ka", state.getComposition().getText());

        router.onFocusChanged(false);
        step();
        assertFalse(state.getComposition().isActive());
    }

    /**
     * The loss of the focus releases the keys, the touches and the gamepads, which are read again with the focus.
     */
    @Test
    void testFocus()
    {
        final FakePad pad = new FakePad();
        pad.setPressed(GamepadButton.A, true);
        gamepads.connect(pad, pad);
        router.onKey(SPACE, true, "");
        router.onTouchDown(1L, 60.0, 40.0);
        router.onFrame();
        step();
        assertTrue(state.isDown(IosFixtures.JUMP));
        assertTrue(state.isDown(IosFixtures.TOUCH));
        assertTrue(state.isDown(IosFixtures.FIRE));

        router.onFocusChanged(false);
        router.onFrame();
        step();
        assertFalse(state.isDown(IosFixtures.JUMP));
        assertFalse(state.isDown(IosFixtures.TOUCH));
        assertFalse(state.isDown(IosFixtures.FIRE));

        router.onFocusChanged(true);
        router.onFrame();
        step();
        assertTrue(state.isDown(IosFixtures.FIRE));
    }
}
