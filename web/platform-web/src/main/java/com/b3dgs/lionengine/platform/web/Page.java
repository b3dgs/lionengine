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
package com.b3dgs.lionengine.platform.web;

import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * What {@link WebPlatform} needs of the page that shows the game: its canvas, its frames and its window. Called on the
 * thread of the loop.
 */
interface Page
{
    /**
     * Returns the context of the canvas.
     *
     * @return The context.
     */
    GlContext getContext();

    /**
     * Tells whether the context can draw.
     *
     * @return {@code false} while it is lost.
     */
    boolean isReady();

    /**
     * Listens to the devices and to the focus until {@link #close()}.
     *
     * @param listener Told the keys, the mouse, the touches and the focus.
     * @param capture Told the motion of the captured mouse.
     */
    void open(WebInputListener listener, WebPointerCapture capture);

    /**
     * Waits for the next frame of the display, or for the page to be shown or hidden.
     *
     * @param visible Whether the page was shown when last asked: a change since then ends the wait at once.
     */
    void await(boolean visible);

    /**
     * Tells whether the page is shown.
     *
     * @return {@code false} in a hidden tab or a minimized window.
     */
    boolean isVisible();

    /**
     * Gives the pixels of the canvas the size it has on the screen.
     */
    void fit();

    /**
     * Returns the width of the canvas.
     *
     * @return The width in device pixels.
     */
    int getWidth();

    /**
     * Returns the height of the canvas.
     *
     * @return The height in device pixels.
     */
    int getHeight();

    /**
     * Tells whether the browser can show the canvas alone on the screen.
     *
     * @return {@code true} if it can.
     */
    boolean isFullScreenSupported();

    /**
     * Shows the canvas alone on the screen, at once or, when the browser wants an action of the player first, at the
     * next one, or back in the page.
     *
     * @param full {@code true} to cover the screen.
     */
    void setFullScreen(boolean full);

    /**
     * Tells whether the canvas covers the screen, or will at the next action of the player.
     *
     * @return {@code false} too once the player left it.
     */
    boolean isFullScreen();

    /**
     * Captures the mouse, at once or at the next press on the canvas, or releases it.
     *
     * @param captured {@code true} to capture it.
     */
    void setCaptured(boolean captured);

    /**
     * Shows or hides the cursor over the canvas.
     *
     * @param visible {@code true} to show it.
     */
    void setCursorVisible(boolean visible);

    /**
     * Sets the title of the page.
     *
     * @param title The title.
     */
    void setTitle(String title);

    /**
     * Sets the icon of the page.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels, by row from the top.
     */
    void setIcon(int width, int height, int[] argb);

    /**
     * Gives the focus to the text field, at once or at the next touch, and shows its keyboard again if it is hidden, or
     * gives it back to the canvas.
     *
     * @param started {@code true} to type in the field.
     */
    void setTextEntry(boolean started);

    /**
     * Places the text field over the caret of the game.
     *
     * @param x The left edge in device pixels of the canvas.
     * @param y The top edge in device pixels of the canvas.
     * @param height The height in device pixels.
     */
    void setCaret(int x, int y, int height);

    /**
     * Copies a text to the clipboard, which the browser accepts shortly after an action of the player.
     *
     * @param text The text.
     */
    void copy(String text);

    /**
     * Returns the height the on-screen keyboard covers at the bottom of the canvas.
     *
     * @return The height in device pixels.
     */
    int getCoveredHeight();

    /**
     * Stops listening, releases the mouse and leaves the full screen.
     */
    void close();
}
