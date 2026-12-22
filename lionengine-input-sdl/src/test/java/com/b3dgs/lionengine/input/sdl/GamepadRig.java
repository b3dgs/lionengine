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

import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * A headless platform running a game loop on a controllable clock, whose update step advances one input state and
 * counts what it sees: the test runs frames on its thread until the gamepad thread's events show.
 */
final class GamepadRig
{
    /** Jump, on button A. */
    static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Horizontal move, on the left stick, without dead zone. */
    static final Action MOVE = new Action(1, "move", ActionKind.ANALOG);
    /** Throttle, on the right trigger, without dead zone. */
    static final Action THROTTLE = new Action(2, "throttle", ActionKind.ANALOG);
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Steps per second. */
    private static final long RATE = 60L;
    /** Nanoseconds per second. */
    private static final long NANOS = 1_000_000_000L;
    /** Longest wait for a condition, in milliseconds. */
    private static final long TIMEOUT_MILLIS = 10_000L;
    /** Log sink writing nothing. */
    private static final LogSink SINK = (level, message, error) ->
    {
        // Nothing to write.
    };

    /** Clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** Input state advanced by the steps. */
    private final InputState state;
    /** Platform. */
    private final HeadlessPlatform platform;
    /** Game loop. */
    private final GameLoop loop;
    /** Steps that saw each device connected. */
    private final int[] connected = new int[InputState.DEVICES];
    /** Steps that saw each device disconnected. */
    private final int[] disconnected = new int[InputState.DEVICES];
    /** Steps that saw a press of {@link #JUMP}. */
    private int pressed;
    /** Steps that saw a release of {@link #JUMP}. */
    private int released;

    /**
     * Creates the rig and starts the platform.
     */
    GamepadRig()
    {
        state = new InputState(new BindingsBuilder().bind(JUMP, GamepadButton.A)
                                                     .bindAxis(MOVE, GamepadAxis.LEFT_X, 1, 0.0)
                                                     .bindAxis(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0)
                                                     .build());
        platform = new HeadlessPlatform(WIDTH,
                                        HEIGHT,
                                        new DisplayRequest(ScreenMode.WINDOWED,
                                                           null,
                                                           null,
                                                           ScalingPolicy.FIT,
                                                           Collections.emptyList()),
                                        SINK);
        loop = new GameLoop(LoopConfig.DEFAULT, clock, new Log(SINK), step -> update(), (alpha, delta) ->
        {
            // No rendering.
        });
        platform.start(loop, loop.getInbox());
    }

    /**
     * Advances the state and counts its edges.
     */
    private void update()
    {
        state.advance();
        pressed += state.wasPressed(JUMP) ? 1 : 0;
        released += state.wasReleased(JUMP) ? 1 : 0;
        for (int i = 0; i < InputState.DEVICES; i++)
        {
            connected[i] += state.wasConnected(i) ? 1 : 0;
            disconnected[i] += state.wasDisconnected(i) ? 1 : 0;
        }
    }

    /**
     * Returns the platform.
     *
     * @return The platform.
     */
    HeadlessPlatform getPlatform()
    {
        return platform;
    }

    /**
     * Returns the inbox of the loop.
     *
     * @return The inbox.
     */
    Inbox getInbox()
    {
        return loop.getInbox();
    }

    /**
     * Returns the input state.
     *
     * @return The state.
     */
    InputState getState()
    {
        return state;
    }

    /**
     * Attaches every slot to the state.
     *
     * @param gamepads The gamepads.
     */
    void attach(SdlGamepads gamepads)
    {
        for (int slot = 0; slot < gamepads.getGamepadCount(); slot++)
        {
            gamepads.getGamepad(slot).attach(state);
        }
    }

    /**
     * Runs one frame of one step.
     */
    void frame()
    {
        clock.advance(NANOS / RATE);
        platform.iterate();
    }

    /**
     * Runs frames until a condition holds, letting the gamepad thread work between them.
     *
     * @param condition The condition, checked after each frame.
     * @return {@code true} if it held in time.
     */
    boolean await(BooleanSupplier condition)
    {
        final long start = System.nanoTime();
        final long timeout = TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MILLIS);
        boolean holds = false;
        while (!holds && System.nanoTime() - start < timeout)
        {
            frame();
            holds = condition.getAsBoolean();
            if (!holds)
            {
                Thread.onSpinWait();
                Thread.yield();
            }
        }
        return holds;
    }

    /**
     * Returns the number of steps that saw a device connected.
     *
     * @param index The device index.
     * @return The number of steps.
     */
    int getConnected(int index)
    {
        return connected[index];
    }

    /**
     * Returns the number of steps that saw a device disconnected.
     *
     * @param index The device index.
     * @return The number of steps.
     */
    int getDisconnected(int index)
    {
        return disconnected[index];
    }

    /**
     * Returns the number of steps that saw a press of {@link #JUMP}.
     *
     * @return The number of steps.
     */
    int getPressed()
    {
        return pressed;
    }

    /**
     * Returns the number of steps that saw a release of {@link #JUMP}.
     *
     * @return The number of steps.
     */
    int getReleased()
    {
        return released;
    }
}
