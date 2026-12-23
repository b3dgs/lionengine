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
package com.b3dgs.lionengine.input.sdl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.lwjgl.sdl.SDLGamepad;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformEvent;

/**
 * Test {@link SdlGamepads} on SDL calls without natives: arguments, the gamepad thread, events from that thread seen
 * by the steps, focus loss told by the platform, initialization failures and close (REQ-IN-002, REQ-IN-005, ADR-0121).
 */
final class SdlGamepadsTest
{
    /** SDL south button. */
    private static final int SOUTH = SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH;

    /** SDL calls. */
    private final FakeSdl sdl = new FakeSdl();

    /**
     * Arguments are checked before the thread starts.
     */
    @Test
    void testArguments()
    {
        final GamepadRig rig = new GamepadRig();
        final Platform platform = rig.getPlatform();
        final Inbox inbox = rig.getInbox();

        assertThrows(IllegalArgumentException.class, () -> new SdlGamepads(null, inbox, 1, sdl));
        assertThrows(IllegalArgumentException.class, () -> new SdlGamepads(platform, null, 1, sdl));
        assertThrows(IllegalArgumentException.class, () -> new SdlGamepads(platform, inbox, 0, sdl));
        assertThrows(IllegalArgumentException.class,
                     () -> new SdlGamepads(platform, inbox, SdlGamepads.MAX_SLOTS + 1, sdl));
        assertTrue(sdl.getCalls().isEmpty());
        assertEquals(15, SdlGamepads.MAX_SLOTS);
    }

    /**
     * The slots have the indices {@code 1} to {@code n}, start disconnected, and SDL is initialized on the gamepad
     * thread, a daemon thread; close disconnects, closes and quits, once.
     */
    @Test
    void testSlotsAndClose()
    {
        final GamepadRig rig = new GamepadRig();
        final SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox(), SdlGamepads.MAX_SLOTS, sdl);
        rig.attach(gamepads);

        assertEquals(SdlGamepads.THREAD_NAME, sdl.getThread());
        assertEquals(SdlGamepads.MAX_SLOTS, gamepads.getGamepadCount());
        for (int i = 0; i < SdlGamepads.MAX_SLOTS; i++)
        {
            final InputDevice slot = gamepads.getGamepad(i);
            assertEquals(i + 1, slot.getIndex());
            assertFalse(slot.isConnected());
        }
        assertThrows(IllegalArgumentException.class, () -> gamepads.getGamepad(-1));
        assertThrows(IllegalArgumentException.class, () -> gamepads.getGamepad(SdlGamepads.MAX_SLOTS));

        sdl.send(SdlEvent.ADDED, 3, 0, 0);
        assertTrue(rig.await(() -> rig.getConnected(1) == 1));
        sdl.send(SdlEvent.BUTTON, 3, SOUTH, 1);
        assertTrue(rig.await(() -> rig.getPressed() == 1));

        gamepads.close();
        gamepads.close();
        assertTrue(rig.await(() -> rig.getDisconnected(1) == 1));
        assertEquals(1, rig.getReleased());
        assertEquals(List.of("init", "open 3", "close 1003", "quit"), sdl.getCalls());
        assertEquals(0L, gamepads.getDroppedCount());
    }

    /**
     * The gamepad thread gives SDL the rumble the runtime thread asks, and closing the gamepad stops it.
     */
    @Test
    void testRumble()
    {
        final GamepadRig rig = new GamepadRig();
        final SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox(), 1, sdl);
        rig.attach(gamepads);
        final InputDevice slot = gamepads.getGamepad(0);
        sdl.send(SdlEvent.ADDED, 3, 0, 0);
        assertTrue(rig.await(slot::canRumble));

        slot.rumble(1.0, 0.0, 0.5);
        assertTrue(rig.await(() -> sdl.getRumble(3)[0] == SdlSlot.FULL));
        assertEquals(500, sdl.getRumble(3)[2]);

        gamepads.close();
        assertEquals(0, sdl.getRumble(3)[0]);
        assertTrue(rig.await(() -> !slot.canRumble()));
    }

    /**
     * Every press and release sent by SDL between two steps is seen: a tap within one step gives both edges.
     */
    @Test
    void testTaps()
    {
        final GamepadRig rig = new GamepadRig();
        try (SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox(), 2, sdl))
        {
            rig.attach(gamepads);
            sdl.send(SdlEvent.ADDED, 1, 0, 0);
            sdl.send(SdlEvent.ADDED, 2, 0, 0);
            assertTrue(rig.await(() -> rig.getConnected(2) == 1));
            for (int i = 0; i < 3; i++)
            {
                sdl.send(SdlEvent.BUTTON, 2, SOUTH, 1);
                sdl.send(SdlEvent.BUTTON, 2, SOUTH, 0);
                while (!sdl.isEmpty())
                {
                    Thread.onSpinWait();
                }
                final int count = i + 1;
                assertTrue(rig.await(() -> rig.getReleased() == count));
                assertEquals(count, rig.getPressed());
            }
            assertEquals(1, rig.getConnected(1));
        }
    }

    /**
     * Focus loss told by the platform releases what the slots hold at a next step; buttons are dropped until the focus
     * comes back.
     */
    @Test
    void testFocusLost()
    {
        final GamepadRig rig = new GamepadRig();
        try (SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox(), 1, sdl))
        {
            rig.attach(gamepads);
            sdl.send(SdlEvent.ADDED, 9, 0, 0);
            sdl.send(SdlEvent.BUTTON, 9, SOUTH, 1);
            assertTrue(rig.await(() -> rig.getState().isDown(GamepadRig.JUMP)));

            rig.getPlatform().post(PlatformEvent.Kind.FOCUS_LOST);
            assertTrue(rig.await(() -> rig.getReleased() == 1));
            sdl.send(SdlEvent.BUTTON, 9, SOUTH, 0);
            sdl.send(SdlEvent.BUTTON, 9, SOUTH, 1);
            assertTrue(rig.await(sdl::isEmpty));
            rig.frame();
            assertEquals(1, rig.getPressed());
            assertFalse(rig.getState().isDown(GamepadRig.JUMP));

            rig.getPlatform().post(PlatformEvent.Kind.FOCUS_GAINED);
            assertTrue(rig.await(() ->
            {
                sdl.send(SdlEvent.BUTTON, 9, SOUTH, 0);
                sdl.send(SdlEvent.BUTTON, 9, SOUTH, 1);
                return rig.getPressed() == 2;
            }));
        }
    }

    /**
     * A focus lost and gained back before the gamepad thread sees it still releases what the slots hold, and the
     * buttons are taken again.
     */
    @Test
    void testFocusLostAndGained()
    {
        final InboxSpy inbox = new InboxSpy();
        final GamepadSlots slots = new GamepadSlots(sdl, inbox, 1, 1);
        final SdlLoop loop = new SdlLoop(sdl, slots);
        slots.added(1);
        slots.button(1, SOUTH, true);
        final int posted = inbox.getPendingCount();

        loop.onFocusChanged(false);
        loop.onFocusChanged(true);
        loop.applyFocus();
        loop.applyFocus();
        slots.button(1, SDLGamepad.SDL_GAMEPAD_BUTTON_EAST, true);

        assertEquals(posted + 2, inbox.getPendingCount());
    }

    /**
     * A failure of SDL, or natives missing, makes the constructor fail with the cause; the thread ends.
     */
    @Test
    void testInitFailure()
    {
        final GamepadRig rig = new GamepadRig();
        final Platform platform = rig.getPlatform();
        final Inbox inbox = rig.getInbox();
        final IllegalStateException failure = new IllegalStateException("No SDL");
        sdl.fail(failure);

        final IllegalStateException thrown = assertThrows(IllegalStateException.class,
                                                          () -> new SdlGamepads(platform, inbox, 1, sdl));
        assertEquals("Gamepads unavailable: No SDL", thrown.getMessage());
        assertSame(failure, thrown.getCause());

        final FakeSdl missing = new FakeSdl();
        final UnsatisfiedLinkError linkage = new UnsatisfiedLinkError("libSDL3");
        missing.fail(linkage);
        final IllegalStateException natives = assertThrows(IllegalStateException.class,
                                                           () -> new SdlGamepads(platform, inbox, 1, missing));
        assertEquals("Gamepads unavailable: SDL natives not loaded: libSDL3", natives.getMessage());
        assertSame(linkage, natives.getCause().getCause());
        assertEquals(List.of("init"), missing.getCalls());
    }

    /**
     * Without SDL the factory gives no slot, logs the cause and never starts its thread; closing it does nothing. With
     * SDL it gives the default slots and logs nothing.
     */
    @Test
    void testOpenOrNone()
    {
        final List<Throwable> warnings = new ArrayList<>();
        final Log log = new Log((level, message, error) -> warnings.add(error));
        final List<FocusListener> listeners = new ArrayList<>();
        final Platform platform = platform(listeners);
        final Inbox inbox = new InboxSpy();
        final IllegalStateException failure = new IllegalStateException("No SDL");
        sdl.fail(failure);

        final SdlGamepads none = SdlGamepads.openOrNone(platform, inbox, log, sdl);
        assertEquals(0, none.getGamepadCount());
        assertEquals(0L, none.getDroppedCount());
        assertThrows(IllegalArgumentException.class, () -> none.getGamepad(0));
        assertTrue(listeners.isEmpty());
        none.close();
        assertEquals(List.of("init"), sdl.getCalls());
        assertEquals(1, warnings.size());
        assertSame(failure, warnings.get(0).getCause());

        try (SdlGamepads gamepads = SdlGamepads.openOrNone(platform, inbox, log, new FakeSdl()))
        {
            assertEquals(SdlGamepads.DEFAULT_SLOTS, gamepads.getGamepadCount());
            assertEquals(1, warnings.size());
        }
        assertThrows(IllegalArgumentException.class, () -> SdlGamepads.openOrNone(platform, inbox, null));
        assertThrows(IllegalArgumentException.class, () -> SdlGamepads.openOrNone(null, inbox, log));
    }

    /**
     * Any other failure of the initialization makes the constructor fail too, instead of leaving gamepads that never
     * connect; no focus listener is added then.
     */
    @Test
    void testInitRuntimeFailure()
    {
        final List<FocusListener> listeners = new ArrayList<>();
        final Platform platform = platform(listeners);
        final Inbox inbox = new InboxSpy();
        final NullPointerException failure = new NullPointerException("Function pointer");
        sdl.fail(failure);

        final IllegalStateException thrown = assertThrows(IllegalStateException.class,
                                                          () -> new SdlGamepads(platform, inbox, 1, sdl));
        assertEquals("Gamepads unavailable: Function pointer", thrown.getMessage());
        assertSame(failure, thrown.getCause());
        assertEquals(List.of("init"), sdl.getCalls());
        assertTrue(listeners.isEmpty());
    }

    /**
     * The adapter adds one focus listener to the platform and closing removes it, so that a platform which outlives it
     * keeps nothing of it.
     */
    @Test
    void testCloseRemovesFocusListener()
    {
        final List<FocusListener> listeners = new ArrayList<>();
        final SdlGamepads gamepads = new SdlGamepads(platform(listeners), new InboxSpy(), 1, sdl);
        assertEquals(1, listeners.size());

        gamepads.close();
        assertTrue(listeners.isEmpty());
        gamepads.close();
        assertTrue(listeners.isEmpty());
    }

    /**
     * Creates a platform that only keeps its focus listeners.
     *
     * @param listeners The focus listeners added and not removed.
     * @return The platform.
     */
    private static Platform platform(List<FocusListener> listeners)
    {
        return (Platform) Proxy.newProxyInstance(Platform.class.getClassLoader(), new Class<?>[]
        {
            Platform.class
        }, (proxy, method, arguments) ->
        {
            switch (method.getName())
            {
                case "addFocusListener" -> listeners.add((FocusListener) arguments[0]);
                case "removeFocusListener" -> listeners.remove(arguments[0]);
                default -> throw new UnsupportedOperationException(method.getName());
            }
            return null;
        });
    }

    /**
     * An interrupted constructor stops the thread and fails; an interrupted close returns with the flag set, the thread
     * ending by itself.
     */
    @Test
    void testInterrupted()
    {
        final GamepadRig rig = new GamepadRig();
        final Platform platform = rig.getPlatform();
        final Inbox inbox = rig.getInbox();
        Thread.currentThread().interrupt();
        final IllegalStateException thrown = assertThrows(IllegalStateException.class,
                                                          () -> new SdlGamepads(platform, inbox, 1, sdl));
        assertTrue(Thread.interrupted());
        assertEquals("Interrupted while SDL initializes", thrown.getMessage());

        final SdlGamepads gamepads = new SdlGamepads(platform, inbox, 1, new FakeSdl());
        Thread.currentThread().interrupt();
        gamepads.close();
        assertTrue(Thread.interrupted());
    }
}
