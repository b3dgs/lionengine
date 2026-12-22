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

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import com.b3dgs.lionengine.platform.FocusListener;

/**
 * The gamepad thread: initializes SDL, waits for its events and applies them to the slots until stopped, then closes
 * the gamepads and quits SDL (REQ-IN-002, REQ-IN-005, ADR-0018, ADR-0121).
 *
 * <p>
 * It waits at most {@link #WAIT_MILLIS} milliseconds for each event, so that a focus change and a stop are seen within
 * that time: SDL queues the events in between, none is lost. The focus is told by the platform on the runtime thread
 * ({@link FocusListener}) and applied on this thread: a loss releases what the slots hold even if the focus came back
 * before this thread saw it.
 * </p>
 */
final class SdlLoop implements Runnable, FocusListener
{
    /** Longest wait for one SDL event, in milliseconds: the delay of a focus change or a stop. */
    static final int WAIT_MILLIS = 10;

    /** SDL calls. */
    private final SdlBackend backend;
    /** Slots fed by the events. */
    private final GamepadSlots slots;
    /** Reused event. */
    private final SdlEvent event = new SdlEvent();
    /** Released once the initialization ended, successful or not. */
    private final CountDownLatch started = new CountDownLatch(1);
    /** Number of focus losses told by the platform. */
    private final AtomicInteger losses = new AtomicInteger();
    /** Number of focus losses applied to the slots (gamepad thread). */
    private int applied;
    /** Whether the application has the input focus, as last told by the platform. */
    private volatile boolean focused = true;
    /** Whether the thread must stop. */
    private volatile boolean stopped;
    /**
     * Failure of the initialization, {@code null} if none: written before {@link #started} is released, read after
     * waiting for it.
     */
    private RuntimeException failure;

    /**
     * Creates the loop.
     *
     * @param backend The SDL calls.
     * @param slots The slots fed by the events.
     */
    SdlLoop(SdlBackend backend, GamepadSlots slots)
    {
        this.backend = backend;
        this.slots = slots;
    }

    /**
     * Waits for the end of the initialization, on the thread that started this one.
     *
     * @throws IllegalStateException If SDL could not be initialized, or the wait was interrupted.
     */
    void awaitStart()
    {
        try
        {
            started.await();
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            stop();
            throw new IllegalStateException("Interrupted while SDL initializes", exception);
        }
        final RuntimeException error = failure;
        if (error != null)
        {
            throw new IllegalStateException("Gamepads unavailable: " + error.getMessage(), error);
        }
    }

    /**
     * Asks the thread to stop; it closes the gamepads and quits SDL within {@link #WAIT_MILLIS} milliseconds. Any
     * thread.
     */
    void stop()
    {
        stopped = true;
    }

    @Override
    public void onFocusChanged(boolean focused)
    {
        this.focused = focused;
        if (!focused)
        {
            losses.incrementAndGet();
        }
    }

    @Override
    public void run()
    {
        if (start())
        {
            try
            {
                pump();
            }
            finally
            {
                slots.closeAll();
                backend.quit();
            }
        }
    }

    /**
     * Applies the focus and the SDL events to the slots until stopped.
     */
    private void pump()
    {
        while (!stopped)
        {
            applyFocus();
            slots.recover();
            slots.applyRumble();
            if (backend.poll(event, WAIT_MILLIS))
            {
                slots.handle(event);
            }
        }
    }

    /**
     * Initializes SDL and tells the waiting thread how it ended: any failure is thrown by {@link #awaitStart()}.
     *
     * @return {@code true} if SDL is initialized.
     */
    private boolean start()
    {
        boolean initialized = false;
        try
        {
            backend.init();
            initialized = true;
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            failure = exception;
        }
        catch (final LinkageError error)
        {
            failure = new IllegalStateException("SDL natives not loaded: " + error.getMessage(), error);
        }
        finally
        {
            started.countDown();
        }
        return initialized;
    }

    /**
     * Applies the focus told by the platform: a loss not applied yet releases what the slots hold, then the buttons
     * and axes follow the current focus. Gamepad thread.
     */
    void applyFocus()
    {
        final int count = losses.get();
        if (count != applied)
        {
            applied = count;
            slots.focusLost();
        }
        slots.setFocused(focused);
    }
}
