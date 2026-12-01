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
package com.b3dgs.lionengine.examples.multiplayer;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The run of {@link NetworkInputExample}: the time, the steps of both sides, the local game driven by the device state
 * with the same {@link Driver}, and the comparison of the frames the client sent with those the server applied
 * (REQ-MP-009, ADR-0116).
 */
final class DrivingRun
{
    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / NetworkInputExample.STEPS_PER_SECOND);
    /** Duration of one step, in seconds. */
    private static final double STEP_SECONDS = 1.0 / NetworkInputExample.STEPS_PER_SECOND;
    /** Amplitude of the wave of the stick. */
    private static final double WAVE = 0.9;
    /** Pulsation of the wave of the stick, in radians per step: half a wave over the driving phase. */
    private static final double PULSATION = 0.01;
    /** Frames kept to compare, by tick: more than the frames in flight. */
    private static final int KEPT = 64;

    /** The driver of the local game. */
    private final Driver local = new Driver();
    /** The car of the local game. */
    private final Transformable localCar = new Transformable();
    /** The frames sent, by tick modulo {@value #KEPT}. */
    private final InputFrame[] sent = new InputFrame[KEPT];
    /** The current time, in nanoseconds. */
    private long now;
    /** The server side. */
    private Circuit circuit;
    /** The client side. */
    private Cockpit cockpit;
    /** The ticks whose frame was sent and applied. */
    private int compared;
    /** Those applied as sent. */
    private int equal;
    /** The position of the local car once the player stopped. */
    private double localX;
    /** The position of the car on the server at that time. */
    private double serverX;
    /** The position of the car on the client at that time. */
    private double clientX;

    /**
     * Creates a run at time {@code 0}.
     */
    DrivingRun()
    {
        for (int i = 0; i < KEPT; i++)
        {
            sent[i] = new InputFrame(Driver.ACTIONS);
        }
    }

    /**
     * Returns the time of the run, the network time of both sides.
     *
     * @return The time, in nanoseconds.
     */
    long getTime()
    {
        return now;
    }

    /**
     * Gives the sides of the run.
     *
     * @param server The server side.
     * @param client The client side.
     */
    void start(Circuit server, Cockpit client)
    {
        circuit = server;
        cockpit = client;
    }

    /**
     * Runs steps: the devices, the time, the server world, the client world, then the local game and the comparison of
     * the frames.
     *
     * @param count The number of steps.
     * @param driving {@code true} to play the devices, {@code false} to leave them at rest.
     */
    void steps(int count, boolean driving)
    {
        for (int i = 0; i < count; i++)
        {
            final boolean tap = driving && i % NetworkInputExample.TAP_STEPS == 0;
            double stick = 0.0;
            if (driving)
            {
                stick = WAVE * Math.sin(i * PULSATION);
            }
            final InputState devices = cockpit.play(tap, stick);
            now += STEP_NANOS;
            circuit.update(STEP_SECONDS);
            cockpit.update(STEP_SECONDS);
            final InputFrame frame = cockpit.getFrame();
            if (frame.getTick() != InputFrame.NO_TICK)
            {
                local.drive(devices, localCar, STEP_SECONDS);
                sent[frame.getTick() % KEPT].copy(frame);
            }
            compare();
        }
    }

    /**
     * Records the positions once the player stopped.
     */
    void stop()
    {
        localX = localCar.getX();
        serverX = circuit.getX();
        clientX = cockpit.getX();
    }

    /**
     * Returns the outcome of the run.
     *
     * @return The outcome.
     */
    NetworkInputResult result()
    {
        return new NetworkInputResult(local.getJumps(),
                                      circuit.getJumps(),
                                      localX,
                                      serverX,
                                      clientX,
                                      compared,
                                      equal,
                                      circuit.getDroppedFrames(),
                                      cockpit.getX(),
                                      circuit.getOrders());
    }

    /**
     * Tells whether the frame of a tick was sent and is kept.
     *
     * @param tick The tick, or {@link InputFrame#NO_TICK}.
     * @return {@code true} if kept.
     */
    private boolean isSent(int tick)
    {
        return tick != InputFrame.NO_TICK && sent[tick % KEPT].getTick() == tick;
    }

    /**
     * Compares the frame the server applied at its last tick with the frame the client sent for that tick.
     */
    private void compare()
    {
        final InputFrame applied = circuit.getFrame();
        if (applied != null && isSent(applied.getTick()))
        {
            compared++;
            if (sent[applied.getTick() % KEPT].equals(applied))
            {
                equal++;
            }
        }
    }
}
