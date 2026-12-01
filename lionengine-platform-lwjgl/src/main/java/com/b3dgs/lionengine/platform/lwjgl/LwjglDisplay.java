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

import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.locks.LockSupport;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Display state of the LWJGL platform and the pacing of its frames (ADR-0006, ADR-0043, ADR-0046, ADR-0052, ADR-0060,
 * ADR-0061, ADR-0102, ADR-0124, REQ-DISPLAY-001, REQ-DISPLAY-002, REQ-DISPLAY-003, REQ-DISPLAY-007, REQ-DISPLAY-008).
 *
 * <p>
 * {@code WINDOWED} and {@code FULL_WINDOW} are supported; {@code FULL_SCREEN} falls back to {@code FULL_WINDOW}. The
 * only display mode is the current video mode of the primary monitor, read when the platform is created: a request for
 * another one is reported as not available. The window size is bounded by the work area of the monitor less the window
 * decorations, given once the window is open. The screen-mode fallback, the window size, the scaling and the output
 * filters are resolved by the shared {@link DisplayState}. Runtime thread only.
 * </p>
 */
final class LwjglDisplay
{
    /** Refresh rate used when the monitor does not report it, in Hz. */
    static final int DEFAULT_REFRESH_RATE = 60;
    /** Frame rate in the background, in Hz (ADR-0052). */
    static final int BACKGROUND_RATE = 10;
    /** Nanoseconds per second. */
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    /**
     * Waits until a time, unless the thread is interrupted.
     *
     * @param deadline The time to wait for, in nanoseconds of {@link System#nanoTime()}.
     */
    static void waitUntil(long deadline)
    {
        long remaining = deadline - System.nanoTime();
        while (remaining > 0L && !Thread.currentThread().isInterrupted())
        {
            LockSupport.parkNanos(remaining);
            remaining = deadline - System.nanoTime();
        }
    }

    /** Shared display state. */
    private final DisplayState state;
    /** Video mode of the primary monitor. */
    private final DisplayMode current;

    /**
     * Creates the display state and applies the initial request.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param current The video mode of the primary monitor.
     * @param request The initial request.
     */
    LwjglDisplay(int logicalWidth, int logicalHeight, DisplayMode current, DisplayRequest request)
    {
        state = new DisplayState(logicalWidth, logicalHeight);
        state.setSupported(EnumSet.of(ScreenMode.WINDOWED, ScreenMode.FULL_WINDOW));
        state.setDisplayModes(List.of(current));
        this.current = current;
        apply(request);
    }

    /**
     * Applies a request; the window then realizes its screen mode and window size.
     *
     * @param request The request.
     */
    void apply(DisplayRequest request)
    {
        state.resolve(request, current, "");
    }

    /**
     * Sets the largest content of the window and resolves the last request again.
     *
     * @param width The largest content width in device pixels.
     * @param height The largest content height in device pixels.
     * @return {@code true} if the effective window size changed, to be realized by the window.
     */
    boolean setWindowBounds(int width, int height)
    {
        final WindowSize previous = getWindowSize();
        state.setWindowBounds(width, height);
        apply(state.getResult().requested());
        return !previous.equals(getWindowSize());
    }

    /**
     * Applies a new surface size and resolves the request again.
     *
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     * @return {@code true} if the effective result changed, to be announced to the display listeners.
     */
    boolean resize(int width, int height)
    {
        final EffectiveResult previous = state.getResult();
        state.setSurface(width, height);
        apply(previous.requested());
        return !previous.equals(state.getResult());
    }

    /**
     * Returns the duration a frame lasts at least: one refresh period of the video mode, {@value #DEFAULT_REFRESH_RATE}
     * Hz when unknown, at most {@value #BACKGROUND_RATE} Hz in the background.
     *
     * @param background {@code true} while the window is in the background.
     * @return The period in nanoseconds.
     */
    long getFramePeriod(boolean background)
    {
        final int rate = current.isRefreshRateKnown() ? current.refreshRate() : DEFAULT_REFRESH_RATE;
        return NANOS_PER_SECOND / (background ? Math.min(rate, BACKGROUND_RATE) : rate);
    }

    /**
     * Returns the effective screen mode of the last request.
     *
     * @return The screen mode, to realize on the window.
     */
    ScreenMode getScreenMode()
    {
        return state.getResult().effective().screenMode();
    }

    /**
     * Returns the effective window size of the last request.
     *
     * @return The window size, realized in {@code WINDOWED}.
     */
    WindowSize getWindowSize()
    {
        return state.getResult().effective().windowSize();
    }

    /**
     * Tells whether a screen mode is supported.
     *
     * @param mode The screen mode.
     * @return {@code true} if supported.
     */
    boolean isSupported(ScreenMode mode)
    {
        return state.isSupported(mode);
    }

    /**
     * Returns the display modes: the video mode of the primary monitor.
     *
     * @return The display modes, unmodifiable.
     */
    List<DisplayMode> getDisplayModes()
    {
        return state.getDisplayModes();
    }

    /**
     * Adds a display listener.
     *
     * @param listener The listener.
     */
    void addListener(DisplayListener listener)
    {
        state.addListener(listener);
    }

    /**
     * Removes a display listener.
     *
     * @param listener The listener.
     */
    void removeListener(DisplayListener listener)
    {
        state.removeListener(listener);
    }

    /**
     * Posts the current result to the display listeners through the inbox.
     *
     * @param inbox The inbox of the loop.
     */
    void post(Inbox inbox)
    {
        state.post(inbox);
    }

    /**
     * Attaches the render backend and resolves the last request again.
     *
     * @param backend The render backend.
     */
    void attach(RenderBackend backend)
    {
        state.setBackend(backend);
        apply(state.getResult().requested());
    }

    /**
     * Returns the surface width.
     *
     * @return The surface width in device pixels.
     */
    int getSurfaceWidth()
    {
        return state.getSurfaceWidth();
    }

    /**
     * Returns the surface height.
     *
     * @return The surface height in device pixels.
     */
    int getSurfaceHeight()
    {
        return state.getSurfaceHeight();
    }

    /**
     * Returns the effective result of the last request.
     *
     * @return The result.
     */
    EffectiveResult getResult()
    {
        return state.getResult();
    }

    /**
     * Returns the presentation geometry.
     *
     * @return The geometry.
     */
    PresentationGeometry getGeometry()
    {
        return state.getGeometry();
    }
}
