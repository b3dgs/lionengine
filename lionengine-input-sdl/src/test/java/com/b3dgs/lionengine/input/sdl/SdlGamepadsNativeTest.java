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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.sdl.SDLInit;

import com.sun.management.ThreadMXBean;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformEvent;

/**
 * Test {@link SdlGamepads} on the real SDL3 natives of LWJGL with virtual gamepads, no hardware needed: plugged in and
 * out, buttons and axes seen by the steps, the lowest free slot and the waiting gamepads, focus loss, one adapter per
 * process, close (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0121). Run by the normal build on every desktop system
 * LWJGL ships its natives for; skipped where it ships none, Linux x86 (ADR-0395).
 */
final class SdlGamepadsNativeTest
{
    /** Tolerance of an axis value read from 16-bit SDL values. */
    private static final double EPSILON = 1E-3;
    /** Name of the virtual gamepads. */
    private static final String NAME = "LionEngine virtual gamepad";
    /** Press, axis and release cycles of one allocation round. */
    private static final int CYCLES = 200;
    /** Largest number of allocation rounds, the first ones warming up the code. */
    private static final int ROUNDS = 20;
    /** Bytes tolerated for one allocation round: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Tells whether the value of an action is near an expected one.
     *
     * @param rig The rig.
     * @param expected The expected value.
     * @return {@code true} if near.
     */
    private static boolean isMove(GamepadRig rig, double expected)
    {
        return Math.abs(rig.getState().getValue(GamepadRig.MOVE) - expected) < EPSILON;
    }

    /**
     * Returns the gamepad thread once it is the only one alive: the thread of an adapter refused by an earlier test
     * ends just after the refusal, and its allocation counter reads {@code -1} once it ended.
     *
     * @param rig The rig.
     * @return The thread.
     * @throws AssertionError If no gamepad thread or several run.
     */
    private static Thread findGamepadThread(GamepadRig rig)
    {
        final Thread[] found = new Thread[1];
        assertTrue(rig.await(() ->
        {
            int alive = 0;
            for (final Thread thread : Thread.getAllStackTraces().keySet())
            {
                if (SdlGamepads.THREAD_NAME.equals(thread.getName()) && thread.isAlive())
                {
                    found[0] = thread;
                    alive++;
                }
            }
            return alive == 1;
        }), "One gamepad thread");
        return found[0];
    }

    /**
     * Presses and releases a button and moves a stick, waiting for each change to reach the state.
     *
     * @param rig The rig.
     * @param pad The gamepad.
     */
    private static void cycles(GamepadRig rig, VirtualGamepad pad)
    {
        for (int i = 0; i < CYCLES; i++)
        {
            pad.press(GamepadButton.A);
            while (!rig.getState().isDown(GamepadRig.JUMP))
            {
                rig.frame();
            }
            pad.axis(GamepadAxis.LEFT_X, i % 2 == 0 ? 1.0 : -1.0);
            pad.release(GamepadButton.A);
            while (rig.getState().isDown(GamepadRig.JUMP))
            {
                rig.frame();
            }
        }
    }

    /**
     * Skips the test on a system LWJGL ships no natives for (ADR-0395).
     */
    @BeforeEach
    void natives()
    {
        LwjglNatives.assume();
    }

    /**
     * A virtual gamepad has motors: the slot rumbles them as asked, SDL stops them at the end of the duration, and a
     * focus loss and the detachment stop them (REQ-IN-007, ADR-0202).
     */
    @Test
    void testRumble()
    {
        final GamepadRig rig = new GamepadRig();
        try (SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox(), 1);
             VirtualGamepad pad = new VirtualGamepad(NAME))
        {
            rig.attach(gamepads);
            final InputDevice slot = gamepads.getGamepad(0);
            assertTrue(rig.await(slot::canRumble));

            slot.rumble(1.0, 0.5, 0.2);
            assertTrue(rig.await(() -> pad.getLow() == SdlSlot.FULL && pad.getHigh() == 32_768));
            assertTrue(rig.await(() -> pad.getLow() == 0 && pad.getHigh() == 0), "Stopped at the end of the duration");

            slot.rumble(0.5, 0.0, InputDevice.MAX_RUMBLE_SECONDS);
            assertTrue(rig.await(() -> pad.getLow() == 32_768));
            rig.getPlatform().post(PlatformEvent.Kind.FOCUS_LOST);
            assertTrue(rig.await(() -> pad.getLow() == 0), "Stopped on focus loss");
            rig.getPlatform().post(PlatformEvent.Kind.FOCUS_GAINED);

            slot.rumble(0.0, 1.0, InputDevice.MAX_RUMBLE_SECONDS);
            assertTrue(rig.await(() -> pad.getHigh() == SdlSlot.FULL));
            slot.detach();
            assertTrue(rig.await(() -> pad.getHigh() == 0), "Stopped at the detachment");
        }
    }

    /**
     * A virtual gamepad plugged in takes slot 1; its buttons, stick and trigger reach the state; unplugging it
     * releases what it held; closing the adapter quits SDL.
     */
    @Test
    void testVirtualGamepad()
    {
        final GamepadRig rig = new GamepadRig();
        final SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox());
        assertEquals(SdlGamepads.DEFAULT_SLOTS, gamepads.getGamepadCount());
        assertNotEquals(0, SDLInit.SDL_WasInit(SDLInit.SDL_INIT_GAMEPAD));
        rig.attach(gamepads);
        try (VirtualGamepad pad = new VirtualGamepad(NAME))
        {
            assertTrue(rig.await(() -> rig.getConnected(1) == 1));
            assertTrue(gamepads.getGamepad(0).isConnected());

            pad.press(GamepadButton.A);
            assertTrue(rig.await(() -> rig.getState().isDown(GamepadRig.JUMP)));
            pad.release(GamepadButton.A);
            assertTrue(rig.await(() -> rig.getReleased() == 1));
            assertEquals(1, rig.getPressed());

            pad.axis(GamepadAxis.LEFT_X, -1.0);
            assertTrue(rig.await(() -> isMove(rig, -1.0)));
            pad.axis(GamepadAxis.LEFT_X, 0.5);
            assertTrue(rig.await(() -> isMove(rig, 0.5)));
            pad.axis(GamepadAxis.RIGHT_TRIGGER, 1.0);
            assertTrue(rig.await(() -> rig.getState().getValue(GamepadRig.THROTTLE) > 1.0 - EPSILON));

            pad.press(GamepadButton.A);
            assertTrue(rig.await(() -> rig.getPressed() == 2));
        }
        assertTrue(rig.await(() -> rig.getDisconnected(1) == 1));
        assertEquals(2, rig.getReleased());
        assertEquals(0.0, rig.getState().getValue(GamepadRig.MOVE));
        assertEquals(0.0, rig.getState().getValue(GamepadRig.THROTTLE));

        gamepads.close();
        assertEquals(0, SDLInit.SDL_WasInit(SDLInit.SDL_INIT_GAMEPAD));
        assertEquals(0L, gamepads.getDroppedCount());
    }

    /**
     * Gamepads take the lowest free slot; beyond the slots they wait and take the next slot freed.
     */
    @Test
    void testSlotsAndWaiting()
    {
        final GamepadRig rig = new GamepadRig();
        try (SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox(), 2))
        {
            rig.attach(gamepads);
            final VirtualGamepad first = new VirtualGamepad(NAME);
            assertTrue(rig.await(() -> rig.getConnected(1) == 1));
            final VirtualGamepad second = new VirtualGamepad(NAME);
            assertTrue(rig.await(() -> rig.getConnected(2) == 1));
            final VirtualGamepad third = new VirtualGamepad(NAME);

            first.close();
            assertTrue(rig.await(() -> rig.getConnected(1) == 2));
            assertEquals(1, rig.getDisconnected(1));
            third.press(GamepadButton.A);
            assertTrue(rig.await(() -> rig.getPressed() == 1));

            second.close();
            assertTrue(rig.await(() -> rig.getDisconnected(2) == 1));
            final VirtualGamepad fourth = new VirtualGamepad(NAME);
            assertTrue(rig.await(() -> rig.getConnected(2) == 2));
            fourth.close();
            third.close();
            assertTrue(rig.await(() -> rig.getDisconnected(1) == 2 && rig.getDisconnected(2) == 2));
        }
    }

    /**
     * Focus loss told by the platform releases the buttons held on a real gamepad.
     */
    @Test
    void testFocusLost()
    {
        final GamepadRig rig = new GamepadRig();
        try (SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox(), 1);
             VirtualGamepad pad = new VirtualGamepad(NAME))
        {
            rig.attach(gamepads);
            assertTrue(rig.await(() -> gamepads.getGamepad(0).isConnected()));
            pad.press(GamepadButton.A);
            pad.axis(GamepadAxis.LEFT_X, 1.0);
            assertTrue(rig.await(() -> rig.getState().isDown(GamepadRig.JUMP) && isMove(rig, 1.0)));

            rig.getPlatform().post(PlatformEvent.Kind.FOCUS_LOST);
            assertTrue(rig.await(() -> rig.getReleased() == 1));
            assertTrue(isMove(rig, 0.0));
            rig.getPlatform().post(PlatformEvent.Kind.FOCUS_GAINED);
            assertTrue(rig.await(() ->
            {
                pad.release(GamepadButton.A);
                pad.press(GamepadButton.A);
                return rig.getPressed() == 2;
            }));
        }
    }

    /**
     * One adapter at a time: a second one is refused while the first is open, accepted once it is closed.
     */
    @Test
    void testOneAdapter()
    {
        final GamepadRig rig = new GamepadRig();
        final Platform platform = rig.getPlatform();
        final Inbox inbox = rig.getInbox();
        try (SdlGamepads gamepads = new SdlGamepads(platform, inbox, 1))
        {
            final IllegalStateException thrown = assertThrows(IllegalStateException.class,
                                                              () -> new SdlGamepads(platform, inbox, 1));
            assertEquals("Gamepads unavailable: SDL gamepads already initialized in this process",
                         thrown.getMessage());
            assertFalse(gamepads.getGamepad(0).isConnected());
        }
        try (SdlGamepads gamepads = new SdlGamepads(platform, inbox, InputState.DEVICES - 1))
        {
            assertEquals(SdlGamepads.MAX_SLOTS, gamepads.getGamepadCount());
        }
    }

    /**
     * Once warmed up, the gamepad thread allocates nothing per event: the wait for an SDL event, its reading, the
     * mapping and the posting to the slot (ADR-0030). The test JVM of the module runs without escape analysis, so an
     * object that only the C2 compiler would remove fails every run, not only the runs where it is not removed: the
     * {@code MemorySegment} that the LWJGL bindings create per call on a JDK 25 runtime measured 80,000 bytes per round
     * (ADR-0206). On a Java 21 runtime, and on a later one with the option of the test JVM that keeps them
     * ({@code -Djdk.util.jar.version=21}), the bindings are JNI calls, which allocate nothing (ADR-0393).
     */
    @Test
    void testNoAllocationOnGamepadThread()
    {
        final GamepadRig rig = new GamepadRig();
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        try (SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox(), 1);
             VirtualGamepad pad = new VirtualGamepad(NAME))
        {
            rig.attach(gamepads);
            assertTrue(rig.await(() -> gamepads.getGamepad(0).isConnected()));
            final Thread thread = findGamepadThread(rig);
            final long id = thread.threadId();
            long allocated = Long.MAX_VALUE;
            for (int round = 0; round < ROUNDS && allocated >= ALLOCATION_TOLERANCE; round++)
            {
                final long before = bean.getThreadAllocatedBytes(id);
                cycles(rig, pad);
                allocated = bean.getThreadAllocatedBytes(id) - before;
            }
            final long measured = allocated;
            assertTrue(thread.isAlive(), "Gamepad thread measured to the end");
            assertTrue(measured >= 0L && measured < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + measured);
        }
    }
}
