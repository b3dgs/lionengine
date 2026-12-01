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

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Window of the LWJGL platform: a GLFW window and its OpenGL context, realizing the screen modes and the window size in
 * device pixels (ADR-0043, ADR-0060, ADR-0102, ADR-0124).
 *
 * <p>
 * GLFW places windows in screen coordinates and gives the framebuffer in device pixels; their ratio, measured when the
 * window opens, is the scale of each axis ({@code 2} on a Retina screen of macOS, {@code 1} elsewhere). A content size
 * in device pixels is divided by it, rounded. {@code WINDOWED}: a decorated window of the effective window size,
 * centered in the work area of the primary monitor. {@code FULL_WINDOW}: an undecorated window covering the primary
 * monitor. The largest content of a {@code WINDOWED} window is the work area less the decorations, in device pixels.
 * Runtime thread only.
 * </p>
 */
final class LwjglWindow
{
    /** Index of the monitor x in the area array. */
    static final int MONITOR_X = 0;
    /** Index of the monitor y in the area array. */
    static final int MONITOR_Y = 1;
    /** Index of the work area x in the area array. */
    static final int WORK_X = 2;
    /** Index of the work area y in the area array. */
    static final int WORK_Y = 3;
    /** Index of the work area width in the area array. */
    static final int WORK_WIDTH = 4;
    /** Index of the work area height in the area array. */
    static final int WORK_HEIGHT = 5;
    /** Length of the area array. */
    static final int AREA_LENGTH = 6;
    /** Index of the left decoration in the frame array. */
    static final int LEFT = 0;
    /** Index of the top decoration in the frame array. */
    static final int TOP = 1;
    /** Index of the right decoration in the frame array. */
    static final int RIGHT = 2;
    /** Index of the bottom decoration in the frame array. */
    static final int BOTTOM = 3;
    /** Length of the frame array. */
    static final int FRAME_LENGTH = 4;
    /** No window. */
    private static final long NONE = 0L;

    /**
     * Converts a size in device pixels to screen coordinates.
     *
     * @param pixels The size in device pixels.
     * @param scale The device pixels per screen coordinate.
     * @return The size in screen coordinates, rounded, at least {@code 1}.
     */
    static int toUnits(int pixels, double scale)
    {
        return Math.max(1, (int) Math.round(pixels / scale));
    }

    /**
     * Computes the largest content of a {@code WINDOWED} window on one axis.
     *
     * @param work The work area size in screen coordinates.
     * @param decorations The size of the decorations on that axis in screen coordinates.
     * @param scale The device pixels per screen coordinate.
     * @return The largest content in device pixels, at least {@code 1}.
     */
    static int getMaxContent(int work, int decorations, double scale)
    {
        return Math.max(1, (int) Math.floor((work - decorations) * scale));
    }

    /**
     * Computes the ratio of a size in device pixels to the same size in screen coordinates.
     *
     * @param pixels The size in device pixels.
     * @param units The size in screen coordinates.
     * @return The scale, {@code 1} for an empty size.
     */
    private static double scale(int pixels, int units)
    {
        if (units <= 0 || pixels <= 0)
        {
            return 1.0;
        }
        return pixels / (double) units;
    }

    /** GLFW. */
    private final Glfw glfw;
    /** Monitor position and work area, in screen coordinates. */
    private final int[] area;
    /** Video mode of the primary monitor, its size in screen coordinates. */
    private final DisplayMode monitor;
    /** Decorations of the window, in screen coordinates. */
    private final int[] frame = new int[FRAME_LENGTH];
    /** Scratch size. */
    private final int[] size = new int[2];
    /** Context of the window. */
    private final LwjglContext context;
    /** Window, {@link #NONE} until opened and once closed. */
    private long handle;
    /** Device pixels per screen coordinate, horizontally. */
    private double scaleX = 1.0;
    /** Device pixels per screen coordinate, vertically. */
    private double scaleY = 1.0;
    /** Screen mode realized. */
    private ScreenMode screenMode = ScreenMode.WINDOWED;
    /** Content size of the {@code WINDOWED} window, in device pixels. */
    private WindowSize content;

    /**
     * Creates the window of a monitor; it is opened by {@link #open(ScreenMode, WindowSize, Glfw.Receiver)}.
     *
     * @param glfw GLFW.
     * @param area The monitor position and work area, in screen coordinates (see {@link #AREA_LENGTH}).
     * @param monitor The video mode of the primary monitor.
     */
    LwjglWindow(Glfw glfw, int[] area, DisplayMode monitor)
    {
        this.glfw = glfw;
        this.area = area.clone();
        this.monitor = monitor;
        context = new LwjglContext(glfw);
    }

    /**
     * Opens the window, hidden, with its context current on the calling thread, measures its scale and decorations,
     * and realizes a screen mode and a window size; {@link #show()} shows it.
     *
     * @param mode The screen mode, {@code WINDOWED} or {@code FULL_WINDOW}.
     * @param windowSize The content size of the {@code WINDOWED} window, in device pixels.
     * @param receiver The receiver of its events.
     * @throws IllegalStateException If the window or its context cannot be created.
     */
    void open(ScreenMode mode, WindowSize windowSize, Glfw.Receiver receiver)
    {
        content = windowSize;
        handle = glfw.createWindow(windowSize.width(), windowSize.height(), receiver);
        context.setThread(Thread.currentThread());
        glfw.getWindowSize(handle, size);
        final int width = size[0];
        final int height = size[1];
        glfw.getFramebufferSize(handle, size);
        scaleX = scale(size[0], width);
        scaleY = scale(size[1], height);
        glfw.getFrameSize(handle, frame);
        if (mode == ScreenMode.WINDOWED)
        {
            place();
        }
        else
        {
            change(mode);
        }
    }

    /**
     * Shows the window and gives it the focus.
     */
    void show()
    {
        glfw.showWindow(handle);
    }

    /**
     * Realizes a screen mode and a window size: the decorations and bounds change with the screen mode, and the
     * {@code WINDOWED} window is resized and centered again when its size changes.
     *
     * @param mode The screen mode, {@code WINDOWED} or {@code FULL_WINDOW}.
     * @param windowSize The content size of the {@code WINDOWED} window, in device pixels.
     */
    void realize(ScreenMode mode, WindowSize windowSize)
    {
        final boolean resized = !windowSize.equals(content);
        content = windowSize;
        if (mode != screenMode)
        {
            change(mode);
        }
        else if (resized && mode == ScreenMode.WINDOWED)
        {
            place();
        }
    }

    /**
     * Changes the screen mode of the open window.
     *
     * @param mode The new screen mode.
     */
    private void change(ScreenMode mode)
    {
        if (mode == ScreenMode.FULL_WINDOW)
        {
            glfw.setDecorated(handle, false);
            glfw.setWindowBounds(handle, area[MONITOR_X], area[MONITOR_Y], monitor.width(), monitor.height());
        }
        else
        {
            glfw.setDecorated(handle, true);
            place();
        }
        screenMode = mode;
    }

    /**
     * Sizes the {@code WINDOWED} window to its content and centers it in the work area.
     */
    private void place()
    {
        final int width = toUnits(content.width(), scaleX);
        final int height = toUnits(content.height(), scaleY);
        final int outerWidth = width + frame[LEFT] + frame[RIGHT];
        final int outerHeight = height + frame[TOP] + frame[BOTTOM];
        final int x = area[WORK_X] + Math.max(0, (area[WORK_WIDTH] - outerWidth) / 2) + frame[LEFT];
        final int y = area[WORK_Y] + Math.max(0, (area[WORK_HEIGHT] - outerHeight) / 2) + frame[TOP];
        glfw.setWindowBounds(handle, x, y, width, height);
    }

    /**
     * Returns the largest content width of a {@code WINDOWED} window.
     *
     * @return The width in device pixels.
     */
    int getMaxContentWidth()
    {
        return getMaxContent(area[WORK_WIDTH], frame[LEFT] + frame[RIGHT], scaleX);
    }

    /**
     * Returns the largest content height of a {@code WINDOWED} window.
     *
     * @return The height in device pixels.
     */
    int getMaxContentHeight()
    {
        return getMaxContent(area[WORK_HEIGHT], frame[TOP] + frame[BOTTOM], scaleY);
    }

    /**
     * Writes the framebuffer size of the open window.
     *
     * @param surface The array receiving the width and the height in device pixels.
     */
    void getSurface(int[] surface)
    {
        glfw.getFramebufferSize(handle, surface);
    }

    /**
     * Tells whether the player asked to close the window since the last call.
     *
     * @return {@code true} if a close was asked.
     */
    boolean takeCloseRequest()
    {
        return handle != NONE && glfw.takeCloseRequest(handle);
    }

    /**
     * Shows the frame drawn in the back buffer.
     */
    void swap()
    {
        glfw.swapBuffers(handle);
    }

    /**
     * Destroys the window and its context; does nothing if it is not open.
     */
    void close()
    {
        if (handle != NONE)
        {
            context.setThread(null);
            glfw.destroyWindow(handle);
            handle = NONE;
        }
    }

    /**
     * Returns the context capability of the window.
     *
     * @return The context.
     */
    GlContext getContext()
    {
        return context;
    }

    /**
     * Returns the GLFW window, for the platform tests.
     *
     * @return The window, {@code 0} when not open.
     */
    long getHandle()
    {
        return handle;
    }
}
