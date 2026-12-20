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
package com.b3dgs.lionengine.platform.android;

import java.util.List;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Display state of the Android platform (ADR-0006, ADR-0043, ADR-0046, ADR-0060, ADR-0061, ADR-0102, ADR-0114,
 * ADR-0144).
 *
 * <p>
 * Every screen mode is supported: {@link ScreenMode#WINDOWED} with the system bars shown, {@link ScreenMode#FULL_WINDOW}
 * and {@link ScreenMode#FULL_SCREEN} with the system bars hidden. The display modes are those of {@link AndroidModes}.
 * In {@code FULL_SCREEN} the window asks the system for the listed mode nearest to the request (ADR-0061), the mode in
 * effect if none is requested; the other screen modes ask for none, and a requested mode the mode in effect does not
 * match is reported as {@value #REASON_WINDOWED}. The result reports the mode the display is in, read by the platform
 * whenever the system reports a change ({@link #setCurrent(DisplayMode)}); while it is not the mode asked for, the
 * reason {@code "Display mode 1080x2400 120Hz 0bits not applied by the system, 1080x2400 60Hz 0bits in effect"} is
 * given. The window size is the one the system gives to the windowed screen mode ({@link #setWindowSize(int, int)},
 * {@link DisplayState#setFixedWindowSize(int, int)}). The surface size is {@code 0} until the GL surface reports it.
 * The scaling and the filters are resolved by the shared {@link DisplayState}. Runtime thread, except at the creation.
 * Plain Java, tested on the JVM.
 * </p>
 */
final class AndroidDisplay
{
    /** Reason of a display mode requested outside {@code FULL_SCREEN}. */
    static final String REASON_WINDOWED = "Display mode change needs FULL_SCREEN, the current mode is kept";
    /** Start of the reason of a display mode the system did not set. */
    private static final String REASON_MODE = "Display mode ";
    /** Middle of the reason of a display mode the system did not set. */
    private static final String REASON_NOT_APPLIED = " not applied by the system, ";
    /** End of the reason of a display mode the system did not set. */
    private static final String REASON_IN_EFFECT = " in effect";

    /**
     * Formats a display mode for a reason, as {@link DisplayState} does: {@code "1080x2400 60Hz 0bits"}.
     *
     * @param mode The mode.
     * @return The text.
     */
    private static String format(DisplayMode mode)
    {
        return mode.width() + "x" + mode.height() + ' ' + mode.refreshRate() + "Hz " + mode.bitDepth() + "bits";
    }

    /** Shared display state. */
    private final DisplayState state;
    /** Display modes of the device. */
    private final AndroidModes modes;
    /** Last request. */
    private DisplayRequest request;
    /** Display mode in effect. */
    private DisplayMode current;

    /**
     * Creates the display state and applies the initial request.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param modes The display modes of the device.
     * @param current The display mode in effect, whose size is also the window size until the platform measures it.
     * @param request The initial request.
     */
    AndroidDisplay(int logicalWidth, int logicalHeight, AndroidModes modes, DisplayMode current, DisplayRequest request)
    {
        this.modes = modes;
        this.current = current;
        state = new DisplayState(logicalWidth, logicalHeight);
        state.setSurface(0, 0);
        state.setDisplayModes(modes.getModes());
        state.setFixedWindowSize(current.width(), current.height());
        apply(request);
    }

    /**
     * Applies a request.
     *
     * @param request The request.
     */
    void apply(DisplayRequest request)
    {
        this.request = request;
        resolve();
    }

    /**
     * Sets the display mode in effect, read once the system reported a change, and resolves the request again.
     *
     * @param mode The display mode in effect.
     * @return {@code true} if the effective result changed, to be announced to the display listeners.
     */
    boolean setCurrent(DisplayMode mode)
    {
        final EffectiveResult previous = state.getResult();
        current = mode;
        resolve();
        return !previous.equals(state.getResult());
    }

    /**
     * Sets the window size the system gives to the windowed screen mode, and resolves the request again.
     *
     * @param width The width in device pixels (positive).
     * @param height The height in device pixels (positive).
     * @return {@code true} if the effective result changed, to be announced to the display listeners.
     */
    boolean setWindowSize(int width, int height)
    {
        final EffectiveResult previous = state.getResult();
        state.setFixedWindowSize(width, height);
        resolve();
        return !previous.equals(state.getResult());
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
     * Attaches the render backend and applies the requested display again.
     *
     * @param backend The render backend.
     */
    void attach(RenderBackend backend)
    {
        state.setBackend(backend);
        resolve();
    }

    /**
     * Returns the effective screen mode, which the window realizes.
     *
     * @return The screen mode of the last result.
     */
    ScreenMode getScreenMode()
    {
        return state.getResult().effective().screenMode();
    }

    /**
     * Returns the display mode the window asks the system for: in {@code FULL_SCREEN} the listed mode nearest to the
     * request, the mode in effect if none is requested; otherwise none.
     *
     * @return The display mode, {@code null} for none.
     */
    DisplayMode getTarget()
    {
        if (state.selectScreenMode(request.screenMode()) == ScreenMode.FULL_SCREEN)
        {
            return state.selectDisplayMode(request.displayMode(), current);
        }
        return null;
    }

    /**
     * Returns the display modes of the device.
     *
     * @return The modes.
     */
    AndroidModes getModes()
    {
        return modes;
    }

    /**
     * Resolves the last request with the mode in effect and the reason of the platform.
     */
    private void resolve()
    {
        final DisplayMode target = getTarget();
        final DisplayMode requested = request.displayMode();
        String reason = "";
        if (target == null && requested != null && !DisplayState.matches(requested, current))
        {
            reason = REASON_WINDOWED;
        }
        else if (target != null && !target.equals(current))
        {
            reason = REASON_MODE + format(target) + REASON_NOT_APPLIED + format(current) + REASON_IN_EFFECT;
        }
        state.resolve(request, current, reason);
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
     * Tells whether a screen mode is supported.
     *
     * @param mode The screen mode.
     * @return {@code true}: every screen mode is supported.
     */
    boolean isSupported(ScreenMode mode)
    {
        return state.isSupported(mode);
    }

    /**
     * Returns the display modes.
     *
     * @return The display modes of the device, unmodifiable.
     */
    List<DisplayMode> getDisplayModes()
    {
        return state.getDisplayModes();
    }

    /**
     * Returns the effective result of the last request.
     *
     * @return The effective result.
     */
    EffectiveResult getResult()
    {
        return state.getResult();
    }

    /**
     * Returns the presentation geometry.
     *
     * @return The presentation geometry.
     */
    PresentationGeometry getGeometry()
    {
        return state.getGeometry();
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
}
