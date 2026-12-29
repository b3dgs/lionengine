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

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.Callbacks;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWPreeditCallback;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryUtil;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.render.opengl.Gl;

/**
 * GLFW through the LWJGL bindings (ADR-0124).
 *
 * <p>
 * The window has an OpenGL 2.1 context (a legacy context on macOS, a compatibility one elsewhere), with framebuffer
 * objects from OpenGL 3.0 or {@code ARB_framebuffer_object}, and a swap interval of {@code 1}. The last error reported
 * by GLFW is kept to explain a failure. Not thread-safe: the thread that initialized GLFW only.
 * </p>
 *
 * <p>
 * The calls of each frame (events, close flag, swap) are the LWJGL bindings: on a Java 21 runtime, and on a later one
 * started with {@code -Djdk.util.jar.version=21}, LWJGL makes them through its JNI methods, which allocate nothing
 * (ADR-0393; {@code LwjglFrameAllocationTest}).
 * </p>
 */
final class LwjglGlfw implements Glfw
{
    /** Major version of the OpenGL context. */
    private static final int CONTEXT_MAJOR = 2;
    /** Minor version of the OpenGL context. */
    private static final int CONTEXT_MINOR = 1;
    /** Title of the window: none. */
    private static final String TITLE = "";
    /** Shift of the red byte of a pixel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green byte of a pixel. */
    private static final int GREEN_SHIFT = 8;
    /** Shift of the alpha byte of a pixel. */
    private static final int ALPHA_SHIFT = 24;
    /** Message of a system without monitor. */
    private static final String ERROR_MONITOR = "No monitor: ";

    /** Binding of the OpenGL functions. */
    private final LwjglGl gl = new LwjglGl();
    /** First scratch value. */
    private final int[] first = new int[1];
    /** Second scratch value. */
    private final int[] second = new int[1];
    /** Third scratch value. */
    private final int[] third = new int[1];
    /** Fourth scratch value. */
    private final int[] fourth = new int[1];
    /** Receiver of the window, {@code null} until it is created. */
    private Receiver receiver;
    /** Error callback, {@code null} while GLFW is not initialized by this instance. */
    private GLFWErrorCallback errors;
    /** Desktop mode in points, {@code null} unless the primary monitor is a Retina display of macOS. */
    private DisplayMode retina;
    /** Device pixels per point of {@link #retina}. */
    private double retinaScale = 1.0;
    /** Description of the last error reported by GLFW, empty if none. */
    private String error = "";

    /**
     * Creates the access to GLFW; nothing is initialized.
     */
    LwjglGlfw()
    {
        super();
    }

    /**
     * Tells whether GLFW is already initialized in the process; GLFW reports the query as an error when it is not,
     * which is cleared.
     *
     * @return {@code true} if initialized.
     * @throws IllegalStateException If the natives of GLFW are missing for this system.
     */
    private static boolean isInitialized()
    {
        try
        {
            final boolean initialized = GLFW.glfwGetPlatform() != 0;
            GLFW.glfwGetError(null);
            return initialized;
        }
        catch (final LinkageError exception)
        {
            throw new IllegalStateException("GLFW natives missing for this system", exception);
        }
    }

    @Override
    public void init()
    {
        if (isInitialized())
        {
            throw new IllegalStateException("GLFW already in use: one LWJGL platform at a time");
        }
        // The error code is not kept: the description names the error.
        final GLFWErrorCallback callback = GLFWErrorCallback.create((code, description) ->
        {
            error = GLFWErrorCallback.getDescription(description);
        });
        boolean initialized = false;
        try
        {
            GLFW.glfwSetErrorCallback(callback);
            initialized = GLFW.glfwInit();
        }
        finally
        {
            if (!initialized)
            {
                GLFW.glfwSetErrorCallback(null);
                callback.free();
            }
        }
        if (!initialized)
        {
            throw new IllegalStateException("GLFW not initialized: " + error);
        }
        errors = callback;
        retinaScale = getPointScale();
        retina = retinaScale > 1.0 ? readVideoMode() : null;
    }

    @Override
    public void terminate()
    {
        if (errors != null)
        {
            GLFW.glfwTerminate();
            GLFW.glfwSetErrorCallback(null);
            errors.free();
            errors = null;
        }
    }

    /**
     * Converts a video mode of GLFW.
     *
     * @param mode The video mode.
     * @return The display mode: the size as GLFW gives it, the refresh rate in Hz and the bit depth as the sum of
     *         the red, green and blue bits, {@code 0} for a value the system does not report.
     */
    private static DisplayMode convert(GLFWVidMode mode)
    {
        return new DisplayMode(mode.width(),
                               mode.height(),
                               Math.max(DisplayMode.UNKNOWN, mode.refreshRate()),
                               Math.max(DisplayMode.UNKNOWN, mode.redBits() + mode.greenBits() + mode.blueBits()));
    }

    /**
     * Returns the device pixels per unit of the current video mode of the primary monitor.
     *
     * @return The scale of the monitor on macOS, {@code 1} on a system that gives its modes in device pixels.
     */
    private static double getPointScale()
    {
        final long monitor = GLFW.glfwGetPrimaryMonitor();
        if (monitor == MemoryUtil.NULL || GLFW.glfwGetPlatform() != GLFW.GLFW_PLATFORM_COCOA)
        {
            return 1.0;
        }
        final float[] scaleX = new float[1];
        GLFW.glfwGetMonitorContentScale(monitor, scaleX, null);
        return scaleX[0];
    }

    /**
     * Reads the current video mode of the primary monitor.
     *
     * @return The video mode, its size as GLFW gives it.
     * @throws IllegalStateException If the system has no monitor.
     */
    private DisplayMode readVideoMode()
    {
        final GLFWVidMode mode = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor());
        if (mode == null)
        {
            throw new IllegalStateException(ERROR_MONITOR + error);
        }
        return convert(mode);
    }

    @Override
    public DisplayMode getVideoMode()
    {
        return LwjglModes.scale(readVideoMode(), getPointScale());
    }

    @Override
    public List<DisplayMode> getVideoModes()
    {
        final GLFWVidMode.Buffer modes = GLFW.glfwGetVideoModes(GLFW.glfwGetPrimaryMonitor());
        if (modes == null)
        {
            throw new IllegalStateException(ERROR_MONITOR + error);
        }
        final List<DisplayMode> converted = new ArrayList<>(modes.remaining());
        for (int i = modes.position(); i < modes.limit(); i++)
        {
            converted.add(convert(modes.get(i)));
        }
        return retina == null ? converted : LwjglModes.toPixels(converted, retina, retinaScale);
    }

    @Override
    public void getMonitorArea(int[] area)
    {
        final long monitor = GLFW.glfwGetPrimaryMonitor();
        GLFW.glfwGetMonitorPos(monitor, first, second);
        area[LwjglWindow.MONITOR_X] = first[0];
        area[LwjglWindow.MONITOR_Y] = second[0];
        GLFW.glfwGetMonitorWorkarea(monitor, first, second, third, fourth);
        area[LwjglWindow.WORK_X] = first[0];
        area[LwjglWindow.WORK_Y] = second[0];
        area[LwjglWindow.WORK_WIDTH] = third[0];
        area[LwjglWindow.WORK_HEIGHT] = fourth[0];
    }

    @Override
    public long createWindow(int width, int height, Receiver receiver)
    {
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, CONTEXT_MAJOR);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, CONTEXT_MINOR);
        final long window = GLFW.glfwCreateWindow(width, height, TITLE, MemoryUtil.NULL, MemoryUtil.NULL);
        if (window == MemoryUtil.NULL)
        {
            throw new IllegalStateException("No window with an OpenGL 2.1 context: " + error);
        }
        GLFW.glfwMakeContextCurrent(window);
        final GLCapabilities capabilities = GL.createCapabilities();
        if (!capabilities.OpenGL21 || capabilities.glGenFramebuffers == MemoryUtil.NULL)
        {
            final String version = GL11C.glGetString(GL11C.GL_VERSION);
            destroyWindow(window);
            throw new IllegalStateException("OpenGL 2.1 with framebuffer objects needed, the context is " + version);
        }
        GLFW.glfwSwapInterval(1);
        this.receiver = receiver;
        GLFW.glfwSetFramebufferSizeCallback(window, (handle, w, h) -> receiver.onResize(w, h));
        GLFW.glfwSetWindowFocusCallback(window, (handle, focused) -> receiver.onFocus(focused));
        GLFW.glfwSetWindowIconifyCallback(window, (handle, iconified) -> receiver.onIconify(iconified));
        // The scancode and the modifier bits are not kept: a modifier is a key of its own (ADR-0129).
        GLFW.glfwSetKeyCallback(window, (handle, key, scancode, action, mods) -> receiver.onKey(key, action));
        GLFW.glfwSetCharCallback(window, (handle, codePoint) -> receiver.onCharacter(codePoint));
        GLFW.glfwSetMouseButtonCallback(window,
                                        (handle, button, action, mods) -> receiver.onMouseButton(button, action));
        GLFW.glfwSetCursorPosCallback(window, (handle, x, y) -> receiver.onCursorPosition(x, y));
        GLFW.glfwSetCursorEnterCallback(window, (handle, entered) -> receiver.onCursorEnter(entered));
        GLFW.glfwSetScrollCallback(window, (handle, xOffset, yOffset) -> receiver.onScroll(xOffset, yOffset));
        return window;
    }

    @Override
    public Gl getGl()
    {
        return gl;
    }

    @Override
    public void setTitle(long window, String title)
    {
        GLFW.glfwSetWindowTitle(window, title);
    }

    @Override
    public void setCursorVisible(long window, boolean visible)
    {
        final int mode;
        if (visible)
        {
            mode = GLFW.GLFW_CURSOR_NORMAL;
        }
        else
        {
            mode = GLFW.GLFW_CURSOR_HIDDEN;
        }
        GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, mode);
    }

    @Override
    public void setCursorCaptured(long window)
    {
        GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
    }

    @Override
    public void setIcon(long window, int width, int height, int[] argb)
    {
        final ByteBuffer rgba = MemoryUtil.memAlloc(width * height * Integer.BYTES);
        try
        {
            for (final int pixel : argb)
            {
                rgba.put((byte) (pixel >> RED_SHIFT)).put((byte) (pixel >> GREEN_SHIFT)).put((byte) pixel);
                rgba.put((byte) (pixel >>> ALPHA_SHIFT));
            }
            rgba.flip();
            try (GLFWImage.Buffer images = GLFWImage.malloc(1))
            {
                images.get(0).set(width, height, rgba);
                GLFW.glfwSetWindowIcon(window, images);
            }
        }
        finally
        {
            MemoryUtil.memFree(rgba);
        }
    }

    /**
     * Decodes the text of the input method.
     *
     * @param codePoints The address of its code points, one per 32-bit unit.
     * @param count The number of code points.
     * @param caret The code point the caret stands before.
     * @param receiver The receiver of the window.
     */
    private static void preedit(long codePoints, int count, int caret, Receiver receiver)
    {
        final StringBuilder text = new StringBuilder(count);
        int position = 0;
        for (int i = 0; i < count; i++)
        {
            if (i == caret)
            {
                position = text.length();
            }
            text.appendCodePoint(MemoryUtil.memGetInt(codePoints + (long) i * Integer.BYTES));
        }
        receiver.onPreedit(text.toString(), caret < count ? position : text.length());
    }

    @Override
    public void setPreeditFollowed(long window, boolean followed)
    {
        final Receiver target = receiver;
        final GLFWPreeditCallback next = followed ? GLFWPreeditCallback.create((handle,
                                                                                count,
                                                                                text,
                                                                                blocks,
                                                                                sizes,
                                                                                focused,
                                                                                caret) -> preedit(text,
                                                                                                  count,
                                                                                                  caret,
                                                                                                  target))
                                                  : null;
        if (!followed)
        {
            GLFW.glfwResetPreeditText(window);
        }
        final GLFWPreeditCallback last = GLFW.glfwSetPreeditCallback(window, next);
        if (last != null)
        {
            last.free();
        }
    }

    @Override
    public void setPreeditCaret(long window, int x, int y, int height)
    {
        GLFW.glfwSetPreeditCursorRectangle(window, x, y, 1, height);
    }

    @Override
    public void setClipboard(long window, String text)
    {
        GLFW.glfwSetClipboardString(window, text);
    }

    @Override
    public String getClipboard(long window)
    {
        return GLFW.glfwGetClipboardString(window);
    }

    @Override
    public void showWindow(long window)
    {
        GLFW.glfwShowWindow(window);
    }

    @Override
    public void setDecorated(long window, boolean decorated)
    {
        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, decorated ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
    }

    @Override
    public void setWindowBounds(long window, int x, int y, int width, int height)
    {
        GLFW.glfwSetWindowPos(window, x, y);
        GLFW.glfwSetWindowSize(window, width, height);
    }

    @Override
    public void setFullScreen(long window, DisplayMode mode)
    {
        final int rate = mode.isRefreshRateKnown() ? mode.refreshRate() : GLFW.GLFW_DONT_CARE;
        DisplayMode set = mode;
        if (retina != null && LwjglModes.isSameSize(mode, LwjglModes.scale(retina, retinaScale)))
        {
            set = retina;
            if (GLFW.glfwGetWindowMonitor(window) != MemoryUtil.NULL)
            {
                // From another mode, GLFW would set the desktop size at a scale of 1: the desktop mode comes back first
                setWindowed(window, 0, 0, set.width(), set.height());
            }
        }
        GLFW.glfwSetWindowMonitor(window, GLFW.glfwGetPrimaryMonitor(), 0, 0, set.width(), set.height(), rate);
    }

    @Override
    public void setWindowed(long window, int x, int y, int width, int height)
    {
        GLFW.glfwSetWindowMonitor(window, MemoryUtil.NULL, x, y, width, height, GLFW.GLFW_DONT_CARE);
    }

    @Override
    public void getWindowSize(long window, int[] size)
    {
        GLFW.glfwGetWindowSize(window, first, second);
        size[0] = first[0];
        size[1] = second[0];
    }

    @Override
    public void getFramebufferSize(long window, int[] size)
    {
        GLFW.glfwGetFramebufferSize(window, first, second);
        size[0] = first[0];
        size[1] = second[0];
    }

    @Override
    public void getFrameSize(long window, int[] frame)
    {
        GLFW.glfwGetWindowFrameSize(window, first, second, third, fourth);
        frame[LwjglWindow.LEFT] = first[0];
        frame[LwjglWindow.TOP] = second[0];
        frame[LwjglWindow.RIGHT] = third[0];
        frame[LwjglWindow.BOTTOM] = fourth[0];
    }

    @Override
    public void pollEvents()
    {
        GLFW.glfwPollEvents();
    }

    @Override
    public boolean takeCloseRequest(long window)
    {
        final boolean requested = GLFW.glfwWindowShouldClose(window);
        if (requested)
        {
            GLFW.glfwSetWindowShouldClose(window, false);
        }
        return requested;
    }

    @Override
    public void swapBuffers(long window)
    {
        GLFW.glfwSwapBuffers(window);
    }

    @Override
    public void swapInterval(int interval)
    {
        GLFW.glfwSwapInterval(interval);
    }

    @Override
    public void destroyWindow(long window)
    {
        Callbacks.glfwFreeCallbacks(window);
        GLFW.glfwMakeContextCurrent(MemoryUtil.NULL);
        GL.setCapabilities(null);
        GLFW.glfwDestroyWindow(window);
    }
}
