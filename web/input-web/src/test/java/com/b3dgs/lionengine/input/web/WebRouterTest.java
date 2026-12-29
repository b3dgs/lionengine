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
package com.b3dgs.lionengine.input.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.TextEdit;

/**
 * Test the routing of the keys, of the typed characters, of the mouse buttons and of the focus on the JVM (REQ-IN-002,
 * REQ-IN-008, ADR-0545).
 */
final class WebRouterTest
{
    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** Events of the keys, the mouse and the touches. */
    private final DeviceEvents events = new DeviceEvents(inbox, WebFixtures.conversion());
    /** Gamepads of the browser. */
    private final FakePads pads = new FakePads();
    /** Slots of the gamepads. */
    private final WebGamepads gamepads = new WebGamepads(inbox, pads);
    /** Characters of the keys. */
    private final KeyLabels labels = new KeyLabels();
    /** Routing under test. */
    private final WebRouter router = new WebRouter(events, gamepads, labels);
    /** State of the devices. */
    private final InputState state = WebFixtures.state();

    /**
     * Creates the test.
     */
    WebRouterTest()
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
     * The text field types, erases and composes; the loss of the focus empties the composition.
     */
    @Test
    void testInputMethod()
    {
        router.onText("a\u00e9" + new String(Character.toChars(0x1F600)));
        router.onErase(1);
        router.onComposition("ka", 1);
        step();
        assertEquals("a\u00e9", state.getTypedText().applyTo(new StringBuilder()).toString());
        assertEquals("ka", state.getComposition().getText());
        assertEquals(1, state.getComposition().getCaret());

        router.onFocusChanged(false);
        step();
        assertFalse(state.getComposition().isActive());
    }

    /**
     * A text pasted is one edit, and an arrow held repeats.
     */
    @Test
    void testTextEdits()
    {
        router.onPaste("one");
        router.onKey("ArrowLeft", true, "");
        router.onKey("ArrowLeft", true, "");
        step();
        assertEquals(3, state.getTextEdits().getCount());
        assertEquals("one", state.getTextEdits().getText(0));
        assertEquals(TextEdit.LEFT, state.getTextEdits().getKind(2));
        assertEquals("one", state.getTypedText().applyTo(new StringBuilder()).toString());
    }

    /**
     * Each name of the browser gives the key at its place, and an unknown name none.
     */
    @Test
    void testKeys()
    {
        assertEquals(Key.A, WebKeys.code("KeyA"));
        assertEquals(Key.Z, WebKeys.code("KeyZ"));
        assertEquals(Key.DIGIT_0, WebKeys.code("Digit0"));
        assertEquals(Key.NUMPAD_9, WebKeys.code("Numpad9"));
        assertEquals(Key.F12, WebKeys.code("F12"));
        assertEquals(Key.F24, WebKeys.code("F24"));
        assertEquals(Key.UP, WebKeys.code("ArrowUp"));
        assertEquals(Key.SUPER_RIGHT, WebKeys.code("MetaRight"));
        assertEquals(WebKeys.NONE, WebKeys.code(""));
        assertEquals(WebKeys.NONE, WebKeys.code("AudioVolumeUp"));
    }

    /**
     * A key is held from its press to its release, and types its character, one beyond the first plane included.
     */
    @Test
    void testKeyAndText()
    {
        router.onKey("Space", true, " ");
        step();
        assertTrue(state.wasPressed(WebFixtures.JUMP));
        assertEquals(1, state.getTypedText().getCount());
        assertEquals(' ', state.getTypedText().get(0));

        router.onKey("Space", false, "");
        router.onKey("KeyA", true, new String(Character.toChars(0x1F600)));
        router.onKey("Enter", true, "\r");
        step();
        assertTrue(state.wasReleased(WebFixtures.JUMP));
        assertEquals(1, state.getTypedText().getCount());
        assertEquals(0x1F600, state.getTypedText().get(0));
    }

    /**
     * The character of a key is learnt from a press without shift, and not replaced; the keypad has none.
     */
    @Test
    void testLabels()
    {
        router.onKey("ShiftLeft", true, "");
        router.onKey("Digit1", true, "!");
        assertNull(labels.get(Key.DIGIT_1));
        router.onKey("ShiftLeft", false, "");
        router.onKey("KeyQ", true, "a");
        assertEquals("A", labels.get(Key.Q));
        labels.learn("KeyQ", "b");
        router.onKeyLabel("KeyW", "z");
        assertEquals("Z", labels.get(Key.W));
        labels.learn("Numpad1", "1");
        labels.learn("Space", " ");
        labels.learn("KeyB", "ab");
        labels.learn("Unknown", "c");
        assertEquals("A", labels.get(Key.Q));
        assertNull(labels.get(Key.NUMPAD_1));
        assertNull(labels.get(Key.SPACE));
        assertNull(labels.get(Key.B));
    }

    /**
     * The first button of the mouse is held from its press to its release.
     */
    @Test
    void testMouse()
    {
        router.onMouse(60.0, 40.0, 0b101);
        step();
        assertTrue(state.wasPressed(WebFixtures.TOUCH));
        assertEquals(10.0, state.getPointerX(0));
        router.onMouse(60.0, 40.0, 0b100);
        step();
        assertTrue(state.wasReleased(WebFixtures.TOUCH));
    }

    /**
     * The loss of the focus releases the keys, the pointer and the gamepads, which are read again with the focus; a
     * mouse button still held then is a new press.
     */
    @Test
    void testFocus()
    {
        pads.setConnected(0, true);
        pads.setPressed(0, GamepadButton.A, true);
        router.onKey("Space", true, "");
        router.onTouchDown(1, 60.0, 40.0);
        router.onTouchMove(1, 62.0, 40.0);
        router.onFrame();
        step();
        assertTrue(state.isDown(WebFixtures.JUMP));
        assertTrue(state.isDown(WebFixtures.TOUCH));
        assertTrue(state.isDown(WebFixtures.FIRE));

        router.onFocusChanged(false);
        router.onTouchUp(1, 62.0, 40.0);
        router.onFrame();
        step();
        assertFalse(state.isDown(WebFixtures.JUMP));
        assertFalse(state.isDown(WebFixtures.TOUCH));
        assertFalse(state.isDown(WebFixtures.FIRE));

        router.onFocusChanged(true);
        router.onMouse(60.0, 40.0, 1);
        router.onFrame();
        step();
        assertTrue(state.isDown(WebFixtures.TOUCH));
        assertTrue(state.isDown(WebFixtures.FIRE));
    }
}
