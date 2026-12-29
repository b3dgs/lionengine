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

import android.view.KeyEvent;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Test the routing of the Android input on the JVM: keyboard keys to the built-in device, gamepad keys to their slot,
 * the back key to the built-in device whatever its source, key repeat, keys passed on, focus loss, the close request
 * of the back key vetoed while it is bound, and no allocation per event (REQ-IN-002, REQ-IN-005, ADR-0097, ADR-0099,
 * ADR-0122).
 */
final class AndroidRouterTest
{
    /** Android device id of a keyboard. */
    private static final int KEYBOARD = 3;
    /** Android device id of a gamepad. */
    private static final int GAMEPAD = 12;
    /** Rounds of the allocation test. */
    private static final int ROUNDS = 2_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** Events of the built-in device. */
    private final DeviceEvents keys = new DeviceEvents(inbox, AndroidFixtures.conversion());
    /** Gamepad slots. */
    private final AndroidGamepads gamepads = new AndroidGamepads(inbox);
    /** Routing under test. */
    private final AndroidRouter router = new AndroidRouter(keys, gamepads);
    /** State of the built-in device. */
    private final InputState state = AndroidFixtures.state();
    /** State of the first gamepad slot. */
    private final InputState pad = AndroidFixtures.state();

    /**
     * Creates the test.
     */
    AndroidRouterTest()
    {
        keys.attach(state);
        gamepads.getDevice(0).attach(pad);
    }

    /**
     * Delivers the inbox and runs one step of both states.
     */
    private void step()
    {
        inbox.deliverAll();
        state.advance();
        pad.advance();
    }

    /**
     * A keyboard key is pressed and released on the built-in device, and consumed.
     */
    @Test
    void testKeyboard()
    {
        assertTrue(router.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, true, 0));
        step();
        assertTrue(state.wasPressed(AndroidFixtures.JUMP));
        assertEquals(Key.SPACE, state.getPressedCode());

        assertTrue(router.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, false, 0));
        step();
        assertTrue(state.wasReleased(AndroidFixtures.JUMP));
    }

    /**
     * A typed character reaches the built-in device as typed text, repeats and capitals included; a dead key, a key
     * without character and a control character give none.
     */
    @Test
    void testTyped()
    {
        router.type('h');
        router.type('h');
        router.type('H');
        router.type(0x1F600);
        router.type(0);
        router.type('\n');
        router.type(0x80000000 | '`');
        step();

        assertEquals("hhH" + new String(Character.toChars(0x1F600)),
                     state.getTypedText().appendTo(new StringBuilder()).toString());
        assertEquals(0, pad.getTypedText().getCount());
        step();
        assertEquals(0, state.getTypedText().getCount());
    }

    /**
     * The text of the input method is typed, a line break is the enter key, and its erasing is also a press of the
     * backspace key.
     */
    @Test
    void testInputMethod()
    {
        router.text("one");
        step();
        assertEquals("one", state.getTextEdits().getText(0));

        router.text("a\nb");
        assertStepCode(Key.ENTER);
        assertEquals("ab", state.getTypedText().applyTo(new StringBuilder()).toString());

        router.erase(3);
        assertStepCode(Key.BACKSPACE);
        assertEquals(3, state.getTypedText().getErasedCount());
    }

    /**
     * Advances one step and checks the key pressed in it.
     *
     * @param code The key expected.
     */
    private void assertStepCode(int code)
    {
        step();
        assertEquals(code, state.getPressedCode());
    }

    /**
     * A repeated key down is consumed but is no press, even after a focus loss forgot the key.
     */
    @Test
    void testRepeat()
    {
        router.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, true, 0);
        step();
        router.focusLost();
        assertTrue(router.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, true, 1));
        step();
        assertTrue(state.wasReleased(AndroidFixtures.JUMP));
        assertFalse(state.isDown(AndroidFixtures.JUMP));

        router.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, false, 0);
        router.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, true, 0);
        step();
        assertTrue(state.wasPressed(AndroidFixtures.JUMP));
    }

    /**
     * A repeated arrow edits the text again.
     */
    @Test
    void testRepeatEdits()
    {
        router.key(KeyEvent.KEYCODE_DPAD_LEFT, false, KEYBOARD, true, 0);
        router.key(KeyEvent.KEYCODE_DPAD_LEFT, false, KEYBOARD, true, 1);
        step();
        assertEquals(2, state.getTextEdits().getCount());
    }

    /**
     * A key without engine code is passed on and posts nothing.
     */
    @Test
    void testPassedOn()
    {
        assertFalse(router.key(KeyEvent.KEYCODE_VOLUME_UP, false, KEYBOARD, true, 0));
        assertFalse(router.key(KeyEvent.KEYCODE_MENU, false, KEYBOARD, true, 0));
        assertFalse(router.key(KeyEvent.KEYCODE_BUTTON_L2, true, GAMEPAD, true, 0));
        assertFalse(router.key(KeyEvent.KEYCODE_A, true, GAMEPAD, true, 0));
        assertEquals(0, inbox.getPosted().size());
        assertFalse(gamepads.isConnected(GAMEPAD));
    }

    /**
     * A key from a gamepad goes to its slot by the gamepad table: the directional keys are the D-pad there and the
     * arrows on a keyboard.
     */
    @Test
    void testGamepadKeys()
    {
        assertTrue(router.key(KeyEvent.KEYCODE_BUTTON_A, true, GAMEPAD, true, 0));
        assertTrue(router.key(KeyEvent.KEYCODE_DPAD_LEFT, true, GAMEPAD, true, 0));
        assertTrue(router.key(KeyEvent.KEYCODE_DPAD_LEFT, false, KEYBOARD, true, 0));
        step();
        assertTrue(pad.wasConnected(1));
        assertTrue(pad.wasPressed(AndroidFixtures.FIRE));
        assertTrue(pad.isDown(AndroidFixtures.LEFT_PAD));
        assertEquals(Key.LEFT, state.getPressedCode());
        assertFalse(state.isDown(AndroidFixtures.FIRE));

        router.key(KeyEvent.KEYCODE_BUTTON_A, true, GAMEPAD, false, 0);
        step();
        assertTrue(pad.wasReleased(AndroidFixtures.FIRE));
    }

    /**
     * The trigger keys are read from a gamepad without trigger axes only: from another one, and from a keyboard, they
     * are passed on.
     */
    @Test
    void testTriggerKeys()
    {
        final AndroidGamepads slots = new AndroidGamepads(inbox, MotorSource.NONE, id -> id != GAMEPAD);
        final AndroidRouter routing = new AndroidRouter(keys, slots);
        final InputState pad = AndroidFixtures.state();
        slots.getDevice(0).attach(pad);

        assertTrue(routing.key(KeyEvent.KEYCODE_BUTTON_R2, true, GAMEPAD, true, 0));
        inbox.deliverAll();
        pad.advance();
        assertEquals(1.0, pad.getValue(AndroidFixtures.THROTTLE));
        assertTrue(routing.key(KeyEvent.KEYCODE_BUTTON_R2, true, GAMEPAD, false, 0));
        inbox.deliverAll();
        pad.advance();
        assertEquals(0.0, pad.getValue(AndroidFixtures.THROTTLE));

        assertFalse(routing.key(KeyEvent.KEYCODE_BUTTON_R2, true, GAMEPAD + 1, true, 0));
        assertFalse(routing.key(KeyEvent.KEYCODE_BUTTON_R2, false, GAMEPAD, true, 0));
    }

    /**
     * The back key goes to the built-in device, also from a gamepad.
     */
    @Test
    void testBack()
    {
        assertTrue(router.key(KeyEvent.KEYCODE_BACK, true, GAMEPAD, true, 0));
        step();
        assertEquals(Key.BACK, state.getPressedCode());
        assertFalse(gamepads.isConnected(GAMEPAD));
        assertTrue(router.key(KeyEvent.KEYCODE_BACK, false, KEYBOARD, false, 0));
        assertTrue(router.key(KeyEvent.KEYCODE_BACK, false, KEYBOARD, true, 0));
        step();
        assertEquals(Key.BACK, state.getPressedCode());
        assertEquals("KEY_BACK", InputCodes.getName(Key.BACK));
    }

    /**
     * Focus loss releases the keys of the built-in device and the buttons and axes of the gamepads, and keeps the
     * touch positions.
     */
    @Test
    void testFocusLost()
    {
        router.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, true, 0);
        router.key(KeyEvent.KEYCODE_BUTTON_A, true, GAMEPAD, true, 0);
        gamepads.axis(GAMEPAD, GamepadAxis.RIGHT_TRIGGER, 0.5);
        router.getTouches().down(0, 60.0, 40.0);
        step();
        assertTrue(state.isDown(AndroidFixtures.TOUCH));

        router.focusLost();
        step();
        assertTrue(state.wasReleased(AndroidFixtures.JUMP));
        assertTrue(state.wasReleased(AndroidFixtures.TOUCH));
        assertTrue(pad.wasReleased(AndroidFixtures.FIRE));
        assertEquals(0.0, pad.getValue(AndroidFixtures.THROTTLE));
        assertTrue(state.isPointerInside(0));
        assertEquals(10.0, state.getPointerX(0));

        router.getTouches().up(0, 60.0, 40.0);
        step();
        assertFalse(state.wasReleased(AndroidFixtures.TOUCH));
        assertFalse(state.isPointerInside(0));
    }

    /**
     * The close request is vetoed while the state of the built-in device binds the back key, accepted otherwise and
     * when detached.
     */
    @Test
    void testCloseRequest()
    {
        assertTrue(router.onCloseRequested());
        router.setState(state);
        assertTrue(router.onCloseRequested());

        state.setBindings(AndroidFixtures.bindingsWithBack());
        assertFalse(router.onCloseRequested());
        router.setState(new InputState(AndroidFixtures.bindingsWithBack()));
        assertFalse(router.onCloseRequested());
        router.setState(null);
        assertTrue(router.onCloseRequested());
    }

    /**
     * With several states, the close request is vetoed while one of them binds the back key.
     */
    @Test
    void testCloseRequestShared()
    {
        final InputState back = new InputState(AndroidFixtures.bindingsWithBack());
        router.setState(state);
        router.addState(back);
        router.addState(back);
        assertFalse(router.onCloseRequested());

        router.removeState(state);
        assertFalse(router.onCloseRequested());
        router.removeState(back);
        assertTrue(router.onCloseRequested());
        router.removeState(null);
        assertTrue(router.onCloseRequested());
    }

    /**
     * Routing keys, touches and gamepad events through the inbox of a game loop allocates nothing, measured in steady
     * state by {@link AllocationMeasure}.
     */
    @Test
    void testNoAllocation()
    {
        final Inbox loopInbox = new GameLoop(LoopConfig.DEFAULT, new ControllableClock(), new Log(), step ->
        {
            // No step in this test.
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        }).getInbox();
        final DeviceEvents events = new DeviceEvents(loopInbox, AndroidFixtures.conversion());
        final AndroidGamepads slots = new AndroidGamepads(loopInbox);
        final AndroidRouter routing = new AndroidRouter(events, slots);
        final InputState keyState = AndroidFixtures.state();
        final InputState padState = AndroidFixtures.state();
        events.attach(keyState);
        slots.getDevice(0).attach(padState);
        final int[] jumps = new int[1];
        final Runnable round = () -> jumps[0] = play(routing, loopInbox, keyState, padState);

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(ROUNDS, jumps[0]);
    }

    /**
     * Routes keys, touches, axes and the hat, each round followed by a delivery and a step.
     *
     * @param routing The routing.
     * @param loopInbox The inbox.
     * @param keyState The state of the built-in device.
     * @param padState The state of the gamepad.
     * @return The number of steps that saw a jump.
     */
    private static int play(AndroidRouter routing, Inbox loopInbox, InputState keyState, InputState padState)
    {
        int jumps = 0;
        for (int i = 0; i < ROUNDS; i++)
        {
            final double position = 40.0 + i % 2;
            routing.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, true, 0);
            routing.key(KeyEvent.KEYCODE_SPACE, false, KEYBOARD, false, 0);
            routing.key(KeyEvent.KEYCODE_BUTTON_A, true, GAMEPAD, true, 0);
            routing.key(KeyEvent.KEYCODE_BUTTON_A, true, GAMEPAD, false, 0);
            routing.getTouches().down(1, position, position);
            routing.getTouches().move(1, position + 1.0, position);
            routing.getTouches().up(1, position + 1.0, position);
            routing.getGamepads().axis(GAMEPAD, GamepadAxis.LEFT_X, position / 100.0);
            routing.getGamepads().hat(GAMEPAD, i % 3 - 1.0, 0.0);
            loopInbox.deliverAll();
            keyState.advance();
            padState.advance();
            if (keyState.wasPressed(AndroidFixtures.JUMP))
            {
                jumps++;
            }
        }
        return jumps;
    }
}
