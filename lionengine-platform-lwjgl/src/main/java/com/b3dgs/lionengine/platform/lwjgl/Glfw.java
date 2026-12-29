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

import java.util.List;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.render.opengl.Gl;

/**
 * Calls of the LWJGL platform to GLFW and to the OpenGL context of its window, kept apart from the platform so that the
 * tests drive the platform without natives (ADR-0124).
 *
 * <p>
 * Sizes and positions are in the screen coordinates of GLFW, except the framebuffer size, in device pixels; key,
 * mouse button and action codes are the values of GLFW. Every
 * method is called on the thread that initialized GLFW, the main thread (the first thread of the process on macOS);
 * the receiver of a window is called during {@link #pollEvents()}, on that thread.
 * </p>
 */
interface Glfw
{
    /**
     * Initializes GLFW.
     *
     * @throws IllegalStateException If GLFW is already initialized in the process (one LWJGL platform at a time), its
     *             natives are missing for this system, or it cannot start (no display; on macOS, another thread than
     *             the first one), with the reason.
     */
    void init();

    /**
     * Terminates GLFW if this instance initialized it, destroying its remaining windows; does nothing otherwise.
     */
    void terminate();

    /**
     * Returns the current video mode of the primary monitor.
     *
     * @return The video mode: the size in device pixels, the refresh rate in Hz and the bit depth as the sum of
     *         the red, green and blue bits, {@code 0} for a value the system does not report.
     * @throws IllegalStateException If the system has no monitor.
     */
    DisplayMode getVideoMode();

    /**
     * Returns the video modes of the primary monitor.
     *
     * @return The video modes in the order of GLFW (ascending color depth, area, width, then refresh rate), converted
     *         as {@link #getVideoMode()} does; empty if GLFW lists none.
     * @throws IllegalStateException If the system has no monitor.
     */
    List<DisplayMode> getVideoModes();

    /**
     * Writes the position of the primary monitor and its work area, the part that the task bars and docks leave free.
     *
     * @param area The array receiving, in screen coordinates, the monitor x and y, then the work area x, y, width and
     *            height (at least {@value LwjglWindow#AREA_LENGTH} elements).
     */
    void getMonitorArea(int[] area);

    /**
     * Creates a hidden, decorated and resizable window with an OpenGL 2.1 context, made current on the calling thread
     * with vertical synchronization, whose events go to a receiver.
     *
     * @param width The content width in screen coordinates (positive).
     * @param height The content height in screen coordinates (positive).
     * @param receiver The receiver of the events of the window, {@code null} for a window whose events are never
     *            handled ({@link LwjglProbe}).
     * @return The window.
     * @throws IllegalStateException If the window or its context cannot be created, or the context lacks OpenGL 2.1
     *             with framebuffer objects, with the reason.
     */
    long createWindow(int width, int height, Receiver receiver);

    /**
     * Returns the binding of the OpenGL functions, to call on the thread where the context is current.
     *
     * @return The binding.
     */
    Gl getGl();

    /**
     * Sets the title of a window.
     *
     * @param window The window.
     * @param title The title.
     */
    void setTitle(long window, String title);

    /**
     * Sets the icon of a window; ignored by GLFW where the window system has no per-window icon.
     *
     * @param window The window.
     * @param width The width of the icon in pixels.
     * @param height The height of the icon in pixels.
     * @param argb The pixels, {@code width * height} values {@code 0xAARRGGBB}, row by row from the top left.
     */
    void setIcon(long window, int width, int height, int[] argb);

    /**
     * Shows or hides the cursor over the content of a window: the input mode {@code GLFW_CURSOR} set to
     * {@code GLFW_CURSOR_NORMAL} or {@code GLFW_CURSOR_HIDDEN}.
     *
     * @param window The window.
     * @param visible {@code true} to show it.
     */
    void setCursorVisible(long window, boolean visible);

    /**
     * Captures the cursor to a window: the input mode {@code GLFW_CURSOR} set to {@code GLFW_CURSOR_DISABLED}, which
     * hides it, holds it in the window and reports virtual positions without bounds; {@link #setCursorVisible(long,
     * boolean)} releases it.
     *
     * @param window The window.
     */
    void setCursorCaptured(long window);

    /**
     * Follows the text the input method composes, or leaves it to the system, which then shows it itself; what is
     * composed is dropped when it is no longer followed.
     *
     * @param window The window.
     * @param followed {@code true} to give it to {@link Receiver#onPreedit(String, int)}.
     */
    void setPreeditFollowed(long window, boolean followed);

    /**
     * Tells where the caret is, for the choices of the input method.
     *
     * @param window The window.
     * @param x The left edge in screen coordinates from the content of the window.
     * @param y The top edge in screen coordinates from the content of the window.
     * @param height The height in screen coordinates.
     */
    void setPreeditCaret(long window, int x, int y, int height);

    /**
     * Copies a text to the clipboard of the system.
     *
     * @param window The window.
     * @param text The text.
     */
    void setClipboard(long window, String text);

    /**
     * Returns the text of the clipboard of the system.
     *
     * @param window The window.
     * @return The text, {@code null} if it holds none.
     */
    String getClipboard(long window);

    /**
     * Shows a window and gives it the focus.
     *
     * @param window The window.
     */
    void showWindow(long window);

    /**
     * Shows or hides the decorations of a window: its title bar and borders.
     *
     * @param window The window.
     * @param decorated {@code true} to show them.
     */
    void setDecorated(long window, boolean decorated);

    /**
     * Places a window: the position of its content and its content size.
     *
     * @param window The window.
     * @param x The content x in screen coordinates.
     * @param y The content y in screen coordinates.
     * @param width The content width in screen coordinates (positive).
     * @param height The content height in screen coordinates (positive).
     */
    void setWindowBounds(long window, int x, int y, int width, int height);

    /**
     * Makes a window full screen on the primary monitor at a video mode, which GLFW sets on the monitor (the closest it
     * has to the size and the refresh rate). GLFW gives the monitor its previous video mode back when the window leaves
     * full screen, is iconified or is destroyed.
     *
     * @param window The window.
     * @param mode The video mode, its size in device pixels, an unknown refresh rate leaving the choice to GLFW.
     */
    void setFullScreen(long window, DisplayMode mode);

    /**
     * Takes a full-screen window back to a window placed at a content position and size; GLFW gives the monitor its
     * previous video mode back.
     *
     * @param window The window, full screen.
     * @param x The content x in screen coordinates.
     * @param y The content y in screen coordinates.
     * @param width The content width in screen coordinates (positive).
     * @param height The content height in screen coordinates (positive).
     */
    void setWindowed(long window, int x, int y, int width, int height);

    /**
     * Writes the content size of a window.
     *
     * @param window The window.
     * @param size The array receiving the width and the height in screen coordinates (at least 2 elements).
     */
    void getWindowSize(long window, int[] size);

    /**
     * Writes the framebuffer size of a window.
     *
     * @param window The window.
     * @param size The array receiving the width and the height in device pixels (at least 2 elements).
     */
    void getFramebufferSize(long window, int[] size);

    /**
     * Writes the size of the decorations of a window on each side of its content.
     *
     * @param window The window.
     * @param frame The array receiving the left, top, right and bottom sizes in screen coordinates (at least
     *            {@value LwjglWindow#FRAME_LENGTH} elements), {@code 0} without decoration.
     */
    void getFrameSize(long window, int[] frame);

    /**
     * Handles the pending events of the window system, calling the receivers of the windows.
     */
    void pollEvents();

    /**
     * Tells whether the player asked to close a window since the last call, and clears the request, so that the window
     * stays open until the platform closes it.
     *
     * @param window The window.
     * @return {@code true} if a close was asked.
     */
    boolean takeCloseRequest(long window);

    /**
     * Shows the frame drawn in the back buffer of a window, waiting for the vertical synchronization where the system
     * gives it.
     *
     * @param window The window.
     */
    void swapBuffers(long window);

    /**
     * Sets the number of refreshes a swap of the current context waits for (ADR-0448).
     *
     * @param interval {@code 1} for the vertical synchronization, {@code 0} for none.
     */
    void swapInterval(int interval);

    /**
     * Destroys a window and its context, which is no longer current.
     *
     * @param window The window.
     */
    void destroyWindow(long window);

    /**
     * Receiver of the events of a window, called during {@link Glfw#pollEvents()}.
     */
    interface Receiver
    {
        /**
         * Called when the framebuffer of the window changed size.
         *
         * @param width The framebuffer width in device pixels.
         * @param height The framebuffer height in device pixels.
         */
        void onResize(int width, int height);

        /**
         * Called when the window gained or lost the focus.
         *
         * @param focused {@code true} if it gained the focus.
         */
        void onFocus(boolean focused);

        /**
         * Called when the window was iconified or restored.
         *
         * @param iconified {@code true} if it was iconified.
         */
        void onIconify(boolean iconified);

        /**
         * Called when a key was pressed, repeated or released while the window has the focus.
         *
         * @param key The GLFW key token ({@code GLFW_KEY_*}), {@code GLFW_KEY_UNKNOWN} ({@code -1}) for a key without
         *            one.
         * @param action The GLFW action: {@code GLFW_PRESS}, {@code GLFW_REPEAT} or {@code GLFW_RELEASE}.
         */
        void onKey(int key, int action);

        /**
         * Called when a character was typed: the character the keyboard layout and the modifiers give, repeats of a key
         * held down included, control keys not (the callback of {@code glfwSetCharCallback}).
         *
         * @param codePoint The Unicode code point.
         */
        void onCharacter(int codePoint);

        /**
         * Called when the text the input method composes changes.
         *
         * @param text The text, empty once it is typed or cancelled.
         * @param caret The index of the {@code char} the caret stands before.
         */
        void onPreedit(String text, int caret);

        /**
         * Called when a mouse button was pressed or released.
         *
         * @param button The GLFW mouse button number, from {@code 0} ({@code GLFW_MOUSE_BUTTON_1}).
         * @param action The GLFW action: {@code GLFW_PRESS} or {@code GLFW_RELEASE}.
         */
        void onMouseButton(int button, int action);

        /**
         * Called when the mouse cursor moved over the window content, or outside it while a button is held.
         *
         * @param x The horizontal position in screen coordinates from the left edge of the content.
         * @param y The vertical position in screen coordinates from the top edge of the content, Y down.
         */
        void onCursorPosition(double x, double y);

        /**
         * Called when the mouse cursor entered or left the window content.
         *
         * @param entered {@code true} if it entered.
         */
        void onCursorEnter(boolean entered);

        /**
         * Called when the mouse wheel or a touchpad scrolled over the window (ADR-0351).
         *
         * @param xOffset The horizontal offset, in notches of a wheel, positive to the right.
         * @param yOffset The vertical offset, in notches of a wheel, positive away from the user (up).
         */
        void onScroll(double xOffset, double yOffset);
    }
}
