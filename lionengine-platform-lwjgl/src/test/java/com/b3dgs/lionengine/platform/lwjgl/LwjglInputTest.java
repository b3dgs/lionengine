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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.TextEntry;

/**
 * Tests of the input hook of the LWJGL platform over a fake GLFW, without natives nor display (ADR-0129, REQ-IN-002):
 * the keys without their repeats, the mouse buttons, the cursor in device pixels at a scale of 2, its exit, the focus,
 * the order of the listeners and the thread of the calls.
 */
final class LwjglInputTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;

    /** Fake GLFW. */
    private final FakeGlfw glfw = new FakeGlfw();
    /** Inbox of the platform. */
    private final InboxSpy inbox = new InboxSpy();

    /**
     * Creates a platform over the fake, its frames run by the test.
     *
     * @return The platform, not started.
     */
    private LwjglPlatform create()
    {
        return new LwjglPlatform(WIDTH, HEIGHT, LwjglFixtures.WINDOWED, LwjglFixtures.SINK, glfw, true);
    }

    /**
     * Starts a platform.
     *
     * @param platform The platform.
     * @return The receiver of its window events.
     */
    private Glfw.Receiver start(LwjglPlatform platform)
    {
        platform.start(new ManualLoopDriver(), inbox);
        return platform.getReceiver();
    }

    /**
     * A listener is required.
     */
    @Test
    void testArguments()
    {
        final LwjglPlatform platform = create();
        assertThrows(IllegalArgumentException.class, () -> platform.addInputListener(null));
    }

    /**
     * Keys and mouse buttons reach every listener in the order they were added, the key repeats and the keys without
     * a token excepted, during the poll of the window events on the loop thread.
     */
    @Test
    void testKeysAndButtons()
    {
        final LwjglPlatform platform = create();
        final List<String> calls = new ArrayList<>();
        platform.addInputListener(new Recorder("first", calls));
        platform.addInputListener(new Recorder("second", calls));
        final Glfw.Receiver receiver = start(platform);
        final Thread[] thread = new Thread[1];
        glfw.setOnPoll(() ->
        {
            thread[0] = Thread.currentThread();
            receiver.onKey(GLFW.GLFW_KEY_SPACE, GLFW.GLFW_PRESS);
            receiver.onKey(GLFW.GLFW_KEY_SPACE, GLFW.GLFW_REPEAT);
            receiver.onKey(GLFW.GLFW_KEY_UNKNOWN, GLFW.GLFW_PRESS);
            receiver.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_PRESS);
            receiver.onMouseButton(GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_RELEASE);
            receiver.onKey(GLFW.GLFW_KEY_SPACE, GLFW.GLFW_RELEASE);
        });
        platform.iterate();

        assertSame(Thread.currentThread(), thread[0]);
        assertEquals(List.of("first key 32 true",
                             "second key 32 true",
                             "first repeat 32",
                             "second repeat 32",
                             "first button 1 true",
                             "second button 1 true",
                             "first button 1 false",
                             "second button 1 false",
                             "first key 32 false",
                             "second key 32 false"),
                     calls);
        platform.close();
    }

    /**
     * A press of the backspace key and each repeat erase, after the key; its release does not.
     */
    @Test
    void testErase()
    {
        final LwjglPlatform platform = create();
        final List<String> calls = new ArrayList<>();
        platform.addInputListener(new Recorder("first", calls));
        final Glfw.Receiver receiver = start(platform);
        receiver.onKey(GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_PRESS);
        receiver.onKey(GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_REPEAT);
        receiver.onKey(GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_RELEASE);

        assertEquals(List.of("first key 259 true",
                             "first erase",
                             "first repeat 259",
                             "first erase",
                             "first key 259 false"),
                     calls);
        platform.close();
    }

    /**
     * The composition is followed from the start of the text entry to its stop, which empties it; the caret follows the
     * presentation, in the units of the window.
     */
    @Test
    void testTextEntry()
    {
        glfw.setScale(2);
        final LwjglPlatform platform = create();
        final TextEntry entry = platform.getCapability(TextEntry.class);
        final List<String> calls = new ArrayList<>();
        platform.addInputListener(new Recorder("first", calls));
        final Glfw.Receiver receiver = start(platform);
        platform.iterate();
        assertFalse(glfw.isPreeditFollowed());
        assertNull(glfw.takePreeditCaret());

        entry.setCaret(10.0, 20.0, 8.0);
        entry.start();
        platform.iterate();
        assertTrue(glfw.isPreeditFollowed());
        assertArrayEquals(new int[]
        {
            5, 10, 4
        }, glfw.takePreeditCaret());
        platform.iterate();
        assertNull(glfw.takePreeditCaret());

        receiver.onPreedit("ka", 1);
        entry.stop();
        platform.iterate();
        assertFalse(glfw.isPreeditFollowed());
        assertEquals(List.of("first composition ka 1", "first composition  0"), calls);
        platform.close();
    }

    /**
     * Typed characters reach every listener in order, as Unicode code points, repeats included, during the poll.
     */
    @Test
    void testCharacters()
    {
        final LwjglPlatform platform = create();
        final List<String> calls = new ArrayList<>();
        platform.addInputListener(new Recorder("first", calls));
        platform.addInputListener(new Recorder("second", calls));
        final Glfw.Receiver receiver = start(platform);
        glfw.setOnPoll(() ->
        {
            receiver.onCharacter('a');
            receiver.onCharacter('a');
            receiver.onCharacter(0x1F600);
        });
        platform.iterate();

        assertEquals(List.of("first char 97",
                             "second char 97",
                             "first char 97",
                             "second char 97",
                             "first char 128512",
                             "second char 128512"),
                     calls);
        platform.close();
    }

    /**
     * Cursor positions in screen coordinates reach the listeners in device pixels, here at a scale of 2; the entry is
     * given by its position only, the exit as such.
     */
    @Test
    void testCursorAtScale()
    {
        glfw.setScale(2);
        final LwjglPlatform platform = create();
        final List<String> calls = new ArrayList<>();
        platform.addInputListener(new Recorder("mouse", calls));
        final Glfw.Receiver receiver = start(platform);

        receiver.onCursorEnter(true);
        receiver.onCursorPosition(10.25, 20.0);
        receiver.onCursorPosition(-3.0, 500.0);
        receiver.onCursorEnter(false);

        assertEquals(List.of("mouse cursor 20.5 40.0", "mouse cursor -6.0 1000.0", "mouse exit"), calls);
        platform.close();
    }

    /**
     * The pointer captured is applied at the next frame ({@code GLFW_CURSOR_DISABLED}); its motion is the difference
     * of the cursor positions in device pixels, the first one after the change only starting it; released, the cursor
     * takes the visibility the game asked for meanwhile (REQ-PLATFORM-004, ADR-0306).
     */
    @Test
    void testPointerCapture()
    {
        glfw.setScale(2);
        final LwjglPlatform platform = create();
        final PointerCapture capture = platform.getCapability(PointerCapture.class);
        final SystemCursor cursor = platform.getCapability(SystemCursor.class);
        final Glfw.Receiver receiver = start(platform);
        capture.setCaptured(true);
        assertFalse(glfw.isCursorCaptured());
        platform.iterate();
        assertTrue(glfw.isCursorCaptured());

        receiver.onCursorPosition(100.0, 100.0);
        receiver.onCursorPosition(103.0, 99.0);
        receiver.onCursorPosition(110.0, 104.0);
        cursor.setVisible(false);
        platform.iterate();

        assertTrue(glfw.isCursorCaptured());
        assertEquals(20.0, capture.takeMotionX(), 1.0e-9);
        assertEquals(8.0, capture.takeMotionY(), 1.0e-9);

        capture.setCaptured(false);
        platform.iterate();
        receiver.onCursorPosition(0.0, 0.0);

        assertFalse(glfw.isCursorCaptured());
        assertFalse(glfw.isCursorVisible());
        assertEquals(0.0, capture.takeMotionX(), 1.0e-9);
        platform.close();
    }

    /**
     * The focus reaches the listeners at once and is posted as a platform event too.
     */
    @Test
    void testFocus()
    {
        final LwjglPlatform platform = create();
        final List<String> calls = new ArrayList<>();
        platform.addInputListener(new Recorder("focus", calls));
        final Glfw.Receiver receiver = start(platform);
        final int posted = inbox.getPosted().size();

        receiver.onFocus(false);
        receiver.onFocus(true);

        assertEquals(List.of("focus focus false", "focus focus true"), calls);
        final List<PlatformEvent.Kind> kinds = new ArrayList<>();
        for (final InboxEvent event : inbox.getPosted().subList(posted, inbox.getPosted().size()))
        {
            kinds.add(((PlatformEvent) event).getKind());
        }
        assertEquals(List.of(PlatformEvent.Kind.FOCUS_LOST, PlatformEvent.Kind.FOCUS_GAINED), kinds);
        platform.close();
    }

    /**
     * Scrolls reach the listeners as GLFW reports them, in notches whatever the scale of the window, during the poll;
     * a listener that reads no wheel ignores them (ADR-0351).
     */
    @Test
    void testScroll()
    {
        glfw.setScale(2);
        final LwjglPlatform platform = create();
        final List<String> calls = new ArrayList<>();
        platform.addInputListener(new Recorder("plain", calls));
        platform.addInputListener(new Recorder("wheel", calls)
        {
            @Override
            public void onScroll(double xOffset, double yOffset)
            {
                calls.add("wheel scroll " + xOffset + ' ' + yOffset);
            }
        });
        final Glfw.Receiver receiver = start(platform);
        glfw.setOnPoll(() ->
        {
            receiver.onScroll(0.0, 1.0);
            receiver.onScroll(0.5, -0.25);
        });
        platform.iterate();

        assertEquals(List.of("wheel scroll 0.0 1.0", "wheel scroll 0.5 -0.25"), calls);
        platform.close();
    }

    /**
     * A listener added during a call receives the next events, not the current one; one added after the start
     * receives the events too.
     */
    @Test
    void testAddDuringCall()
    {
        final LwjglPlatform platform = create();
        final List<String> calls = new ArrayList<>();
        final Recorder late = new Recorder("late", calls);
        platform.addInputListener(new Recorder("first", calls)
        {
            @Override
            public void onKey(int key, boolean pressed)
            {
                super.onKey(key, pressed);
                if (pressed)
                {
                    platform.addInputListener(late);
                }
            }
        });
        final Glfw.Receiver receiver = start(platform);

        receiver.onKey(GLFW.GLFW_KEY_A, GLFW.GLFW_PRESS);
        receiver.onKey(GLFW.GLFW_KEY_A, GLFW.GLFW_RELEASE);

        assertEquals(List.of("first key 65 true", "first key 65 false", "late key 65 false"), calls);
        platform.close();
    }

    /**
     * A listener removed receives no more event; removing an unknown one has no effect (ADR-0459).
     */
    @Test
    void testRemove()
    {
        final LwjglPlatform platform = create();
        final List<String> calls = new ArrayList<>();
        final Recorder removed = new Recorder("removed", calls);
        platform.addInputListener(removed);
        platform.addInputListener(new Recorder("kept", calls));
        final Glfw.Receiver receiver = start(platform);
        receiver.onKey(GLFW.GLFW_KEY_A, GLFW.GLFW_PRESS);

        platform.removeInputListener(removed);
        platform.removeInputListener(removed);
        platform.removeInputListener(null);
        receiver.onKey(GLFW.GLFW_KEY_A, GLFW.GLFW_RELEASE);

        assertEquals(List.of("removed key 65 true", "kept key 65 true", "kept key 65 false"), calls);
        platform.close();
    }

    /**
     * Listener recording its calls as text.
     */
    static class Recorder implements LwjglInputListener
    {
        /** Name of the listener, at the head of each call. */
        private final String name;
        /** Calls of every listener. */
        private final List<String> calls;

        /**
         * Creates the listener.
         *
         * @param name The name of the listener.
         * @param calls The calls of every listener.
         */
        Recorder(String name, List<String> calls)
        {
            this.name = name;
            this.calls = calls;
        }

        @Override
        public void onKey(int key, boolean pressed)
        {
            calls.add(name + " key " + key + ' ' + pressed);
        }

        @Override
        public void onKeyRepeated(int key)
        {
            calls.add(name + " repeat " + key);
        }

        @Override
        public void onCharacter(int codePoint)
        {
            calls.add(name + " char " + codePoint);
        }

        @Override
        public void onErase()
        {
            calls.add(name + " erase");
        }

        @Override
        public void onComposition(String text, int caret)
        {
            calls.add(name + " composition " + text + ' ' + caret);
        }

        @Override
        public void onMouseButton(int button, boolean pressed)
        {
            calls.add(name + " button " + button + ' ' + pressed);
        }

        @Override
        public void onCursorMoved(double x, double y)
        {
            calls.add(name + " cursor " + x + ' ' + y);
        }

        @Override
        public void onCursorExited()
        {
            calls.add(name + " exit");
        }

        @Override
        public void onFocusChanged(boolean focused)
        {
            calls.add(name + " focus " + focused);
        }
    }
}
