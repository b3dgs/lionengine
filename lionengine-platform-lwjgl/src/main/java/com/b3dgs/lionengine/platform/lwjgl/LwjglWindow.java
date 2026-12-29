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

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Window of the LWJGL platform: a GLFW window and its OpenGL context, realizing the screen modes, the display mode and
 * the window size in device pixels (ADR-0043, ADR-0060, ADR-0061, ADR-0102, ADR-0124, ADR-0127).
 *
 * <p>
 * GLFW places windows in screen coordinates and gives the framebuffer in device pixels; their ratio, measured when the
 * window opens at the desktop mode and again once it is shown, is the scale of each axis ({@code 2} on a Retina screen
 * of macOS, {@code 1} elsewhere). A size in device pixels is divided by it, rounded. The scale of the cursor is
 * measured again at each realization: macOS sets another video mode than the desktop one at a scale of {@code 1}
 * (ADR-0572). {@code WINDOWED}:
 * a decorated window of the effective window size, centered in the work area of the primary monitor.
 * {@code FULL_WINDOW}: an undecorated window covering the primary monitor. {@code FULL_SCREEN}: the window made full
 * screen on the primary monitor at the target video mode, which GLFW sets on the monitor; leaving it, and closing the
 * window while in it, takes the window back from the monitor, which GLFW gives its previous video mode back. The
 * largest content of a {@code WINDOWED} window is the work area less the decorations, in device pixels. After each
 * realization the video mode of the monitor is read back, so that the result reports the mode in effect. It holds the
 * input of the window ({@link LwjglInput}), whose cursor positions it scales. Runtime thread only.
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
    static final long NONE = 0L;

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
    /** Title and icon of the window. */
    private final LwjglAppearance appearance = new LwjglAppearance();
    /** Cursor of the window. */
    private final LwjglCursor cursor = new LwjglCursor();
    /** Capture of the pointer to the window. */
    private final LwjglPointerCapture capture = new LwjglPointerCapture();
    /** Text entry. */
    private final LwjglTextEntry textEntry = new LwjglTextEntry();
    /** Clipboard of the system. */
    private final LwjglClipboard clipboard;
    /** Monitor position and work area, in screen coordinates. */
    private final int[] area;
    /** Video mode of the primary monitor when the platform was created, its size in device pixels. */
    private final DisplayMode monitor;
    /** Decorations of the window, in screen coordinates. */
    private final int[] frame = new int[FRAME_LENGTH];
    /** Scratch size. */
    private final int[] size = new int[2];
    /** Context of the window. */
    private final LwjglContext context;
    /** Input of the window, given its scale when it opens. */
    private final LwjglInput input = new LwjglInput(capture);
    /** Thread that created the window, the only one that may open it: GLFW is used on one thread. */
    private final Thread owner = Thread.currentThread();
    /** Window, {@link #NONE} until opened and once closed. */
    private long handle;
    /** Device pixels per screen coordinate, horizontally. */
    private double scaleX = 1.0;
    /** Device pixels per screen coordinate, vertically. */
    private double scaleY = 1.0;
    /** Device pixels per screen coordinate in the video mode in effect, horizontally. */
    private double currentScaleX = 1.0;
    /** Device pixels per screen coordinate in the video mode in effect, vertically. */
    private double currentScaleY = 1.0;
    /** Screen mode realized. */
    private ScreenMode screenMode = ScreenMode.WINDOWED;
    /** Content size of the {@code WINDOWED} window, in device pixels. */
    private WindowSize content;
    /** Video mode set in {@code FULL_SCREEN}, {@code null} outside it. */
    private DisplayMode fullScreen;

    /**
     * Creates the window of a monitor; it is opened by
     * {@link #open(ScreenMode, DisplayMode, WindowSize, Glfw.Receiver)}.
     *
     * @param glfw GLFW.
     * @param area The monitor position and work area, in screen coordinates (see {@link #AREA_LENGTH}).
     * @param monitor The video mode of the primary monitor.
     * @param logSink The log sink of the platform, given by the context.
     */
    LwjglWindow(Glfw glfw, int[] area, DisplayMode monitor, LogSink logSink)
    {
        this.glfw = glfw;
        this.area = area.clone();
        this.monitor = monitor;
        context = new LwjglContext(glfw, logSink);
        clipboard = new LwjglClipboard(glfw);
    }

    /**
     * Tells whether the calling thread is the one that created the window, the only one that may open it.
     *
     * @return {@code true} on the thread that created the window.
     */
    boolean isOwnerThread()
    {
        return Thread.currentThread() == owner;
    }

    /**
     * Opens the window, hidden, with its context current on the calling thread, measures its scale and decorations,
     * and realizes a screen mode, a video mode and a window size; {@link #show()} shows it.
     *
     * @param mode The screen mode.
     * @param target The video mode of {@code FULL_SCREEN}, ignored in the other screen modes.
     * @param windowSize The content size of the {@code WINDOWED} window, in device pixels.
     * @param receiver The receiver of its events.
     * @return The video mode of the primary monitor in effect.
     * @throws IllegalStateException If the window or its context cannot be created.
     */
    DisplayMode open(ScreenMode mode, DisplayMode target, WindowSize windowSize, Glfw.Receiver receiver)
    {
        content = windowSize;
        handle = glfw.createWindow(windowSize.width(), windowSize.height(), receiver);
        clipboard.setWindow(handle);
        context.setThread(Thread.currentThread());
        measure();
        scaleX = currentScaleX;
        scaleY = currentScaleY;
        glfw.getFrameSize(handle, frame);
        if (mode == ScreenMode.WINDOWED)
        {
            place();
        }
        else
        {
            change(mode, target);
            measure();
        }
        return glfw.getVideoMode();
    }

    /**
     * Measures the scale of the window in the video mode in effect, and gives it to the input.
     */
    private void measure()
    {
        glfw.getWindowSize(handle, size);
        final int width = size[0];
        final int height = size[1];
        glfw.getFramebufferSize(handle, size);
        currentScaleX = scale(size[0], width);
        currentScaleY = scale(size[1], height);
        input.setScale(currentScaleX, currentScaleY);
    }

    /**
     * Applies the title, the icon, the capture of the pointer and the cursor visibility that changed (the latter once
     * the pointer is released), on the thread that runs the loop; nothing if
     * the window is not open.
     */
    void applyAppearance()
    {
        if (handle != NONE)
        {
            appearance.apply(glfw, handle);
            if (!capture.apply(glfw, handle, cursor.isVisible()))
            {
                cursor.apply(glfw, handle);
            }
        }
    }

    /**
     * Applies the text entry to the open window.
     *
     * @param geometry The presentation geometry.
     */
    void applyText(PresentationGeometry geometry)
    {
        if (textEntry.apply(glfw, handle, geometry, currentScaleX, currentScaleY))
        {
            input.preedit("", 0);
        }
    }

    /**
     * Shows the window and gives it the focus, then measures its scale again and sizes it for a scale that changed:
     * macOS gives a hidden window a scale of {@code 1} on a Retina display when another window was opened before in the
     * process, and the one of the display once it is shown (ADR-0572).
     *
     * @return {@code true} if the scale changed, the largest content too then.
     */
    boolean show()
    {
        glfw.showWindow(handle);
        if (screenMode == ScreenMode.FULL_SCREEN)
        {
            return false;
        }
        measure();
        final boolean changed = Double.compare(currentScaleX, scaleX) != 0
                                || Double.compare(currentScaleY, scaleY) != 0;
        if (changed)
        {
            scaleX = currentScaleX;
            scaleY = currentScaleY;
            change(screenMode, null);
        }
        return changed;
    }

    /**
     * Realizes a screen mode, a video mode and a window size: the decorations and bounds change with the screen mode,
     * the video mode of {@code FULL_SCREEN} when it differs from the one set, and the {@code WINDOWED} window is
     * resized and centered again when its size changes.
     *
     * @param mode The screen mode.
     * @param target The video mode of {@code FULL_SCREEN}, ignored in the other screen modes.
     * @param windowSize The content size of the {@code WINDOWED} window, in device pixels.
     * @return The video mode of the primary monitor in effect.
     */
    DisplayMode realize(ScreenMode mode, DisplayMode target, WindowSize windowSize)
    {
        final boolean resized = !windowSize.equals(content);
        content = windowSize;
        if (mode != screenMode)
        {
            change(mode, target);
        }
        else if (mode == ScreenMode.FULL_SCREEN && !target.equals(fullScreen))
        {
            enter(target);
        }
        else if (resized && mode == ScreenMode.WINDOWED)
        {
            place();
        }
        measure();
        return glfw.getVideoMode();
    }

    /**
     * Changes the screen mode of the open window.
     *
     * @param mode The new screen mode.
     * @param target The video mode of {@code FULL_SCREEN}.
     */
    private void change(ScreenMode mode, DisplayMode target)
    {
        switch (mode)
        {
            case FULL_SCREEN -> enter(target);
            case FULL_WINDOW -> cover();
            default ->
            {
                glfw.setDecorated(handle, true);
                place();
            }
        }
        screenMode = mode;
    }

    /**
     * Covers the primary monitor with the window, undecorated.
     */
    private void cover()
    {
        glfw.setDecorated(handle, false);
        bounds(area[MONITOR_X],
               area[MONITOR_Y],
               toUnits(monitor.width(), scaleX),
               toUnits(monitor.height(), scaleY));
    }

    /**
     * Makes the window full screen on the primary monitor at a video mode.
     *
     * @param target The video mode.
     */
    private void enter(DisplayMode target)
    {
        glfw.setFullScreen(handle, target);
        fullScreen = target;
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
        bounds(x, y, width, height);
    }

    /**
     * Places the window, taking it back from the monitor if it is full screen.
     *
     * @param x The content x in screen coordinates.
     * @param y The content y in screen coordinates.
     * @param width The content width in screen coordinates.
     * @param height The content height in screen coordinates.
     */
    private void bounds(int x, int y, int width, int height)
    {
        if (fullScreen == null)
        {
            glfw.setWindowBounds(handle, x, y, width, height);
        }
        else
        {
            glfw.setWindowed(handle, x, y, width, height);
            fullScreen = null;
        }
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
     * Destroys the window and its context, first taking it back from the monitor if it is full screen, so that the
     * monitor gets its previous video mode back; does nothing if it is not open.
     */
    void close()
    {
        if (handle != NONE)
        {
            if (fullScreen != null)
            {
                place();
                screenMode = ScreenMode.WINDOWED;
            }
            context.setThread(null);
            glfw.destroyWindow(handle);
            handle = NONE;
            clipboard.setWindow(NONE);
        }
    }

    /**
     * Returns the input of the window, which converts the cursor positions with its scale.
     *
     * @return The input.
     */
    LwjglInput getInput()
    {
        return input;
    }

    /**
     * Returns a capability of the window: its {@link GlContext}, its {@link WindowAppearance}, its
     * {@link SystemCursor}, its {@link PointerCapture}, its {@link TextEntry} or its
     * {@link Clipboard}.
     *
     * @param <T> The capability type.
     * @param type The capability type.
     * @return The capability, {@code null} for another type.
     */
    <T> T getCapability(Class<T> type)
    {
        final T capability;
        if (GlContext.class.equals(type))
        {
            capability = type.cast(context);
        }
        else if (WindowAppearance.class.equals(type))
        {
            capability = type.cast(appearance);
        }
        else if (SystemCursor.class.equals(type))
        {
            capability = type.cast(cursor);
        }
        else if (PointerCapture.class.equals(type))
        {
            capability = type.cast(capture);
        }
        else if (TextEntry.class.equals(type))
        {
            capability = type.cast(textEntry);
        }
        else if (Clipboard.class.equals(type))
        {
            capability = type.cast(clipboard);
        }
        else
        {
            capability = null;
        }
        return capability;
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
