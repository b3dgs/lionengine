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
package com.b3dgs.lionengine.testsupport;

import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Inbox;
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
 * Display state of the headless platform: surface, screen modes, display modes, window size, effective result and
 * presentation geometry (ADR-0006, ADR-0046, ADR-0060, ADR-0061, ADR-0102, REQ-DISPLAY-003, REQ-DISPLAY-007,
 * REQ-DISPLAY-008, REQ-DISPLAY-011).
 *
 * <p>
 * The supported screen modes and the offered display modes are fake capabilities set by the test; the screen-mode
 * fallback, the display-mode selection, the scaling and the output filters are resolved by the shared
 * {@link DisplayState}: the filters are those the attached render backend implements, none without a backend. The
 * fake window takes the effective window size when its screen mode is {@code WINDOWED}, which the platform posts as a
 * surface resize.
 * Runtime thread only.
 * </p>
 */
final class HeadlessDisplay
{
    /** Shared display state. */
    private final DisplayState state;
    /** Display mode of the imaginary monitor. */
    private DisplayMode displayMode;
    /** Content size of the fake window in {@code WINDOWED}. */
    private WindowSize window;

    /**
     * Creates the display state and applies the initial request.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param request The initial request.
     */
    HeadlessDisplay(int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        state = new DisplayState(logicalWidth, logicalHeight);
        displayMode = new DisplayMode(logicalWidth, logicalHeight, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN);
        state.setDisplayModes(List.of(displayMode));
        window = new WindowSize(logicalWidth, logicalHeight);
        apply(request);
        if (realize())
        {
            state.setSurface(window.width(), window.height());
            apply(request);
        }
    }

    /**
     * Gives the fake window the effective window size of the last request when its effective screen mode is
     * {@code WINDOWED}.
     *
     * @return {@code true} if the content size of the window changed, to be posted as a surface resize.
     */
    boolean realize()
    {
        final DisplayRequest effective = state.getResult().effective();
        if (effective.screenMode() == ScreenMode.WINDOWED && !effective.windowSize().equals(window))
        {
            window = effective.windowSize();
            return true;
        }
        return false;
    }

    /**
     * Returns the content size of the fake window.
     *
     * @return The size of its last realization in {@code WINDOWED}.
     */
    WindowSize getWindowSize()
    {
        return window;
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
        apply(state.getResult().requested());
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
     * Sets the largest window content of the fake monitor.
     *
     * @param width The largest content width in device pixels.
     * @param height The largest content height in device pixels.
     * @throws IllegalArgumentException If a size is not positive.
     */
    void setWindowBounds(int width, int height)
    {
        state.setWindowBounds(width, height);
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
     * Sets the supported screen modes.
     *
     * @param modes The supported modes, at least one.
     */
    void setSupported(Set<ScreenMode> modes)
    {
        state.setSupported(modes);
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
     * Sets the display modes of the fake monitor; the current mode is kept if listed, otherwise it becomes the first.
     *
     * @param modes The display modes.
     * @throws IllegalArgumentException If {@code modes} is {@code null}, empty or holds {@code null}.
     */
    void setDisplayModes(List<DisplayMode> modes)
    {
        state.setDisplayModes(modes);
        final List<DisplayMode> listed = state.getDisplayModes();
        if (!listed.contains(displayMode))
        {
            displayMode = listed.get(0);
        }
    }

    /**
     * Returns the display modes of the fake monitor.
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
     * Attaches the render backend and applies the requested display again.
     *
     * @param backend The render backend.
     */
    void attach(RenderBackend backend)
    {
        state.setBackend(backend);
        apply(state.getResult().requested());
    }

    /**
     * Applies a request: the screen mode and the display mode are accepted as requested.
     *
     * @param request The request.
     */
    void apply(DisplayRequest request)
    {
        displayMode = state.selectDisplayMode(request.displayMode(), displayMode);
        state.resolve(request, displayMode, "");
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
    EffectiveResult getEffectiveResult()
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
