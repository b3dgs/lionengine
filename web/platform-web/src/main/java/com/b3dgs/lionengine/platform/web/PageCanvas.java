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

import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSPromise;
import org.teavm.jso.webgl.WebGLRenderingContext;

/**
 * Canvas of the page, its events and its frames, written in JavaScript by {@link DomPage#find(String)}.
 */
interface PageCanvas extends JSObject
{
    /** Signal: the mouse moved, or one of its buttons changed. */
    int MOUSE = 0;
    /** Signal: the mouse left. */
    int LEAVE = 1;
    /** Signal: a touch began. */
    int TOUCH_DOWN = 2;
    /** Signal: a touch moved. */
    int TOUCH_MOVE = 3;
    /** Signal: a touch ended. */
    int TOUCH_UP = 4;
    /** Signal: the captured mouse moved, by the given distances. */
    int MOTION = 5;
    /** Signal: the wheel turned, by the given number of notches. */
    int WHEEL = 6;
    /** Signal: the focus is gained, or lost. */
    int FOCUS = 7;
    /** Signal: the context is lost. */
    int LOST = 8;
    /** Signal: the context is back. */
    int RESTORED = 9;
    /** Text: typed. */
    int TYPED = 0;
    /** Text: characters erased. */
    int ERASED = 1;
    /** Text: composed. */
    int COMPOSED = 2;
    /** Text: pasted. */
    int PASTED = 3;

    /**
     * Told the keys.
     */
    @JSFunctor
    interface Keys extends JSObject
    {
        /**
         * Called when a key changes.
         *
         * @param code The place of the key.
         * @param down {@code true} if pressed.
         * @param text The character it types, empty if none.
         * @param label The character printed on it, empty if not known.
         */
        void key(String code, boolean down, String text, String label);
    }

    /**
     * Told the texts of the input method.
     */
    @JSFunctor
    interface Texts extends JSObject
    {
        /**
         * Called at each change.
         *
         * @param kind What happened, such as {@link #TYPED}.
         * @param text The text typed, composed or pasted.
         * @param value The number of characters erased, or the caret in the text composed.
         */
        void change(int kind, String text, int value);
    }

    /**
     * Told everything but the keys and the texts.
     */
    @JSFunctor
    interface Signals extends JSObject
    {
        /**
         * Called at each signal.
         *
         * @param kind What happened, such as {@link #MOUSE}.
         * @param id The identity of the touch.
         * @param x The horizontal position, or the first value.
         * @param y The vertical position, or the second value.
         * @param buttons The buttons held, or {@code 1} for a focus gained and {@code 0} for one lost.
         */
        void signal(int kind, int id, double x, double y, int buttons);
    }

    /**
     * Returns the context of the canvas.
     *
     * @return The context, {@code null} if the browser has none.
     */
    WebGLRenderingContext getGl();

    /**
     * Listens to the canvas until {@link #close()}, and gives it the focus.
     *
     * @param keys Told the keys.
     * @param signals Told the rest.
     * @param texts Told the texts.
     */
    void open(Keys keys, Signals signals, Texts texts);

    /**
     * Returns the next frame, or the next time the page is shown or hidden.
     *
     * @param visible Whether the page was shown when last asked.
     * @return Kept once it comes, at once if the page changed.
     */
    JSPromise<JSObject> next(boolean visible);

    /**
     * Tells whether the page is shown.
     *
     * @return {@code true} if it is.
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
     * Covers the screen, at once or at the next action of the player, or goes back in the page.
     *
     * @param full {@code true} to cover the screen.
     */
    void setFullScreen(boolean full);

    /**
     * Tells whether the canvas covers the screen, or will at the next action of the player.
     *
     * @return {@code true} if it does.
     */
    boolean isFullScreen();

    /**
     * Captures the mouse, at once or at the next press, or releases it.
     *
     * @param captured {@code true} to capture it.
     */
    void setCaptured(boolean captured);

    /**
     * Shows or hides the cursor.
     *
     * @param visible {@code true} to show it.
     */
    void setCursorVisible(boolean visible);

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
