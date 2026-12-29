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
package com.b3dgs.lionengine.input.glfw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.TextEdit;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.FakeClipboard;
import com.b3dgs.lionengine.platform.FakeTextEntry;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.lwjgl.LwjglInputListener;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests of the GLFW adapter over a fake of the input listener hook, without natives nor display (REQ-IN-002,
 * REQ-IN-004, REQ-IN-005, ADR-0097, ADR-0098, ADR-0099, ADR-0129): the arguments, the mapping of the keys and mouse
 * buttons, what is dropped, the pointer at a scale of 2, the focus loss, the drops and no allocation per event.
 */
final class GlfwInputTest
{
    /** Tolerance of the converted positions. */
    private static final double EPSILON = 1E-9;
    /** Rounds of events of the allocation test. */
    private static final int EVENTS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Action bound to the right shift key. */
    private static final Action RUN = new Action(0, "run", ActionKind.DIGITAL);
    /** Action bound to the left shift key. */
    private static final Action WALK = new Action(1, "walk", ActionKind.DIGITAL);
    /** Action bound to space and the right pointer button. */
    private static final Action JUMP = new Action(2, "jump", ActionKind.DIGITAL);
    /** Action bound to the left and middle pointer buttons. */
    private static final Action FIRE = new Action(3, "fire", ActionKind.DIGITAL);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(RUN, Key.SHIFT_RIGHT)
                                                                  .bind(WALK, Key.SHIFT_LEFT)
                                                                  .bind(JUMP, Key.SPACE)
                                                                  .bind(JUMP, PointerButton.RIGHT)
                                                                  .bind(FIRE, PointerButton.LEFT)
                                                                  .bind(FIRE, PointerButton.MIDDLE)
                                                                  .build();

    /** Hook of the tests. */
    private final GlfwInputFixtures.Hook hook = new GlfwInputFixtures.Hook();
    /** Inbox of the input events. */
    private final InboxSpy inbox = new InboxSpy();
    /** State of the tests. */
    private final InputState state = new InputState(BINDINGS);

    /**
     * Creates an adapter attached to the state of the tests, on a platform presenting the frame at the scale 1.
     *
     * @return The listener the adapter added to the hook.
     */
    private LwjglInputListener attach()
    {
        final GlfwInput input = new GlfwInput(GlfwInputFixtures.platform(), inbox, hook, GlfwInputFixtures.NAMES);
        input.attach(state);
        return hook.getListener();
    }

    /**
     * Delivers the input events and runs one step.
     */
    private void step()
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * Invalid arguments are refused, before any listener is added; a valid adapter adds one listener, and is the
     * built-in device: index {@code 0}, always connected, created detached.
     */
    @Test
    void testArguments()
    {
        final HeadlessPlatform platform = GlfwInputFixtures.platform();
        assertThrows(IllegalArgumentException.class, () -> new GlfwInput(null, inbox));
        assertThrows(IllegalArgumentException.class, () -> new GlfwInput(null, inbox, hook, GlfwInputFixtures.NAMES));
        assertThrows(IllegalArgumentException.class,
                     () -> new GlfwInput(platform, null, hook, GlfwInputFixtures.NAMES));
        assertEquals(0, hook.getAdded());

        final GlfwInput input = new GlfwInput(platform, inbox, hook, GlfwInputFixtures.NAMES);
        assertEquals(1, hook.getAdded());
        assertFalse(input.isAttached());
        assertEquals(0, input.getIndex());
        assertTrue(input.isConnected());
        input.attach(state);
        assertTrue(input.isAttached());
        assertTrue(input.isAttachedTo(state));
        input.detach();
        assertFalse(input.isAttached());
    }

    /**
     * A key gives what it types under the layout, a letter in upper case; a character without a single upper case and a
     * name of several characters are kept; the keypad, a key without character and a code that is no key give nothing.
     */
    @Test
    void testKeyCharacter()
    {
        final GlfwInput input = new GlfwInput(GlfwInputFixtures.platform(), inbox, hook, GlfwInputFixtures.NAMES);

        assertEquals("Z", input.getKeyCharacter(Key.W));
        assertEquals("&", input.getKeyCharacter(Key.DIGIT_1));
        assertEquals(String.valueOf((char) 0xC9), input.getKeyCharacter(Key.DIGIT_2));
        assertEquals(String.valueOf((char) 0xDF), input.getKeyCharacter(Key.MINUS));
        assertEquals("^^", input.getKeyCharacter(Key.GRAVE));
        assertNull(input.getKeyCharacter(Key.NUMPAD_1));
        assertNull(input.getKeyCharacter(Key.COMMA));
        assertNull(input.getKeyCharacter(Key.SPACE));
        assertNull(input.getKeyCharacter(Key.BACK));
        assertNull(input.getKeyCharacter(PointerButton.LEFT));
        assertThrows(IllegalArgumentException.class, () -> input.getKeyCharacter(InputState.NO_CODE));
    }

    /**
     * Typed characters reach the step as typed text, repeats included, whatever the keys held; a character that is
     * not typable is dropped.
     */
    @Test
    void testTyped()
    {
        final LwjglInputListener listener = attach();

        listener.onKey(GLFW.GLFW_KEY_SPACE, true);
        listener.onCharacter(' ');
        listener.onCharacter(' ');
        listener.onCharacter(0xE9);
        listener.onCharacter(0x1F600);
        listener.onCharacter('\n');
        listener.onCharacter(0xD800);
        step();

        assertTrue(state.wasPressed(JUMP));
        assertEquals("  \u00e9" + new String(Character.toChars(0x1F600)),
                     state.getTypedText().appendTo(new StringBuilder()).toString());
        step();
        assertEquals(0, state.getTypedText().getCount());
    }

    /**
     * The repeats of an arrow edit the text and press nothing; the paste shortcut gives the clipboard only while the
     * text entry is started.
     */
    @Test
    void testTextEdits()
    {
        final HeadlessPlatform platform = GlfwInputFixtures.platform();
        final FakeTextEntry entry = new FakeTextEntry();
        final FakeClipboard clipboard = new FakeClipboard();
        platform.setCapability(TextEntry.class, entry);
        platform.setCapability(Clipboard.class, clipboard);
        clipboard.setText("copied");
        new GlfwInput(platform, inbox, hook, GlfwInputFixtures.NAMES).attach(state);
        final LwjglInputListener listener = hook.getListener();

        listener.onKey(GLFW.GLFW_KEY_LEFT, true);
        listener.onKeyRepeated(GLFW.GLFW_KEY_LEFT);
        listener.onKeyRepeated(GLFW.GLFW_KEY_KP_EQUAL);
        listener.onKey(GLFW.GLFW_KEY_LEFT_CONTROL, true);
        listener.onKey(GLFW.GLFW_KEY_V, true);
        step();
        assertEquals(2, state.getTextEdits().getCount());
        assertEquals(TextEdit.LEFT, state.getTextEdits().getKind(1));

        entry.start();
        listener.onKey(GLFW.GLFW_KEY_V, false);
        listener.onKey(GLFW.GLFW_KEY_V, true);
        step();
        assertEquals("copied", state.getTextEdits().getText(0));
    }

    /**
     * The text composed and the erasing reach the state; a focus loss empties the composition.
     */
    @Test
    void testComposition()
    {
        final LwjglInputListener listener = attach();

        listener.onComposition("ka", 1);
        listener.onErase();
        listener.onErase();
        step();
        assertEquals("ka", state.getComposition().getText());
        assertEquals(1, state.getComposition().getCaret());
        assertEquals(2, state.getTypedText().getErasedCount());

        listener.onFocusChanged(false);
        step();
        assertFalse(state.getComposition().isActive());
        assertEquals(0, state.getTypedText().getErasedCount());
    }

    /**
     * Keys map by their GLFW token, the left and right modifiers apart, and mouse buttons 1 to 3 by their position;
     * presses and releases reach the state at the next step.
     */
    @Test
    void testMapping()
    {
        final LwjglInputListener listener = attach();

        listener.onKey(GLFW.GLFW_KEY_SPACE, true);
        listener.onKey(GLFW.GLFW_KEY_LEFT_SHIFT, true);
        listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_MIDDLE, true);
        step();
        assertTrue(state.wasPressed(JUMP));
        assertTrue(state.wasPressed(WALK));
        assertTrue(state.wasPressed(FIRE));
        assertFalse(state.isDown(RUN));

        listener.onKey(GLFW.GLFW_KEY_SPACE, false);
        listener.onKey(GLFW.GLFW_KEY_LEFT_SHIFT, false);
        listener.onKey(GLFW.GLFW_KEY_RIGHT_SHIFT, true);
        listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_MIDDLE, false);
        listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_RIGHT, true);
        step();
        assertTrue(state.isDown(JUMP));
        assertFalse(state.isDown(WALK));
        assertTrue(state.wasPressed(RUN));
        assertTrue(state.wasReleased(FIRE));

        listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_RIGHT, false);
        listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
        listener.onKey(GLFW.GLFW_KEY_RIGHT_SHIFT, false);
        step();
        assertTrue(state.wasReleased(JUMP));
        assertTrue(state.wasReleased(RUN));
        assertTrue(state.wasPressed(FIRE));
        assertEquals(PointerButton.LEFT, state.getPressedCode());
    }

    /**
     * Keys and buttons without engine code post nothing, nor a focus gained.
     */
    @Test
    void testIgnored()
    {
        final LwjglInputListener listener = attach();

        listener.onKey(GLFW.GLFW_KEY_KP_EQUAL, true);
        listener.onKey(GLFW.GLFW_KEY_WORLD_1, true);
        listener.onKey(GLFW.GLFW_KEY_UNKNOWN, true);
        listener.onKey(GLFW.GLFW_KEY_KP_EQUAL, false);
        listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_4, true);
        listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_8, false);
        listener.onFocusChanged(true);

        assertEquals(0, inbox.getPosted().size());
    }

    /**
     * The cursor in device pixels is converted at delivery with the inverse of the presentation geometry, here the 320
     * by 240 frame at the scale 2 on a 640 by 480 surface, and flagged outside beyond it; its exit keeps its last
     * position, flagged outside.
     */
    @Test
    void testPointerAtScale()
    {
        final GlfwInput input = new GlfwInput(GlfwInputFixtures.platform(ScalingPolicy.INTEGER, 640, 480),
                                              inbox,
                                              hook,
                                              GlfwInputFixtures.NAMES);
        input.attach(state);
        final LwjglInputListener listener = hook.getListener();

        listener.onCursorMoved(101.0, 50.0);
        step();
        assertEquals(50.5, state.getPointerX(GlfwListener.MOUSE), EPSILON);
        assertEquals(25.0, state.getPointerY(GlfwListener.MOUSE), EPSILON);
        assertTrue(state.isPointerInside(GlfwListener.MOUSE));

        listener.onCursorMoved(639.0, 479.0);
        step();
        assertEquals(319.5, state.getPointerX(GlfwListener.MOUSE), EPSILON);
        assertEquals(239.5, state.getPointerY(GlfwListener.MOUSE), EPSILON);
        assertTrue(state.isPointerInside(GlfwListener.MOUSE));

        listener.onCursorMoved(640.0, 100.0);
        step();
        assertEquals(320.0, state.getPointerX(GlfwListener.MOUSE), EPSILON);
        assertFalse(state.isPointerInside(GlfwListener.MOUSE));

        listener.onCursorMoved(20.0, 30.0);
        listener.onCursorExited();
        step();
        assertEquals(10.0, state.getPointerX(GlfwListener.MOUSE), EPSILON);
        assertEquals(15.0, state.getPointerY(GlfwListener.MOUSE), EPSILON);
        assertFalse(state.isPointerInside(GlfwListener.MOUSE));
    }

    /**
     * Losing the focus releases the held keys and buttons at the next step, the pointer position kept; gaining it back
     * changes nothing, and a key still held counts from its next press.
     */
    @Test
    void testFocusLost()
    {
        final LwjglInputListener listener = attach();
        listener.onKey(GLFW.GLFW_KEY_SPACE, true);
        listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
        listener.onCursorMoved(30.0, 40.0);
        step();
        assertTrue(state.wasPressed(JUMP));
        assertTrue(state.wasPressed(FIRE));

        listener.onFocusChanged(false);
        step();
        assertTrue(state.wasReleased(JUMP));
        assertTrue(state.wasReleased(FIRE));
        assertFalse(state.isDown(JUMP));
        assertEquals(30.0, state.getPointerX(GlfwListener.MOUSE), EPSILON);
        assertTrue(state.isPointerInside(GlfwListener.MOUSE));

        listener.onFocusChanged(true);
        listener.onKey(GLFW.GLFW_KEY_SPACE, false);
        step();
        assertFalse(state.isDown(JUMP));
        assertFalse(state.wasReleased(JUMP));

        listener.onKey(GLFW.GLFW_KEY_SPACE, true);
        step();
        assertTrue(state.wasPressed(JUMP));
    }

    /**
     * Events refused by a full inbox are dropped and counted.
     */
    @Test
    void testDropped()
    {
        final InboxSpy full = new InboxSpy(1);
        final GlfwInput input = new GlfwInput(GlfwInputFixtures.platform(), full, hook, GlfwInputFixtures.NAMES);

        hook.getListener().onKey(GLFW.GLFW_KEY_A, true);
        hook.getListener().onKey(GLFW.GLFW_KEY_B, true);

        assertEquals(1L, input.getDroppedCount());
        assertEquals(1L, full.getDroppedCount());
    }

    /**
     * Key presses, releases, button presses, cursor moves and focus losses allocate nothing, measured in steady state
     * by {@link AllocationMeasure}.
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
        final GlfwInput input = new GlfwInput(GlfwInputFixtures.platform(), loopInbox, hook, GlfwInputFixtures.NAMES);
        input.attach(state);
        final LwjglInputListener listener = hook.getListener();
        final int[] pressed = new int[1];
        final Runnable round = () -> pressed[0] = play(listener, loopInbox);

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(EVENTS, pressed[0]);
        assertEquals(0L, input.getDroppedCount());
    }

    /**
     * Sends key presses and releases, a button press, cursor moves and a focus loss, each round followed by a delivery
     * and a step.
     *
     * @param listener The listener of the adapter.
     * @param loopInbox The inbox.
     * @return The number of steps that saw a press of the jump action.
     */
    private int play(LwjglInputListener listener, Inbox loopInbox)
    {
        int count = 0;
        for (int i = 0; i < EVENTS; i++)
        {
            listener.onKey(GLFW.GLFW_KEY_SPACE, true);
            listener.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
            listener.onCursorMoved(i % GlfwInputFixtures.WIDTH, 10.0);
            listener.onKey(GLFW.GLFW_KEY_SPACE, false);
            listener.onFocusChanged(false);
            listener.onFocusChanged(true);
            loopInbox.deliverAll();
            state.advance();
            count += state.wasPressed(JUMP) ? 1 : 0;
        }
        return count;
    }
}
