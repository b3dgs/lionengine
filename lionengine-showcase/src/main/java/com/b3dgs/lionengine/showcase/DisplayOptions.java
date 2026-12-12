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
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.b3dgs.lionengine.JsonWriter;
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
 * logical frame and fit the largest display mode, and its display modes by size and refresh rate, the largest size
 * first and the fastest rate first for a size, labeled as {@code 1920X1080@60}. The frame is
 * scaled with the policy of the request the platform was created with, kept by every later request: on the desktop by
 * whole factors ({@link ScalingPolicy#INTEGER}) to keep the pixels sharp, on a phone or a tablet at the largest scale
 * that keeps its aspect ({@link ScalingPolicy#FIT}), so that it fills the screen in either orientation (ADR-0317). A
 * change is requested at once; the platform applies it at the next frame boundary, and reduces or replaces what it
 * cannot apply. The CRT is offered by
 * {@link #enableCrt(RenderBackend)} (on the GPU with LWJGL, on the CPU with AWT), off at first and at the engine's
 * default look; switching it on adds {@link OutputFilter#CRT} to the display request, and a parameter goes to the
 * renderer at once. The choices are kept in the settings file of a game as the object {@code display}
 * ({@link #write(JsonWriter)}, {@link #read(SettingsReader)}, ADR-0193). Shared by the games of the showcase; runtime
 * thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class DisplayOptions implements SettingsContent
{
    /** Parameter of the CRT: strength of the scanlines. */
    public static final int CRT_SCANLINE = 0;
    /** Parameter of the CRT: strength of the aperture grille. */
    public static final int CRT_MASK = 1;
    /** Parameter of the CRT: curvature. */
    public static final int CRT_CURVATURE = 2;
    /** Parameter of the CRT: darkness of the corners. */
    public static final int CRT_VIGNETTE = 3;
    /** Window scale of a window chosen after a first start in a full window: twice the logical frame. */
    public static final int DEFAULT_SCALE = 2;
    /** Key of the text of the resolution in a full window, which covers the desktop. */
    public static final String KEY_DESKTOP = "display.desktop";
    /** Key of the text of a value on. */
    public static final String KEY_ON = "value.on";
    /** Key of the text of a value off. */
    public static final String KEY_OFF = "value.off";
    /** Start of the key of the text of a screen mode, followed by its name in small letters. */
    public static final String KEY_SCREEN = "display.";
    /** Separator of a width and a height in a label. */
    private static final String BY = "X";
    /** Separator of a size and a refresh rate in a label. */
    private static final char AT = '@';
    /** Member of the settings file: the object of the display options. */
    private static final String MEMBER_DISPLAY = "display";
    /** Member of the settings file: the screen mode, by its name. */
    private static final String MEMBER_SCREEN = "screen";
    /** Member of the settings file: the width of the window, in pixels. */
    private static final String MEMBER_WINDOW_WIDTH = "windowWidth";
    /** Member of the settings file: the height of the window, in pixels. */
    private static final String MEMBER_WINDOW_HEIGHT = "windowHeight";
    /** Member of the settings file: the width of the display mode of the full screen, in pixels. */
    private static final String MEMBER_MODE_WIDTH = "modeWidth";
    /** Member of the settings file: the height of the display mode of the full screen, in pixels. */
    private static final String MEMBER_MODE_HEIGHT = "modeHeight";
    /** Member of the settings file: the refresh rate of the display mode of the full screen, in hertz. */
    private static final String MEMBER_MODE_RATE = "modeRate";
    /** Largest size read from a settings file, in pixels. */
    private static final int MAX_SIZE = 65_536;
    /** Largest refresh rate read from a settings file, in hertz. */
    private static final int MAX_RATE = 1_000;

    /**
     * Returns the display request of the first start on the desktop ({@link DesktopLauncher}): a full window, which
     * covers the desktop at its size and refresh rate, scaled by whole factors ({@link ScalingPolicy#INTEGER}), with a
     * window twice the logical frame for a later choice of a window. The settings file of the game, read before the
     * platform starts, replaces it with the choice it holds (ADR-0378).
     *
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @return The request, given to the platform when it is created.
     */
    public static DisplayRequest desktopRequest(int width, int height)
    {
        return new DisplayRequest(ScreenMode.FULL_WINDOW,
                                  null,
                                  window(width, height),
                                  ScalingPolicy.INTEGER,
                                  Collections.emptyList());
    }

    /**
     * Returns the display request of a start in a window twice the logical frame, scaled by whole factors
     * ({@link ScalingPolicy#INTEGER}), as the tests of the games start on a fake monitor.
     *
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @return The request, given to the platform when it is created.
     */
    public static DisplayRequest initialRequest(int width, int height)
    {
        return new DisplayRequest(ScreenMode.WINDOWED,
                                  null,
                                  window(width, height),
                                  ScalingPolicy.INTEGER,
                                  Collections.emptyList());
    }

    /**
     * Returns the display request of the first start on a device whose screen the game fills, such as a phone or a
     * tablet: on Android a full window, the system bars hidden (ADR-0145), the window size twice the logical frame for
     * a later return to a window. The frame is scaled at the largest scale that keeps its aspect
     * ({@link ScalingPolicy#FIT}, ADR-0317): a whole factor would leave it at its own size on a screen less than twice
     * its size on one side, such as a phone held upright or a half of a split screen.
     *
     * @param screen The screen mode of the first start.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @return The request, given to the platform when it is created.
     */
    public static DisplayRequest initialRequest(ScreenMode screen, int width, int height)
    {
        return new DisplayRequest(screen, null, window(width, height), ScalingPolicy.FIT, Collections.emptyList());
    }

    /**
     * Returns the window size of the first start.
     *
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @return The window twice the logical frame.
     */
    private static WindowSize window(int width, int height)
    {
        return new WindowSize(width * DEFAULT_SCALE, height * DEFAULT_SCALE);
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

    /**
     * Returns the label of a display mode: its size and its refresh rate when it is known.
     *
     * @param mode The display mode.
     * @return The label, such as {@code 1920X1080@60}, or {@code 1920X1080} when the rate is unknown.
     */
    static String label(DisplayMode mode)
    {
        final String size = label(mode.width(), mode.height());
        return mode.isRefreshRateKnown() ? size + AT + mode.refreshRate() : size;
    }

    /** The platform. */
    private final Platform platform;
    /** The logical frame width, in pixels. */
    private final int width;
    /** The logical frame height, in pixels. */
    private final int height;
    /** Supported screen modes. */
    private final List<ScreenMode> screens = new ArrayList<>();
    /** Keys of the texts of the supported screen modes. */
    private final List<String> screenKeys = new ArrayList<>();
    /** Window sizes. */
    private final List<WindowSize> windows = new ArrayList<>();
    /** Labels of the window sizes. */
    private final List<String> windowLabels = new ArrayList<>();
    /** Display modes, one per size and refresh rate, largest size first, fastest rate first. */
    private final List<DisplayMode> modes = new ArrayList<>();
    /** Labels of the display modes. */
    private final List<String> modeLabels = new ArrayList<>();
    /** Index of the screen mode. */
    private int screen;
    /** Index of the window size. */
    private int window;
    /** Index of the display mode. */
    private int mode;
    /** The scaling policy of the request the platform was created with, kept by every request. */
    private final ScalingPolicy scaling;
    /** The CRT choices, kept from the start so that a settings file can set them before the CRT is offered. */
    private final CrtOptions crt = new CrtOptions();
    /** Whether the CRT is offered, after {@link #enableCrt(RenderBackend)}. */
    private boolean crtOffered;

    /**
     * Lists the choices of a platform; the current choice is the initial request: its screen mode, the first one
     * supported if it is not, and a window twice the logical frame; its scaling policy is kept by every request.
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
                screenKeys.add(KEY_SCREEN + candidate.name().toLowerCase(Locale.ROOT));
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
        final DisplayRequest requested = platform.getEffectiveResult().requested();
        screen = Math.max(0, screens.indexOf(requested.screenMode()));
        scaling = requested.scalingPolicy();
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
     * Keeps one display mode per size and refresh rate, with any depth: the largest size first, then the widest, then
     * the fastest rate.
     *
     * @param available The display modes of the platform.
     */
    private void listModes(List<DisplayMode> available)
    {
        final Set<DisplayMode> distinct = new LinkedHashSet<>();
        for (final DisplayMode candidate : available)
        {
            distinct.add(new DisplayMode(candidate.width(),
                                         candidate.height(),
                                         candidate.refreshRate(),
                                         DisplayMode.UNKNOWN));
        }
        modes.addAll(distinct);
        modes.sort(Comparator.comparingInt((DisplayMode a) -> a.width() * a.height())
                             .thenComparingInt(DisplayMode::width)
                             .thenComparingInt(DisplayMode::refreshRate)
                             .reversed());
        for (final DisplayMode displayMode : modes)
        {
            modeLabels.add(label(displayMode));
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
        final List<OutputFilter> filters = isCrtOn() ? List.of(OutputFilter.CRT) : List.of();
        platform.apply(new DisplayRequest(current, displayMode, windows.get(window), scaling, filters));
    }

    /**
     * Offers the standard CRT (ADR-0138, ADR-0143): its choices are listed by {@link #hasCrt()}, off and at the default
     * values, or as a settings file read before this call set them; the CRT is requested at once when they say it is
     * on.
     *
     * @param renderer The renderer given the values of the parameters.
     */
    public void enableCrt(RenderBackend renderer)
    {
        crt.attach(renderer);
        crtOffered = true;
        if (crt.isOn())
        {
            apply();
        }
    }

    /**
     * Tells whether the CRT is offered.
     *
     * @return {@code true} after {@link #enableCrt(RenderBackend)}.
     */
    public boolean hasCrt()
    {
        return crtOffered;
    }

    /**
     * Tells whether the CRT is on.
     *
     * @return {@code true} if on, {@code false} if off or not offered.
     */
    public boolean isCrtOn()
    {
        return crtOffered && crt.isOn();
    }

    /**
     * Switches the CRT on or off and requests it; nothing when it is not offered.
     */
    public void toggleCrt()
    {
        if (crtOffered)
        {
            crt.toggle();
            apply();
        }
    }

    /**
     * Returns the label of the CRT, in the language of the player.
     *
     * @param strings The texts of the game.
     * @return The text of {@value #KEY_ON} or {@value #KEY_OFF}.
     */
    public String getCrtLabel(GameStrings strings)
    {
        return strings.get(isCrtOn() ? KEY_ON : KEY_OFF);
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
        if (crtOffered)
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
        return crtOffered ? crt.getLabel(parameter) : "";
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
     * Returns the label of the screen mode, in the language of the player.
     *
     * @param strings The texts of the game.
     * @return The text of {@value #KEY_SCREEN} and the name of the mode in small letters, such as
     *         {@code display.full_screen}.
     */
    public String getScreenLabel(GameStrings strings)
    {
        return strings.get(screenKeys.get(screen));
    }

    /**
     * Returns the label of the resolution.
     *
     * @param strings The texts of the game.
     * @return The window size in a window, such as {@code 1280X720}, the display mode with its refresh rate in full
     *         screen, such as {@code 1280X720@60}, the text of
     *         {@value #KEY_DESKTOP} in a full window.
     */
    public String getResolutionLabel(GameStrings strings)
    {
        return switch (screens.get(screen))
        {
            case WINDOWED -> windowLabels.get(window);
            case FULL_SCREEN -> modeLabels.get(mode);
            case FULL_WINDOW -> strings.get(KEY_DESKTOP);
        };
    }

    /**
     * Writes the choices as the object {@code display}: the screen mode by its name, the size of the window, the size
     * and the refresh rate of the display mode of the full screen, then the CRT. Both are kept whatever the screen
     * mode is.
     *
     * @param writer The writer, inside the object of a settings file.
     */
    @Override
    public void write(JsonWriter writer)
    {
        final WindowSize size = windows.get(window);
        final DisplayMode displayMode = modes.get(mode);
        writer.name(MEMBER_DISPLAY)
              .beginObject()
              .name(MEMBER_SCREEN)
              .value(screens.get(screen).name())
              .name(MEMBER_WINDOW_WIDTH)
              .value(size.width())
              .name(MEMBER_WINDOW_HEIGHT)
              .value(size.height())
              .name(MEMBER_MODE_WIDTH)
              .value(displayMode.width())
              .name(MEMBER_MODE_HEIGHT)
              .value(displayMode.height())
              .name(MEMBER_MODE_RATE)
              .value(displayMode.refreshRate());
        crt.write(writer);
        writer.endObject();
    }

    /**
     * Takes the choices of the object {@code display} of a settings file and requests them from the platform when they
     * differ from the current ones. A screen mode the platform does not support, a window size that is not one of the
     * sizes listed (a display smaller than the one of the file) and a display mode that is not one of the platform
     * keep the current choice, with a warning; so does a CRT value outside its range. The CRT is requested once
     * {@link #enableCrt(RenderBackend)} offers it.
     *
     * @param parent The reader of the settings file.
     */
    @Override
    public void read(SettingsReader parent)
    {
        final SettingsReader reader = parent.getObject(MEMBER_DISPLAY);
        final int[] before = {screen, window, mode};
        final boolean crtWasOn = isCrtOn();
        screen = readScreen(reader);
        window = readWindow(reader);
        mode = readMode(reader);
        crt.read(reader);
        final boolean moved = screen != before[0] || window != before[1] || mode != before[2];
        if (moved || isCrtOn() != crtWasOn)
        {
            apply();
        }
    }

    /**
     * Reads the screen mode.
     *
     * @param reader The reader of the object {@code display}.
     * @return The index of the screen mode, the current one if the file does not name a supported mode.
     */
    private int readScreen(SettingsReader reader)
    {
        final ScreenMode wanted = reader.getEnum(MEMBER_SCREEN, ScreenMode.class, screens.get(screen));
        int index = screens.indexOf(wanted);
        if (index < 0)
        {
            reader.notOffered(MEMBER_SCREEN);
            index = screen;
        }
        return index;
    }

    /**
     * Reads the size of the window.
     *
     * @param reader The reader of the object {@code display}.
     * @return The index of the window size, the current one if the file does not name a size of the list.
     */
    private int readWindow(SettingsReader reader)
    {
        final WindowSize current = windows.get(window);
        final int wantedWidth = reader.getInt(MEMBER_WINDOW_WIDTH, current.width(), 1, MAX_SIZE);
        final int wantedHeight = reader.getInt(MEMBER_WINDOW_HEIGHT, current.height(), 1, MAX_SIZE);
        int index = windows.indexOf(new WindowSize(wantedWidth, wantedHeight));
        if (index < 0)
        {
            reader.notOffered(MEMBER_WINDOW_WIDTH);
            index = window;
        }
        return index;
    }

    /**
     * Reads the size and the refresh rate of the display mode of the full screen.
     *
     * @param reader The reader of the object {@code display}.
     * @return The index of the display mode, the current one if the file does not name a mode of the platform.
     */
    private int readMode(SettingsReader reader)
    {
        final DisplayMode current = modes.get(mode);
        final int wantedWidth = reader.getInt(MEMBER_MODE_WIDTH, current.width(), 1, MAX_SIZE);
        final int wantedHeight = reader.getInt(MEMBER_MODE_HEIGHT, current.height(), 1, MAX_SIZE);
        final int wantedRate = reader.getInt(MEMBER_MODE_RATE, current.refreshRate(), 0, MAX_RATE);
        int index = modes.indexOf(new DisplayMode(wantedWidth, wantedHeight, wantedRate, DisplayMode.UNKNOWN));
        if (index < 0)
        {
            reader.notOffered(MEMBER_MODE_WIDTH);
            index = mode;
        }
        return index;
    }
}
