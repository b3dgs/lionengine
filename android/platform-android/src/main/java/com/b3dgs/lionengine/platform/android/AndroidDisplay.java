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

import java.util.EnumSet;
import java.util.List;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Display state of the Android platform (ADR-0006, ADR-0043, ADR-0046, ADR-0060, ADR-0061, ADR-0114).
 *
 * <p>
 * The surface fills the screen with the system bars hidden: {@link ScreenMode#FULL_WINDOW} is the only screen mode,
 * so a request for {@code WINDOWED} or {@code FULL_SCREEN} falls back to it and is reported. The only display mode is
 * the current one of the default display: its real size in device pixels and its refresh rate, the bit depth unknown;
 * another requested mode is reported as not available. The surface size is {@code 0} until the GL surface reports it.
 * The scaling and the filters are resolved by the shared {@link DisplayState}. Runtime thread, except at the creation.
 * </p>
 */
final class AndroidDisplay
{
    /** Shared display state. */
    private final DisplayState state;
    /** The display mode of the default display. */
    private final DisplayMode displayMode;

    /**
     * Creates the display state and applies the initial request.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param displayMode The display mode of the default display.
     * @param request The initial request.
     */
    AndroidDisplay(int logicalWidth, int logicalHeight, DisplayMode displayMode, DisplayRequest request)
    {
        this.displayMode = displayMode;
        state = new DisplayState(logicalWidth, logicalHeight);
        state.setSurface(0, 0);
        state.setSupported(EnumSet.of(ScreenMode.FULL_WINDOW));
        state.setDisplayModes(List.of(displayMode));
        apply(request);
    }

    /**
     * Applies a request.
     *
     * @param request The request.
     */
    void apply(DisplayRequest request)
    {
        state.resolve(request, state.selectDisplayMode(request.displayMode(), displayMode), "");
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
     * @return {@code true} for {@link ScreenMode#FULL_WINDOW} only.
     */
    boolean isSupported(ScreenMode mode)
    {
        return state.isSupported(mode);
    }

    /**
     * Returns the display modes.
     *
     * @return The display mode of the default display, unmodifiable.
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
