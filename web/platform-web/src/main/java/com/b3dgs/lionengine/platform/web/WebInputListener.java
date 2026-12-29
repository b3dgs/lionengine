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

/**
 * Listener of the keys, the mouse, the touches and the frames of {@link WebPlatform}, for an input adapter (REQ-IN-002,
 * ADR-0545).
 *
 * <p>
 * Called on the only thread of the page, by the browser between two pieces of Java code: a listener must not wait.
 * {@link #onFrame()} is called on the thread of the loop. The positions are in device pixels of the surface, Y down.
 * </p>
 *
 * @since 11.0.0
 */
public interface WebInputListener
{
    /**
     * Called when a key is pressed, again and again while it is held, or released.
     *
     * @param code The place of the key on the keyboard, as {@code KeyboardEvent.code} names it, such as {@code KeyW}.
     * @param down {@code true} if pressed, {@code false} if released.
     * @param text The character it types with the present layout, empty if none and at a release.
     */
    void onKey(String code, boolean down, String text);

    /**
     * Called before a key pressed that types no character by itself, because a control or a system key is held or the
     * text field types for it, with the character printed on it. Does nothing by default.
     *
     * @param code The place of the key on the keyboard, as in {@link #onKey(String, boolean, String)}.
     * @param text The character.
     */
    default void onKeyLabel(String code, String text)
    {
        // No layout read.
    }

    /**
     * Called when the player pastes a text in the text field, while the text entry of the platform is started. Does
     * nothing by default.
     *
     * @param text The text.
     */
    default void onPaste(String text)
    {
        // No text read.
    }

    /**
     * Called when a text is typed in the text field, while the text entry of the platform is started: the keys then
     * give no text to {@link #onKey(String, boolean, String)}.
     *
     * @param text The text.
     */
    void onText(String text);

    /**
     * Called when the player erases characters, a key repeat included, with the backspace key or the on-screen
     * keyboard; the latter also gives the key.
     *
     * @param characters The number of characters (one or more).
     */
    void onErase(int characters);

    /**
     * Called when the text the input method composes changes.
     *
     * @param text The text, empty once it is typed or cancelled.
     * @param caret The index of the {@code char} the caret stands before.
     */
    void onComposition(String text, int caret);

    /**
     * Called when the mouse moves over the canvas, or when one of its buttons changes.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param buttons The buttons held, as {@code MouseEvent.buttons} gives them: {@code 1} for the left one, {@code 2}
     *            for the right one, {@code 4} for the middle one, {@code 8} and {@code 16} for the two on the side.
     */
    void onMouse(double x, double y, int buttons);

    /**
     * Called when the mouse leaves the canvas.
     */
    void onMouseLeave();

    /**
     * Called when the wheel turns.
     *
     * @param notches The number of notches, positive toward the player, a part of one on a touchpad.
     */
    void onWheel(double notches);

    /**
     * Called when a finger or a pen touches the canvas.
     *
     * @param id The identity of the touch, unique while it lasts.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    void onTouchDown(int id, double x, double y);

    /**
     * Called when a touch moves.
     *
     * @param id The identity of the touch.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    void onTouchMove(int id, double x, double y);

    /**
     * Called when a touch ends, or when the browser takes it.
     *
     * @param id The identity of the touch.
     * @param x The last horizontal position.
     * @param y The last vertical position.
     */
    void onTouchUp(int id, double x, double y);

    /**
     * Called when the canvas gains or loses the focus.
     *
     * @param focused {@code true} if gained.
     */
    void onFocusChanged(boolean focused);

    /**
     * Called before each iteration of the loop, where an adapter reads the devices that send no event.
     */
    void onFrame();
}
