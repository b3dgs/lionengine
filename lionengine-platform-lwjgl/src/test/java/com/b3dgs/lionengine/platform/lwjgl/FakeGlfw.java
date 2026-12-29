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

import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.render.opengl.FakeGl;
import com.b3dgs.lionengine.render.opengl.Gl;

/**
 * Fake {@link Glfw} without natives, for the tests of the platform (ADR-0045, ADR-0124).
 *
 * <p>
 * A monitor of 1920 by 1080 at 60 Hz with a work area of 1920 by 1040 under a task bar of 40, unless set otherwise,
 * listing that video mode only unless set otherwise; a window whose framebuffer is its size times the scale ({@code 1}
 * by default); decorations of the frame size while decorated. Full screen sets the requested video mode on the monitor
 * unless the change is refused, and the previous one comes back when the window leaves full screen or is destroyed, as
 * GLFW does. A test resizes the framebuffer and calls the receiver as GLFW would during a poll, requests a close, makes
 * the initialization or the window creation fail, and runs an action at each poll.
 * </p>
 */
final class FakeGlfw implements Glfw
{
    /** Window handle. */
    static final long WINDOW = 7L;
    /** Monitor width. */
    static final int MONITOR_WIDTH = 1920;
    /** Monitor height. */
    static final int MONITOR_HEIGHT = 1080;
    /** Height of the task bar. */
    static final int TASK_BAR = 40;
    /** Refresh rate of the monitor. */
    static final int RATE = 60;
    /** Bit depth of the monitor. */
    static final int DEPTH = 24;

    /** Binding. */
    private final FakeGl gl = new FakeGl();
    /** Video mode of the monitor. */
    private DisplayMode videoMode = new DisplayMode(MONITOR_WIDTH, MONITOR_HEIGHT, RATE, DEPTH);
    /** Video modes listed, {@code null} for the current one only. */
    private List<DisplayMode> videoModes;
    /** {@code true} if the system refuses to change the video mode. */
    private boolean modeRefused;
    /** Video mode before full screen, {@code null} while not full screen. */
    private DisplayMode previous;
    /** Calls to {@link #setFullScreen(long, DisplayMode)}. */
    private int fullScreens;
    /** Calls to {@link #setWindowed(long, int, int, int, int)}. */
    private int windowed;
    /** Monitor position and work area. */
    private int[] area =
    {
        0, 0, 0, 0, MONITOR_WIDTH, MONITOR_HEIGHT - TASK_BAR
    };
    /** Decorations of a decorated window. */
    private int[] decorations = new int[LwjglWindow.FRAME_LENGTH];
    /** Device pixels per screen coordinate. */
    private int scale = 1;
    /** Device pixels per screen coordinate of the desktop mode. */
    private int desktopScale = 1;
    /** Whether the window has a scale of 1 until it is shown. */
    private boolean scaleOnceShown;
    /** Failure of the initialization, {@code null} if none. */
    private String initFailure;
    /** Failure of the window creation, {@code null} if none. */
    private String windowFailure;
    /** Action run at each poll, {@code null} if none. */
    private Runnable onPoll;
    /** Whether GLFW is initialized. */
    private boolean initialized;
    /** Number of initializations. */
    private int inits;
    /** Number of terminations of an initialized GLFW. */
    private int terminations;
    /** Receiver of the window, {@code null} if none. */
    private Receiver receiver;
    /** Whether a window exists. */
    private boolean open;
    /** Title of the window. */
    private String title = "";
    /** Times the title was set. */
    private int titleCalls;
    /** Icon of the window. */
    private WindowIcon icon;
    /** Times the icon was set. */
    private int iconCalls;
    /** {@code true} while the cursor is shown over the window. */
    private boolean cursorVisible = true;
    /** Times the cursor visibility was set. */
    private int cursorCalls;
    /** {@code true} while the cursor is captured ({@code GLFW_CURSOR_DISABLED}). */
    private boolean cursorCaptured;
    /** Whether the composition is followed. */
    private boolean preeditFollowed;
    /** Left edge, top edge and height of the caret, {@code null} until set. */
    private int[] preeditCaret;
    /** Text of the clipboard, {@code null} if none. */
    private String clipboard;
    /** Whether the window is shown. */
    private boolean shown;
    /** Whether the window is decorated. */
    private boolean decorated = true;
    /** Content x in screen coordinates. */
    private int x;
    /** Content y in screen coordinates. */
    private int y;
    /** Content width in screen coordinates. */
    private int width;
    /** Content height in screen coordinates. */
    private int height;
    /** Whether a close is requested. */
    private boolean closeRequested;
    /** Number of polls. */
    private int polls;
    /** Number of swaps. */
    private int swaps;
    /** The last swap interval set, {@code 1} as the window creation sets it. */
    private int swapInterval = 1;
    /** Thread that created the window, {@code null} if none. */
    private Thread windowThread;

    /**
     * Creates the fake.
     */
    FakeGlfw()
    {
        super();
    }

    /**
     * Sets the video mode of the monitor.
     *
     * @param mode The video mode.
     */
    void setVideoMode(DisplayMode mode)
    {
        videoMode = mode;
    }

    /**
     * Sets the video modes listed.
     *
     * @param modes The video modes, in the order of GLFW.
     */
    void setVideoModes(List<DisplayMode> modes)
    {
        videoModes = List.copyOf(modes);
    }

    /**
     * Makes the system refuse or accept a change of video mode.
     *
     * @param refused {@code true} to refuse.
     */
    void setModeRefused(boolean refused)
    {
        modeRefused = refused;
    }

    /**
     * Tells whether the window is full screen.
     *
     * @return {@code true} if full screen.
     */
    boolean isFullScreen()
    {
        return previous != null;
    }

    /**
     * Returns the number of calls to {@link #setFullScreen(long, DisplayMode)}.
     *
     * @return The number of calls.
     */
    int getFullScreens()
    {
        return fullScreens;
    }

    /**
     * Returns the number of calls to {@link #setWindowed(long, int, int, int, int)}.
     *
     * @return The number of calls.
     */
    int getWindowed()
    {
        return windowed;
    }

    /**
     * Sets the monitor position and work area.
     *
     * @param values The monitor x and y, the work area x, y, width and height.
     */
    void setArea(int... values)
    {
        area = values.clone();
    }

    /**
     * Sets the decorations of a decorated window.
     *
     * @param values The left, top, right and bottom sizes.
     */
    void setDecorations(int... values)
    {
        decorations = values.clone();
    }

    /**
     * Sets the device pixels per screen coordinate of the desktop mode.
     *
     * @param value The scale.
     */
    void setScale(int value)
    {
        scale = value;
        desktopScale = value;
    }

    /**
     * Gives the window a scale of 1 until it is shown, as macOS does to the second window of a process.
     */
    void setScaleOnceShown()
    {
        scale = 1;
        scaleOnceShown = true;
    }

    /**
     * Makes the initialization fail.
     *
     * @param reason The reason, {@code null} for no failure.
     */
    void setInitFailure(String reason)
    {
        initFailure = reason;
    }

    /**
     * Makes the window creation fail.
     *
     * @param reason The reason, {@code null} for no failure.
     */
    void setWindowFailure(String reason)
    {
        windowFailure = reason;
    }

    /**
     * Sets an action run at each poll, as the events of the window system.
     *
     * @param action The action, {@code null} for none.
     */
    void setOnPoll(Runnable action)
    {
        onPoll = action;
    }

    /**
     * Resizes the framebuffer and tells the receiver, as GLFW does during a poll.
     *
     * @param framebufferWidth The framebuffer width in device pixels.
     * @param framebufferHeight The framebuffer height in device pixels.
     */
    void resize(int framebufferWidth, int framebufferHeight)
    {
        width = framebufferWidth / scale;
        height = framebufferHeight / scale;
        receiver.onResize(framebufferWidth, framebufferHeight);
    }

    /**
     * Requests a close, as the player closing the window.
     */
    void requestClose()
    {
        closeRequested = true;
    }

    /**
     * Returns the receiver of the window.
     *
     * @return The receiver, {@code null} if none.
     */
    Receiver getReceiver()
    {
        return receiver;
    }

    /**
     * Returns the fake binding.
     *
     * @return The binding.
     */
    FakeGl getFakeGl()
    {
        return gl;
    }

    /**
     * Tells whether GLFW is initialized.
     *
     * @return {@code true} if initialized.
     */
    boolean isInitialized()
    {
        return initialized;
    }

    /**
     * Returns the number of initializations.
     *
     * @return The count.
     */
    int getInits()
    {
        return inits;
    }

    /**
     * Returns the number of terminations of an initialized GLFW.
     *
     * @return The count.
     */
    int getTerminations()
    {
        return terminations;
    }

    /**
     * Tells whether a window exists.
     *
     * @return {@code true} if open.
     */
    boolean isOpen()
    {
        return open;
    }

    /**
     * Returns the title last set on the window.
     *
     * @return The title, empty until one is set.
     */
    String getTitle()
    {
        return title;
    }

    /**
     * Returns how many times the title was set.
     *
     * @return The count.
     */
    int getTitleCalls()
    {
        return titleCalls;
    }

    /**
     * Returns the icon last set on the window.
     *
     * @return The icon, {@code null} until one is set.
     */
    WindowIcon getIcon()
    {
        return icon;
    }

    /**
     * Tells whether the cursor is shown over the window, as last set.
     *
     * @return {@code true} until the cursor is hidden ({@code GLFW_CURSOR_NORMAL}, the mode of a new window).
     */
    boolean isCursorVisible()
    {
        return cursorVisible;
    }

    /**
     * Tells whether the cursor is captured to the window, as last set.
     *
     * @return {@code true} from a capture until the visibility is set again.
     */
    boolean isCursorCaptured()
    {
        return cursorCaptured;
    }

    /**
     * Returns how many times the cursor visibility was set.
     *
     * @return The count.
     */
    int getCursorCalls()
    {
        return cursorCalls;
    }

    /**
     * Returns how many times the icon was set.
     *
     * @return The count.
     */
    int getIconCalls()
    {
        return iconCalls;
    }

    /**
     * Tells whether the window is shown.
     *
     * @return {@code true} if shown.
     */
    boolean isShown()
    {
        return shown;
    }

    /**
     * Tells whether the window is decorated.
     *
     * @return {@code true} if decorated.
     */
    boolean isDecorated()
    {
        return decorated;
    }

    /**
     * Returns the content bounds of the window.
     *
     * @return The x, y, width and height in screen coordinates.
     */
    int[] getBounds()
    {
        return new int[]
        {
            x, y, width, height
        };
    }

    /**
     * Returns the number of polls.
     *
     * @return The count.
     */
    int getPolls()
    {
        return polls;
    }

    /**
     * Returns the number of swaps.
     *
     * @return The count.
     */
    int getSwaps()
    {
        return swaps;
    }

    /**
     * Returns the thread that created the window.
     *
     * @return The thread, {@code null} if none.
     */
    Thread getWindowThread()
    {
        return windowThread;
    }

    @Override
    public void init()
    {
        if (initialized)
        {
            throw new IllegalStateException("GLFW already in use: one LWJGL platform at a time");
        }
        if (initFailure != null)
        {
            throw new IllegalStateException(initFailure);
        }
        initialized = true;
        inits++;
    }

    @Override
    public void terminate()
    {
        if (initialized)
        {
            initialized = false;
            open = false;
            terminations++;
        }
    }

    @Override
    public DisplayMode getVideoMode()
    {
        return videoMode;
    }

    @Override
    public List<DisplayMode> getVideoModes()
    {
        return videoModes == null ? List.of(videoMode) : videoModes;
    }

    @Override
    public void getMonitorArea(int[] monitorArea)
    {
        System.arraycopy(area, 0, monitorArea, 0, LwjglWindow.AREA_LENGTH);
    }

    @Override
    public long createWindow(int windowWidth, int windowHeight, Receiver windowReceiver)
    {
        if (windowFailure != null)
        {
            throw new IllegalStateException(windowFailure);
        }
        width = windowWidth;
        height = windowHeight;
        receiver = windowReceiver;
        cursorVisible = true;
        cursorCaptured = false;
        open = true;
        windowThread = Thread.currentThread();
        return WINDOW;
    }

    @Override
    public Gl getGl()
    {
        return gl;
    }

    @Override
    public void setTitle(long window, String value)
    {
        title = value;
        titleCalls++;
    }

    @Override
    public void setIcon(long window, int iconWidth, int iconHeight, int[] argb)
    {
        icon = new WindowIcon(iconWidth, iconHeight, argb);
        iconCalls++;
    }

    @Override
    public void setCursorVisible(long window, boolean visible)
    {
        cursorVisible = visible;
        cursorCaptured = false;
        cursorCalls++;
    }

    @Override
    public void setCursorCaptured(long window)
    {
        cursorCaptured = true;
    }

    @Override
    public void setClipboard(long window, String text)
    {
        clipboard = text;
    }

    @Override
    public String getClipboard(long window)
    {
        return clipboard;
    }

    @Override
    public void setPreeditFollowed(long window, boolean followed)
    {
        preeditFollowed = followed;
    }

    @Override
    public void setPreeditCaret(long window, int caretX, int caretY, int caretHeight)
    {
        preeditCaret = new int[]
        {
            caretX, caretY, caretHeight
        };
    }

    /**
     * Tells whether the window follows the composition.
     *
     * @return {@code true} if followed.
     */
    boolean isPreeditFollowed()
    {
        return preeditFollowed;
    }

    /**
     * Returns the caret given last, and forgets it.
     *
     * @return The left edge, the top edge and the height, {@code null} if none was given since the last call.
     */
    int[] takePreeditCaret()
    {
        final int[] taken = preeditCaret;
        preeditCaret = null;
        return taken;
    }

    @Override
    public void showWindow(long window)
    {
        shown = true;
        if (scaleOnceShown && previous == null)
        {
            scale = desktopScale;
        }
    }

    @Override
    public void setDecorated(long window, boolean value)
    {
        decorated = value;
    }

    @Override
    public void setWindowBounds(long window, int windowX, int windowY, int windowWidth, int windowHeight)
    {
        x = windowX;
        y = windowY;
        width = windowWidth;
        height = windowHeight;
    }

    @Override
    public void setFullScreen(long window, DisplayMode mode)
    {
        fullScreens++;
        if (previous == null)
        {
            previous = videoMode;
        }
        if (!modeRefused)
        {
            videoMode = mode;
        }
        x = 0;
        y = 0;
        // As macOS does on a Retina display: the desktop mode keeps its scale, another one has a scale of 1.
        scale = videoMode.equals(previous) ? desktopScale : 1;
        width = videoMode.width() / scale;
        height = videoMode.height() / scale;
    }

    @Override
    public void setWindowed(long window, int windowX, int windowY, int windowWidth, int windowHeight)
    {
        windowed++;
        restore();
        setWindowBounds(window, windowX, windowY, windowWidth, windowHeight);
    }

    /**
     * Gives the monitor its video mode before full screen back, if the window is full screen.
     */
    private void restore()
    {
        if (previous != null)
        {
            videoMode = previous;
            scale = desktopScale;
            previous = null;
        }
    }

    @Override
    public void getWindowSize(long window, int[] size)
    {
        size[0] = width;
        size[1] = height;
    }

    @Override
    public void getFramebufferSize(long window, int[] size)
    {
        size[0] = width * scale;
        size[1] = height * scale;
    }

    @Override
    public void getFrameSize(long window, int[] frame)
    {
        if (decorated)
        {
            System.arraycopy(decorations, 0, frame, 0, LwjglWindow.FRAME_LENGTH);
        }
        else
        {
            Arrays.fill(frame, 0);
        }
    }

    @Override
    public void pollEvents()
    {
        polls++;
        if (onPoll != null)
        {
            onPoll.run();
        }
    }

    @Override
    public boolean takeCloseRequest(long window)
    {
        final boolean requested = closeRequested;
        closeRequested = false;
        return requested;
    }

    @Override
    public void swapBuffers(long window)
    {
        swaps++;
    }

    @Override
    public void swapInterval(int interval)
    {
        swapInterval = interval;
    }

    /**
     * Returns the last swap interval set.
     *
     * @return The interval, {@code 1} until one is set.
     */
    int getSwapInterval()
    {
        return swapInterval;
    }

    @Override
    public void destroyWindow(long window)
    {
        restore();
        open = false;
        shown = false;
        receiver = null;
        windowThread = null;
    }
}
