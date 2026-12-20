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
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Display state of the LWJGL platform and the pacing of its frames (ADR-0006, ADR-0043, ADR-0046, ADR-0052, ADR-0060,
 * ADR-0061, ADR-0102, ADR-0124, ADR-0127, REQ-DISPLAY-001, REQ-DISPLAY-002, REQ-DISPLAY-003, REQ-DISPLAY-007,
 * REQ-DISPLAY-008).
 *
 * <p>
 * Every screen mode is supported. The display modes are the video modes GLFW lists for the primary monitor, in its
 * order, or the desktop mode if it lists none; the desktop mode is the video mode of the monitor when the platform is
 * created. The display mode changes only in {@code FULL_SCREEN}, to the listed mode nearest to the request
 * ({@link DisplayState#selectDisplayMode(DisplayMode, DisplayMode)}); the other screen modes keep the desktop mode. The
 * result reports the mode in effect, read by the window after each realization, with the reasons of ADR-0061 when it
 * differs from the request. The window size is bounded by the work area of the monitor less the window decorations,
 * given once the window is open. The screen-mode fallback, the window size, the scaling and the output filters are
 * resolved by the shared {@link DisplayState}. Runtime thread only.
 * </p>
 */
final class LwjglDisplay
{
    /** Refresh rate used when the monitor does not report it, in Hz. */
    static final int DEFAULT_REFRESH_RATE = 60;
    /** Frame rate in the background, in Hz (ADR-0052). */
    static final int BACKGROUND_RATE = 10;
    /** Reason of a display mode requested outside {@code FULL_SCREEN} (ADR-0061). */
    static final String REASON_WINDOWED = "Display mode change needs FULL_SCREEN, the desktop mode is kept";
    /** Reason of a display mode the system did not set (ADR-0061). */
    static final String REASON_REFUSED = "Display mode change refused by the system, the current mode is kept";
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
    /** Video mode of the primary monitor when the platform was created. */
    private final DisplayMode desktop;
    /** Video mode in effect, read after the last realization. */
    private DisplayMode current;
    /** Last request. */
    private DisplayRequest request;
    /** {@code true} once the window realized the last request. */
    private boolean realized;

    /**
     * Reads the video modes and the work area of the primary monitor with GLFW, initialized for the reading only, then
     * creates the display state and applies the initial request.
     *
     * @param glfw The GLFW functions.
     * @param area The work area of the primary monitor, written.
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param request The initial request.
     * @return The display state.
     */
    static LwjglDisplay create(Glfw glfw, int[] area, int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        final DisplayMode monitor;
        final List<DisplayMode> modes;
        glfw.init();
        try
        {
            monitor = glfw.getVideoMode();
            modes = glfw.getVideoModes();
            glfw.getMonitorArea(area);
        }
        finally
        {
            glfw.terminate();
        }
        return new LwjglDisplay(logicalWidth, logicalHeight, modes, monitor, request);
    }

    /**
     * Creates the display state and applies the initial request.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param modes The video modes of the primary monitor, in the order of GLFW, possibly empty.
     * @param desktop The video mode of the primary monitor.
     * @param request The initial request.
     */
    LwjglDisplay(int logicalWidth,
                 int logicalHeight,
                 List<DisplayMode> modes,
                 DisplayMode desktop,
                 DisplayRequest request)
    {
        state = new DisplayState(logicalWidth, logicalHeight);
        state.setSupported(EnumSet.allOf(ScreenMode.class));
        state.setDisplayModes(modes.isEmpty() ? List.of(desktop) : modes);
        this.desktop = desktop;
        current = desktop;
        apply(request);
    }

    /**
     * Applies a request; the window then realizes its screen mode, display mode and window size, and gives the mode in
     * effect to {@link #setCurrent(DisplayMode)}.
     *
     * @param request The request.
     */
    void apply(DisplayRequest request)
    {
        this.request = request;
        realized = false;
        resolve();
    }

    /**
     * Sets the video mode in effect once the window realized the last request, and resolves it again.
     *
     * @param mode The video mode of the primary monitor, read after the realization.
     */
    void setCurrent(DisplayMode mode)
    {
        current = mode;
        realized = true;
        resolve();
    }

    /**
     * Returns the video mode the window sets: in {@code FULL_SCREEN} the listed mode nearest to the request, the mode
     * in effect if none is requested; otherwise the desktop mode.
     *
     * @return The video mode to realize.
     */
    DisplayMode getTarget()
    {
        final boolean fullScreen = getScreenMode() == ScreenMode.FULL_SCREEN;
        return fullScreen ? state.selectDisplayMode(request.displayMode(), current) : desktop;
    }

    /**
     * Resolves the last request with the mode in effect and the reason of the platform.
     */
    private void resolve()
    {
        state.resolve(request, current, getReason());
    }

    /**
     * Returns the reason of ADR-0061 when the mode in effect does not match the requested one: the desktop mode kept
     * outside {@code FULL_SCREEN}, or a target the system did not set once the window realized the request.
     *
     * @return The reason, empty if none.
     */
    private String getReason()
    {
        final DisplayMode requested = request.displayMode();
        final boolean differs = requested != null && !DisplayState.matches(requested, current);
        final boolean fullScreen = getScreenMode() == ScreenMode.FULL_SCREEN;
        String reason = "";
        if (differs && !fullScreen)
        {
            reason = REASON_WINDOWED;
        }
        else if (differs && realized && !current.equals(getTarget()))
        {
            reason = REASON_REFUSED;
        }
        return reason;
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
        resolve();
        return !previous.equals(getWindowSize());
    }

    /**
     * Returns the desktop mode: the video mode of the primary monitor when the platform was created.
     *
     * @return The desktop mode.
     */
    DisplayMode getDesktop()
    {
        return desktop;
    }

    /**
     * Switches the logical frame size, then resolves the current request again (ADR-0451).
     *
     * @param size The requested size (never {@code null}).
     * @return The size applied.
     * @throws IllegalArgumentException If {@code size} is {@code null}.
     */
    LogicalSize setLogicalSize(LogicalSize size)
    {
        final LogicalSize applied = state.setLogicalSize(size);
        resolve();
        return applied;
    }

    /**
     * Returns the logical frame width.
     *
     * @return The width in pixels.
     */
    int getLogicalWidth()
    {
        return state.getLogicalWidth();
    }

    /**
     * Returns the logical frame height.
     *
     * @return The height in pixels.
     */
    int getLogicalHeight()
    {
        return state.getLogicalHeight();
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
        resolve();
        return !previous.equals(state.getResult());
    }

    /**
     * Returns the frame period: the refresh rate of the video mode in effect, {@value #DEFAULT_REFRESH_RATE} Hz if
     * unknown, at most the frame rate cap of the loop (ADR-0448), at most {@value #BACKGROUND_RATE} Hz in the
     * background.
     *
     * @param background {@code true} in the background.
     * @param maxFrameRate The frame rate cap of the loop, in Hz, {@link LoopDriver#UNCAPPED} for none.
     * @return The period, in nanoseconds.
     */
    long getFramePeriod(boolean background, int maxFrameRate)
    {
        int rate = getRefreshRate();
        if (maxFrameRate > LoopDriver.UNCAPPED)
        {
            rate = Math.min(rate, maxFrameRate);
        }
        return NANOS_PER_SECOND / (background ? Math.min(rate, BACKGROUND_RATE) : rate);
    }

    /**
     * Tells whether a frame rate cap is below the refresh rate of the video mode in effect: the frames are then paced
     * by the cap, without vertical synchronization (ADR-0448).
     *
     * @param maxFrameRate The frame rate cap of the loop, in Hz, {@link LoopDriver#UNCAPPED} for none.
     * @return {@code true} if the cap paces the frames.
     */
    boolean isCapped(int maxFrameRate)
    {
        return maxFrameRate > LoopDriver.UNCAPPED && maxFrameRate < getRefreshRate();
    }

    /**
     * Returns the refresh rate of the video mode in effect.
     *
     * @return The refresh rate, in Hz, {@value #DEFAULT_REFRESH_RATE} when unknown.
     */
    private int getRefreshRate()
    {
        return current.isRefreshRateKnown() ? current.refreshRate() : DEFAULT_REFRESH_RATE;
    }

    /**
     * Returns the effective screen mode of the last request.
     *
     * @return The screen mode, to realize on the window.
     */
    ScreenMode getScreenMode()
    {
        return state.selectScreenMode(request.screenMode());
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
     * Returns the display modes: the video modes of the primary monitor.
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
        resolve();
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
