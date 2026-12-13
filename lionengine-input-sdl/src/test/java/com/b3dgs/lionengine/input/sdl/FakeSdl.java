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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * SDL calls without natives: the test sends the events the gamepad thread polls, and reads the calls made.
 */
final class FakeSdl implements SdlBackend
{
    /** Handle of the gamepad of an id: the id plus this offset. */
    static final long HANDLE = 1000L;
    /** Number of SDL instance ids whose rumble is recorded. */
    static final int IDS = 64;

    /** Events sent by the test: kind, id, control, value. */
    private final BlockingQueue<int[]> events = new LinkedBlockingQueue<>();
    /** Calls made, in order. */
    private final List<String> calls = new ArrayList<>();
    /** Ids that cannot be opened. */
    private final List<Integer> refused = new ArrayList<>();
    /** Ids of gamepads without motors. */
    private final List<Integer> motorless = new ArrayList<>();
    /** Last rumble of each gamepad by SDL instance id, below {@link #IDS}: low, high, milliseconds. */
    private final int[][] rumbles = new int[IDS][3];
    /** Number of rumble calls. */
    private int rumbleCalls;
    /** Failure thrown by the initialization, {@code null} if none. */
    private RuntimeException failure;
    /** Linkage failure thrown by the initialization, {@code null} if none. */
    private LinkageError linkage;
    /** Name of the thread that initialized, read once the adapter waited for the initialization. */
    private String thread;

    /**
     * Creates the calls.
     */
    FakeSdl()
    {
        super();
    }

    /**
     * Makes the initialization fail.
     *
     * @param failure The failure to throw.
     */
    void fail(RuntimeException failure)
    {
        this.failure = failure;
    }

    /**
     * Makes the initialization fail as without natives.
     *
     * @param linkage The failure to throw.
     */
    void fail(LinkageError linkage)
    {
        this.linkage = linkage;
    }

    /**
     * Makes a gamepad impossible to open.
     *
     * @param id The SDL instance id.
     */
    synchronized void refuse(int id)
    {
        refused.add(Integer.valueOf(id));
    }

    /**
     * Makes a gamepad have no motors.
     *
     * @param id The SDL instance id.
     */
    synchronized void motorless(int id)
    {
        motorless.add(Integer.valueOf(id));
    }

    /**
     * Returns the last rumble given to a gamepad, cleared when it is closed.
     *
     * @param id The SDL instance id of the gamepad.
     * @return The intensities and the milliseconds, zeros if none.
     */
    synchronized int[] getRumble(int id)
    {
        return rumbles[id].clone();
    }

    /**
     * Returns the number of rumble calls.
     *
     * @return The number of calls.
     */
    synchronized int getRumbleCalls()
    {
        return rumbleCalls;
    }

    /**
     * Sends an event, read by the next poll. Any thread.
     *
     * @param kind The kind of event.
     * @param id The SDL instance id.
     * @param control The SDL button or axis.
     * @param value The value.
     */
    void send(int kind, int id, int control, int value)
    {
        events.add(new int[]
        {
            kind, id, control, value
        });
    }

    /**
     * Tells whether every event sent was polled.
     *
     * @return {@code true} if none waits.
     */
    boolean isEmpty()
    {
        return events.isEmpty();
    }

    /**
     * Returns the calls made so far.
     *
     * @return A copy of the calls, such as {@code "open 5"}.
     */
    synchronized List<String> getCalls()
    {
        return new ArrayList<>(calls);
    }

    /**
     * Returns the name of the thread that initialized SDL.
     *
     * @return The name, {@code null} before the initialization.
     */
    String getThread()
    {
        return thread;
    }

    /**
     * Records a call.
     *
     * @param call The call.
     */
    private synchronized void addCall(String call)
    {
        calls.add(call);
    }

    @Override
    public void init()
    {
        thread = Thread.currentThread().getName();
        addCall("init");
        if (failure != null)
        {
            throw failure;
        }
        if (linkage != null)
        {
            throw linkage;
        }
    }

    @Override
    public boolean poll(SdlEvent event, int timeoutMillis)
    {
        int[] next = null;
        try
        {
            next = events.poll(timeoutMillis, TimeUnit.MILLISECONDS);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
        if (next != null)
        {
            event.set(next[0], next[1], next[2], next[3]);
        }
        return next != null;
    }

    @Override
    public synchronized long open(int id)
    {
        calls.add("open " + id);
        return refused.contains(Integer.valueOf(id)) ? 0L : HANDLE + id;
    }

    @Override
    public synchronized boolean canRumble(long handle)
    {
        return !motorless.contains(Integer.valueOf((int) (handle - HANDLE)));
    }

    @Override
    public synchronized void rumble(long handle, int low, int high, int millis)
    {
        rumbleCalls++;
        final int[] rumble = rumbles[(int) (handle - HANDLE)];
        rumble[0] = low;
        rumble[1] = high;
        rumble[2] = millis;
    }

    @Override
    public void close(long handle)
    {
        addCall("close " + handle);
        final int id = (int) (handle - HANDLE);
        if (id >= 0 && id < IDS)
        {
            synchronized (this)
            {
                Arrays.fill(rumbles[id], 0);
            }
        }
    }

    @Override
    public void quit()
    {
        addCall("quit");
    }
}
