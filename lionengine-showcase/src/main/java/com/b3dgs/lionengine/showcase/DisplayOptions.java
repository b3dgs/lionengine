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
package com.b3dgs.lionengine.showcase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * The display options of a game menu: the screen mode, and the resolution, which means the window size in a window and
 * the display mode in full screen, and the standard CRT with its parameters where the platform offers it (ADR-0104,
 * ADR-0112, ADR-0138).
 *
 * <p>
 * The choices come from the platform: the screen modes it supports, the window sizes that are whole multiples of the
 * logical frame and fit the largest display mode, and the sizes of its display modes, largest first. The frame is
 * scaled by whole factors ({@link ScalingPolicy#INTEGER}) to keep the pixels sharp. A change is requested at once; the
 * platform applies it at the next frame boundary, and reduces or replaces what it cannot apply. The CRT is offered by
 * {@link #enableCrt(RenderBackend)} (on the GPU with LWJGL, on the CPU with AWT), off at first and at the engine's
 * default look; switching it on adds {@link OutputFilter#CRT} to the display request, and a parameter goes to the
 * renderer at once. Shared by the games of the showcase; runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class DisplayOptions
{
    /** Parameter of the CRT: strength of the scanlines. */
    public static final int CRT_SCANLINE = 0;
    /** Parameter of the CRT: strength of the aperture grille. */
    public static final int CRT_MASK = 1;
    /** Parameter of the CRT: curvature. */
    public static final int CRT_CURVATURE = 2;
    /** Parameter of the CRT: darkness of the corners. */
    public static final int CRT_VIGNETTE = 3;
    /** Window scale of the first start: twice the logical frame. */
    public static final int DEFAULT_SCALE = 2;
    /** Label of the resolution in a full window, which covers the desktop. */
    private static final String DESKTOP = "DESKTOP";
    /** Separator of a width and a height in a label. */
    private static final String BY = "X";
    /** Label of the CRT on. */
    private static final String ON = "ON";
    /** Label of the CRT off. */
    private static final String OFF = "OFF";

    /**
     * Returns the display request of the first start: a window twice the logical frame.
     *
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @return The request, given to the platform when it is created.
     */
    public static DisplayRequest initialRequest(int width, int height)
    {
        return initialRequest(ScreenMode.WINDOWED, width, height);
    }

    /**
     * Returns the display request of the first start in a screen mode, the window twice the logical frame: on Android
     * a full window, the system bars hidden (ADR-0145).
     *
     * @param screen The screen mode of the first start.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @return The request, given to the platform when it is created.
     */
    public static DisplayRequest initialRequest(ScreenMode screen, int width, int height)
    {
        return request(screen,
                       null,
                       new WindowSize(width * DEFAULT_SCALE, height * DEFAULT_SCALE),
                       Collections.emptyList());
    }

    /**
     * Creates a request scaled by whole factors.
     *
     * @param screen The screen mode.
     * @param mode The display mode, {@code null} to keep the current one.
     * @param window The window size.
     * @param filters The output filters, in order.
     * @return The request.
     */
    private static DisplayRequest request(ScreenMode screen,
                                          DisplayMode mode,
                                          WindowSize window,
                                          List<OutputFilter> filters)
    {
        return new DisplayRequest(screen, mode, window, ScalingPolicy.INTEGER, filters);
    }

    /**
     * Returns the label of a size.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The label, such as {@code 1280X720}.
     */
    private static String label(int width, int height)
    {
        return width + BY + height;
    }

    /** The platform. */
    private final Platform platform;
    /** The logical frame width, in pixels. */
    private final int width;
    /** The logical frame height, in pixels. */
    private final int height;
    /** Supported screen modes. */
    private final List<ScreenMode> screens = new ArrayList<>();
    /** Labels of the supported screen modes. */
    private final List<String> screenLabels = new ArrayList<>();
    /** Window sizes. */
    private final List<WindowSize> windows = new ArrayList<>();
    /** Labels of the window sizes. */
    private final List<String> windowLabels = new ArrayList<>();
    /** Display modes, one per size, largest first. */
    private final List<DisplayMode> modes = new ArrayList<>();
    /** Labels of the display modes. */
    private final List<String> modeLabels = new ArrayList<>();
    /** Index of the screen mode. */
    private int screen;
    /** Index of the window size. */
    private int window;
    /** Index of the display mode. */
    private int mode;
    /** The CRT choices, {@code null} until {@link #enableCrt(RenderBackend)}. */
    private CrtOptions crt;

    /**
     * Lists the choices of a platform; the current choice is the initial request: its screen mode, the first one
     * supported if it is not, and a window twice the logical frame.
     *
     * @param platform The platform.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     */
    public DisplayOptions(Platform platform, int width, int height)
    {
        this.platform = platform;
        this.width = width;
        this.height = height;
        for (final ScreenMode candidate : ScreenMode.values())
        {
            if (platform.isSupported(candidate))
            {
                screens.add(candidate);
                screenLabels.add(candidate.name().replace('_', ' '));
            }
        }
        listModes(platform.getDisplayModes());
        final DisplayMode largest = modes.get(0);
        for (int scale = 1; scale == 1 || fits(largest, scale); scale++)
        {
            windows.add(new WindowSize(width * scale, height * scale));
            windowLabels.add(label(width * scale, height * scale));
        }
        window = Math.min(DEFAULT_SCALE, windows.size()) - 1;
        screen = Math.max(0, screens.indexOf(platform.getEffectiveResult().requested().screenMode()));
    }

    /**
     * Tells whether a window of the logical frame scaled by a factor fits in a display mode.
     *
     * @param mode The display mode.
     * @param scale The scale.
     * @return {@code true} if it fits.
     */
    private boolean fits(DisplayMode mode, int scale)
    {
        return width * scale <= mode.width() && height * scale <= mode.height();
    }

    /**
     * Keeps one display mode per size, largest first, with any refresh rate and depth.
     *
     * @param available The display modes of the platform.
     */
    private void listModes(List<DisplayMode> available)
    {
        final Set<DisplayMode> sizes = new LinkedHashSet<>();
        for (final DisplayMode candidate : available)
        {
            sizes.add(new DisplayMode(candidate.width(), candidate.height(), DisplayMode.UNKNOWN, DisplayMode.UNKNOWN));
        }
        modes.addAll(sizes);
        modes.sort((a, b) -> Integer.compare(b.width() * b.height(), a.width() * a.height()));
        for (final DisplayMode size : modes)
        {
            modeLabels.add(label(size.width(), size.height()));
        }
    }

    /**
     * Changes the screen mode and requests it.
     *
     * @param step {@code 1} for the next mode, {@code -1} for the previous one.
     */
    public void cycleScreen(int step)
    {
        screen = Math.floorMod(screen + step, screens.size());
        apply();
    }

    /**
     * Changes the resolution of the current screen mode and requests it; nothing in a full window.
     *
     * @param step {@code 1} for the next resolution, {@code -1} for the previous one.
     */
    public void cycleResolution(int step)
    {
        final ScreenMode current = screens.get(screen);
        if (current == ScreenMode.WINDOWED)
        {
            window = Math.floorMod(window + step, windows.size());
        }
        else if (current == ScreenMode.FULL_SCREEN)
        {
            mode = Math.floorMod(mode + step, modes.size());
        }
        apply();
    }

    /**
     * Requests the current choices from the platform.
     */
    private void apply()
    {
        final ScreenMode current = screens.get(screen);
        final DisplayMode displayMode = current == ScreenMode.FULL_SCREEN ? modes.get(mode) : null;
        final List<OutputFilter> filters = crt != null && crt.isOn() ? List.of(OutputFilter.CRT) : List.of();
        platform.apply(request(current, displayMode, windows.get(window), filters));
    }

    /**
     * Offers the standard CRT (ADR-0138, ADR-0143): its choices are listed
     * by {@link #hasCrt()}, off and at the default values.
     *
     * @param renderer The renderer given the values of the parameters.
     */
    public void enableCrt(RenderBackend renderer)
    {
        crt = new CrtOptions(renderer);
    }

    /**
     * Tells whether the CRT is offered.
     *
     * @return {@code true} after {@link #enableCrt(RenderBackend)}.
     */
    public boolean hasCrt()
    {
        return crt != null;
    }

    /**
     * Tells whether the CRT is on.
     *
     * @return {@code true} if on, {@code false} if off or not offered.
     */
    public boolean isCrtOn()
    {
        return crt != null && crt.isOn();
    }

    /**
     * Switches the CRT on or off and requests it; nothing when it is not offered.
     */
    public void toggleCrt()
    {
        if (crt != null)
        {
            crt.toggle();
            apply();
        }
    }

    /**
     * Returns the label of the CRT.
     *
     * @return {@code ON} or {@code OFF}.
     */
    public String getCrtLabel()
    {
        return isCrtOn() ? ON : OFF;
    }

    /**
     * Changes a parameter of the CRT, at once; nothing when it is not offered.
     *
     * @param parameter The parameter: {@link #CRT_SCANLINE}, {@link #CRT_MASK}, {@link #CRT_CURVATURE} or
     *            {@link #CRT_VIGNETTE}.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     */
    public void cycleCrtParameter(int parameter, int step)
    {
        if (crt != null)
        {
            crt.cycle(parameter, step);
        }
    }

    /**
     * Returns the label of a parameter of the CRT.
     *
     * @param parameter The parameter, as for {@link #cycleCrtParameter(int, int)}.
     * @return The value as a percentage, such as {@code 30%}; empty when the CRT is not offered.
     */
    public String getCrtParameterLabel(int parameter)
    {
        return crt == null ? "" : crt.getLabel(parameter);
    }

    /**
     * Tells whether the resolution can be chosen in the current screen mode.
     *
     * @return {@code false} in a full window.
     */
    public boolean hasResolution()
    {
        return screens.get(screen) != ScreenMode.FULL_WINDOW;
    }

    /**
     * Returns the label of the screen mode.
     *
     * @return The label, such as {@code FULL SCREEN}.
     */
    public String getScreenLabel()
    {
        return screenLabels.get(screen);
    }

    /**
     * Returns the label of the resolution.
     *
     * @return The window size in a window, the display mode in full screen, {@code DESKTOP} in a full window.
     */
    public String getResolutionLabel()
    {
        return switch (screens.get(screen))
        {
            case WINDOWED -> windowLabels.get(window);
            case FULL_SCREEN -> modeLabels.get(mode);
            case FULL_WINDOW -> DESKTOP;
        };
    }
}
