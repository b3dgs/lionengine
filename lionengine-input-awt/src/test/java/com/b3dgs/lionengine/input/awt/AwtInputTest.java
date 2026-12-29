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
package com.b3dgs.lionengine.input.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.InputEvent;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.event.KeyEvent;
import java.awt.font.TextHitInfo;
import java.text.AttributedString;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;

import org.junit.jupiter.api.Test;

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
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Test {@link AwtInput} headless: arguments, listeners, the events it drops and allocation (REQ-IN-002, REQ-IN-003,
 * ADR-0097).
 */
final class AwtInputTest
{
    /** A character outside the Basic Multilingual Plane (grinning face). */
    private static final int EMOJI = 0x1F600;
    /** Key presses and releases of the allocation test. */
    private static final int EVENTS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Action bound to the right shift key. */
    private static final Action RUN = new Action(0, "run", ActionKind.DIGITAL);
    /** Action bound to the left shift key. */
    private static final Action WALK = new Action(1, "walk", ActionKind.DIGITAL);
    /** Action bound to space and the right pointer button. */
    private static final Action JUMP = new Action(2, "jump", ActionKind.DIGITAL);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(RUN, Key.SHIFT_RIGHT)
                                                                  .bind(WALK, Key.SHIFT_LEFT)
                                                                  .bind(JUMP, Key.SPACE)
                                                                  .bind(JUMP, PointerButton.RIGHT)
                                                                  .build();

    /** Canvas of the platform. */
    private final Canvas canvas = new Canvas();

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testArguments()
    {
        final InboxSpy inbox = new InboxSpy();
        final HeadlessPlatform platform = AwtInputFixtures.platform(canvas);
        final HeadlessPlatform noSurface = new HeadlessPlatform(AwtInputFixtures.WIDTH,
                                                                AwtInputFixtures.HEIGHT,
                                                                AwtInputFixtures.REQUEST,
                                                                AwtInputFixtures.SINK);

        assertThrows(IllegalArgumentException.class, () -> new AwtInput(null, inbox));
        assertThrows(IllegalArgumentException.class, () -> new AwtInput(platform, null));
        assertThrows(IllegalArgumentException.class, () -> new AwtInput(noSurface, inbox));
    }

    /**
     * The device registers one key, mouse, mouse wheel and focus listener on the canvas and lets {@code TAB} reach
     * them.
     */
    @Test
    void testListeners()
    {
        assertTrue(canvas.getFocusTraversalKeysEnabled());

        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), new InboxSpy());

        assertEquals(1, canvas.getKeyListeners().length);
        assertEquals(1, canvas.getMouseListeners().length);
        assertEquals(1, canvas.getMouseWheelListeners().length);
        assertEquals(1, canvas.getFocusListeners().length);
        assertFalse(canvas.getFocusTraversalKeysEnabled());
        assertFalse(input.isAttached());
        assertEquals(0, input.getIndex());
        assertTrue(input.isConnected());
        assertEquals(0L, input.getDroppedCount());
    }

    /**
     * A letter key prints its letter; AWT does not tell what the others print.
     */
    @Test
    void testKeyCharacter()
    {
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), new InboxSpy());

        assertEquals("A", input.getKeyCharacter(Key.A));
        assertEquals("W", input.getKeyCharacter(Key.W));
        assertEquals("Z", input.getKeyCharacter(Key.Z));
        assertNull(input.getKeyCharacter(Key.DIGIT_1));
        assertNull(input.getKeyCharacter(Key.COMMA));
        assertNull(input.getKeyCharacter(Key.SPACE));
    }

    /**
     * The right and left modifiers and the mouse buttons reach their actions.
     */
    @Test
    void testMapping()
    {
        final InboxSpy inbox = new InboxSpy();
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), inbox);
        final InputState state = new InputState(BINDINGS);
        input.attach(state);

        AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                   KeyEvent.KEY_PRESSED,
                                                   KeyEvent.VK_SHIFT,
                                                   KeyEvent.KEY_LOCATION_RIGHT));
        AwtInputFixtures.send(AwtInputFixtures.mouse(canvas, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON3));
        inbox.deliverAll();
        state.advance();

        assertTrue(state.wasPressed(RUN));
        assertFalse(state.isDown(WALK));
        assertTrue(state.wasPressed(JUMP));

        AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                   KeyEvent.KEY_RELEASED,
                                                   KeyEvent.VK_SHIFT,
                                                   KeyEvent.KEY_LOCATION_RIGHT));
        AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                   KeyEvent.KEY_PRESSED,
                                                   KeyEvent.VK_SHIFT,
                                                   KeyEvent.KEY_LOCATION_LEFT));
        AwtInputFixtures.send(AwtInputFixtures.mouse(canvas, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON3));
        inbox.deliverAll();
        state.advance();

        assertTrue(state.wasReleased(RUN));
        assertTrue(state.wasPressed(WALK));
        assertTrue(state.wasReleased(JUMP));
    }

    /**
     * Keys and buttons without engine code, typed control characters and clicks post nothing.
     */
    @Test
    void testIgnored()
    {
        final InboxSpy inbox = new InboxSpy();
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), inbox);
        final KeyListener keys = canvas.getKeyListeners()[0];
        final MouseListener mouse = canvas.getMouseListeners()[0];
        final MouseEvent click = AwtInputFixtures.mouse(canvas, MouseEvent.MOUSE_CLICKED, MouseEvent.BUTTON1);

        AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                   KeyEvent.KEY_PRESSED,
                                                   KeyEvent.VK_NUM_LOCK,
                                                   KeyEvent.KEY_LOCATION_STANDARD));
        AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                   KeyEvent.KEY_RELEASED,
                                                   KeyEvent.VK_EQUALS,
                                                   KeyEvent.KEY_LOCATION_NUMPAD));
        AwtInputFixtures.send(AwtInputFixtures.mouse(canvas, MouseEvent.MOUSE_PRESSED, MouseEvent.NOBUTTON));
        AwtInputFixtures.send(AwtInputFixtures.mouse(canvas, MouseEvent.MOUSE_RELEASED, MouseEvent.NOBUTTON));
        keys.keyTyped(new KeyEvent(canvas, KeyEvent.KEY_TYPED, 0L, 0, KeyEvent.VK_UNDEFINED, '\b'));
        mouse.mouseClicked(click);

        assertTrue(inbox.getPosted().isEmpty());
        assertEquals(0L, input.getDroppedCount());
    }

    /**
     * Typed keys give typed text, repeats included, with their keyboard layout: capitals, accents, and a character of
     * the supplementary planes sent as two surrogate halves; a lone surrogate half and control characters are dropped,
     * and the key codes of the same keys stay independent.
     */
    @Test
    void testTyped()
    {
        final InboxSpy inbox = new InboxSpy();
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), inbox);
        final InputState state = new InputState(BINDINGS);
        input.attach(state);
        final char[] emoji = Character.toChars(EMOJI);

        AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                   KeyEvent.KEY_PRESSED,
                                                   KeyEvent.VK_SPACE,
                                                   KeyEvent.KEY_LOCATION_STANDARD));
        AwtInputFixtures.type(canvas, ' ');
        AwtInputFixtures.type(canvas, ' ');
        AwtInputFixtures.type(canvas, 'A');
        AwtInputFixtures.type(canvas, '\u00e9');
        AwtInputFixtures.type(canvas, emoji[1]);
        AwtInputFixtures.type(canvas, emoji[0]);
        AwtInputFixtures.type(canvas, emoji[1]);
        AwtInputFixtures.type(canvas, '\n');
        AwtInputFixtures.type(canvas, 'z');
        AwtInputFixtures.type(canvas, emoji[0]);
        AwtInputFixtures.type(canvas, 'y');
        inbox.deliverAll();
        state.advance();

        final StringBuilder text = state.getTypedText().appendTo(new StringBuilder());

        assertTrue(state.wasPressed(JUMP));
        assertEquals("  A\u00e9" + new String(emoji) + "zy", text.toString());
        assertEquals(0L, input.getDroppedCount());
    }

    /**
     * The repeats of an arrow edit the text and press nothing; the paste shortcut gives the clipboard while the text
     * entry is started; a character typed with Command held is a shortcut, not a text.
     */
    @Test
    void testTextEdits()
    {
        final InboxSpy inbox = new InboxSpy();
        final HeadlessPlatform platform = AwtInputFixtures.platform(canvas);
        final FakeTextEntry entry = new FakeTextEntry();
        final FakeClipboard clipboard = new FakeClipboard();
        platform.setCapability(TextEntry.class, entry);
        platform.setCapability(Clipboard.class, clipboard);
        clipboard.setText("copied");
        entry.start();
        final InputState state = new InputState(BINDINGS);
        new AwtInput(platform, inbox).attach(state);

        press(KeyEvent.VK_LEFT, KeyEvent.KEY_LOCATION_STANDARD);
        press(KeyEvent.VK_LEFT, KeyEvent.KEY_LOCATION_STANDARD);
        press(KeyEvent.VK_META, KeyEvent.KEY_LOCATION_LEFT);
        press(KeyEvent.VK_V, KeyEvent.KEY_LOCATION_STANDARD);
        for (final KeyListener listener : canvas.getKeyListeners())
        {
            listener.keyTyped(new KeyEvent(canvas,
                                           KeyEvent.KEY_TYPED,
                                           0L,
                                           InputEvent.META_DOWN_MASK,
                                           KeyEvent.VK_UNDEFINED,
                                           'v'));
        }
        inbox.deliverAll();
        state.advance();

        assertEquals(3, state.getTextEdits().getCount());
        assertEquals(TextEdit.LEFT, state.getTextEdits().getKind(1));
        assertEquals("copied", state.getTextEdits().getText(2));
    }

    /**
     * Sends the press of a key to the canvas.
     *
     * @param code The AWT virtual key code.
     * @param location The AWT key location.
     */
    private void press(int code, int location)
    {
        AwtInputFixtures.send(AwtInputFixtures.key(canvas, KeyEvent.KEY_PRESSED, code, location));
    }

    /**
     * The input method types what it accepts and composes the rest, the caret counted in it; its events are consumed. A
     * press of backspace erases, each repeat too.
     */
    @Test
    void testInputMethod()
    {
        final InboxSpy inbox = new InboxSpy();
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), inbox);
        final InputState state = new InputState(BINDINGS);
        input.attach(state);

        final InputMethodEvent composing = compose("abcd", 1, TextHitInfo.leading(2));
        final KeyEvent backspace = AwtInputFixtures.key(canvas,
                                                        KeyEvent.KEY_PRESSED,
                                                        KeyEvent.VK_BACK_SPACE,
                                                        KeyEvent.KEY_LOCATION_STANDARD);
        AwtInputFixtures.send(backspace);
        AwtInputFixtures.send(backspace);
        inbox.deliverAll();
        state.advance();

        assertTrue(composing.isConsumed());
        assertEquals(0, state.getTypedText().getCount());
        assertEquals(1, state.getTypedText().getErasedCount());
        assertEquals("bcd", state.getComposition().getText());
        assertEquals(2, state.getComposition().getCaret());

        compose("xy", 0, null);
        inbox.deliverAll();
        state.advance();
        assertEquals(2, state.getComposition().getCaret());

        compose(null, 0, null);
        inbox.deliverAll();
        state.advance();
        assertFalse(state.getComposition().isActive());
    }

    /**
     * Sends an event of the input method to the canvas.
     *
     * @param text The text, {@code null} if none.
     * @param accepted The number of characters accepted.
     * @param caret The caret, {@code null} if none.
     * @return The event.
     */
    private InputMethodEvent compose(String text, int accepted, TextHitInfo caret)
    {
        final InputMethodEvent event = new InputMethodEvent(canvas,
                                                            InputMethodEvent.INPUT_METHOD_TEXT_CHANGED,
                                                            text == null ? null
                                                                         : new AttributedString(text).getIterator(),
                                                            accepted,
                                                            caret,
                                                            null);
        for (final InputMethodListener listener : canvas.getInputMethodListeners())
        {
            listener.inputMethodTextChanged(event);
        }
        return event;
    }

    /**
     * Presses the inbox rejects are dropped and counted.
     */
    @Test
    void testDropped()
    {
        final InboxSpy inbox = new InboxSpy(1);
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), inbox);

        AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                   KeyEvent.KEY_PRESSED,
                                                   KeyEvent.VK_A,
                                                   KeyEvent.KEY_LOCATION_STANDARD));
        AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                   KeyEvent.KEY_PRESSED,
                                                   KeyEvent.VK_B,
                                                   KeyEvent.KEY_LOCATION_STANDARD));

        assertEquals(1L, input.getDroppedCount());
        assertEquals(1L, inbox.getDroppedCount());
    }

    /**
     * Losing the focus, temporarily (window deactivated) or permanently, releases the held keys and buttons at the next
     * step; gaining it back changes nothing, and a key still held counts from its next press.
     */
    @Test
    void testFocusLost()
    {
        final InboxSpy inbox = new InboxSpy();
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), inbox);
        final InputState state = new InputState(BINDINGS);
        input.attach(state);
        final KeyEvent space = AwtInputFixtures.key(canvas,
                                                    KeyEvent.KEY_PRESSED,
                                                    KeyEvent.VK_SPACE,
                                                    KeyEvent.KEY_LOCATION_STANDARD);

        AwtInputFixtures.send(space);
        AwtInputFixtures.send(AwtInputFixtures.mouse(canvas, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON3));
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasPressed(JUMP));

        AwtInputFixtures.focus(canvas, FocusEvent.FOCUS_LOST, true);
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasReleased(JUMP));
        assertFalse(state.isDown(JUMP));
        assertTrue(input.isAttached());

        AwtInputFixtures.focus(canvas, FocusEvent.FOCUS_GAINED, true);
        inbox.deliverAll();
        state.advance();
        assertFalse(state.isDown(JUMP));
        assertFalse(state.wasPressed(JUMP));

        AwtInputFixtures.send(space);
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasPressed(JUMP));
        AwtInputFixtures.focus(canvas, FocusEvent.FOCUS_LOST, false);
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasReleased(JUMP));
        assertEquals(0L, input.getDroppedCount());
    }

    /**
     * Focus losses between key presses allocate nothing beyond the AWT events, which AWT creates, measured in steady
     * state by {@link AllocationMeasure}.
     */
    @Test
    void testFocusLostNoAllocation()
    {
        final Inbox inbox = new GameLoop(LoopConfig.DEFAULT, new ControllableClock(), new Log(), step ->
        {
            // No step in this test.
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        }).getInbox();
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), inbox);
        final InputState state = new InputState(BINDINGS);
        input.attach(state);
        final KeyListener keys = canvas.getKeyListeners()[0];
        final FocusListener focus = canvas.getFocusListeners()[0];
        final KeyEvent press = AwtInputFixtures.key(canvas,
                                                    KeyEvent.KEY_PRESSED,
                                                    KeyEvent.VK_SPACE,
                                                    KeyEvent.KEY_LOCATION_STANDARD);
        final FocusEvent lost = new FocusEvent(canvas, FocusEvent.FOCUS_LOST, true);
        final int[] released = new int[1];
        final Runnable round = () -> released[0] = playFocus(keys, focus, press, lost, inbox, state);

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(EVENTS, released[0]);
    }

    /**
     * Sends key presses each followed by a focus loss, a delivery and a step.
     *
     * @param keys The key listener.
     * @param focus The focus listener.
     * @param press The press event.
     * @param lost The focus loss event.
     * @param inbox The inbox.
     * @param state The state.
     * @return The number of steps that saw a release of the jump action.
     */
    private static int playFocus(KeyListener keys,
                                 FocusListener focus,
                                 KeyEvent press,
                                 FocusEvent lost,
                                 Inbox inbox,
                                 InputState state)
    {
        int released = 0;
        for (int i = 0; i < EVENTS; i++)
        {
            keys.keyPressed(press);
            focus.focusLost(lost);
            inbox.deliverAll();
            state.advance();
            released += state.wasReleased(JUMP) ? 1 : 0;
        }
        return released;
    }

    /**
     * Mapping, posting and delivering key presses and releases through the inbox of a game loop allocates nothing
     * beyond the AWT events, which AWT creates, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testNoAllocation()
    {
        final Inbox inbox = new GameLoop(LoopConfig.DEFAULT, new ControllableClock(), new Log(), step ->
        {
            // No step in this test.
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        }).getInbox();
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), inbox);
        final InputState state = new InputState(BINDINGS);
        input.attach(state);
        final KeyListener keys = canvas.getKeyListeners()[0];
        final KeyEvent press = AwtInputFixtures.key(canvas,
                                                    KeyEvent.KEY_PRESSED,
                                                    KeyEvent.VK_SPACE,
                                                    KeyEvent.KEY_LOCATION_STANDARD);
        final KeyEvent release = AwtInputFixtures.key(canvas,
                                                      KeyEvent.KEY_RELEASED,
                                                      KeyEvent.VK_SPACE,
                                                      KeyEvent.KEY_LOCATION_STANDARD);
        final int[] pressed = new int[1];
        final Runnable round = () -> pressed[0] = play(keys, press, release, inbox, state);

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(EVENTS, pressed[0]);
    }

    /**
     * Sends key presses, repeats and releases, each followed by a delivery and a step.
     *
     * @param keys The key listener.
     * @param press The press event.
     * @param release The release event.
     * @param inbox The inbox.
     * @param state The state.
     * @return The number of steps that saw a press of the jump action.
     */
    private static int play(KeyListener keys, KeyEvent press, KeyEvent release, Inbox inbox, InputState state)
    {
        int pressed = 0;
        for (int i = 0; i < EVENTS; i++)
        {
            keys.keyPressed(press);
            keys.keyPressed(press);
            keys.keyReleased(release);
            inbox.deliverAll();
            state.advance();
            pressed += state.wasPressed(JUMP) ? 1 : 0;
        }
        return pressed;
    }
}
