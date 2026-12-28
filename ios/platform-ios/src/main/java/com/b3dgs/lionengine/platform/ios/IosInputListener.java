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
package com.b3dgs.lionengine.platform.ios;

/**
 * Listener of the touches, keys and frames of {@link IosPlatform}, for an input adapter (REQ-IN-002, ADR-0543).
 *
 * <p>
 * Called on the main thread, which is the runtime thread of the loop, between two iterations.
 * </p>
 *
 * @since 11.0.0
 */
public interface IosInputListener
{
    /**
     * Called when a finger touches the view.
     *
     * @param id The identity of the finger, unique while it touches the view.
     * @param x The horizontal position in device pixels of the surface.
     * @param y The vertical position in device pixels of the surface, Y down.
     */
    void onTouchDown(long id, double x, double y);

    /**
     * Called when a finger moves on the view.
     *
     * @param id The identity of the finger.
     * @param x The horizontal position in device pixels of the surface.
     * @param y The vertical position in device pixels of the surface, Y down.
     */
    void onTouchMove(long id, double x, double y);

    /**
     * Called when a finger leaves the view, or when the system takes its touch.
     *
     * @param id The identity of the finger.
     * @param x The last horizontal position in device pixels of the surface.
     * @param y The last vertical position in device pixels of the surface, Y down.
     */
    void onTouchUp(long id, double x, double y);

    /**
     * Called when a key of a hardware keyboard is pressed or released.
     *
     * @param usage The usage of the key in the keyboard page of the USB HID tables.
     * @param down {@code true} if pressed, {@code false} if released.
     * @param characters The characters the key gives with the present layout (never {@code null}), empty at a release.
     */
    void onKey(int usage, boolean down, String characters);

    /**
     * Called when a text is typed while the text entry of the platform is started: the keys then give no characters to
     * {@link #onKey(int, boolean, String)}.
     *
     * @param text The text (never {@code null}), empty if the player only erased.
     */
    void onText(String text);

    /**
     * Called when the player erases characters, with the backspace key or the on-screen keyboard; both also give the
     * key.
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
     * Called when the application gains or loses the focus.
     *
     * @param focused {@code true} if gained.
     */
    void onFocusChanged(boolean focused);

    /**
     * Called before each iteration of the loop, where an adapter reads the devices that send no event.
     */
    void onFrame();
}
