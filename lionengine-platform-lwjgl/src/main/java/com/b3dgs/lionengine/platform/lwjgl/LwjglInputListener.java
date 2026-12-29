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

/**
 * Receiver of the keyboard, the mouse and the focus of the window of an {@link LwjglPlatform}, for an input adapter
 * such as {@code GlfwInput} of {@code input-glfw} (ADR-0035, ADR-0124, ADR-0129, ADR-0351, REQ-IN-002, REQ-IN-009).
 *
 * <p>
 * Added with {@link LwjglPlatform#addInputListener(LwjglInputListener)}. GLFW reports the input of the window while
 * the platform handles the window events, at the start of each frame, on the thread that runs the loop: every method
 * is called there, for every listener in the order they were added, in the order of the events, from the start of the
 * platform until its window closes. Codes are the values of GLFW 3 as plain integers, no LWJGL type: a key is a GLFW
 * key token ({@code GLFW_KEY_*}), which names a key by its position on a US keyboard whatever the layout of the
 * keyboard, and a mouse button is a GLFW mouse button number. Positions are in device pixels of the surface, as the
 * platform reports its size (ADR-0043). A typed character is a Unicode code point, as the layout and the
 * modifiers of the keyboard give it (REQ-IN-008, ADR-0205).
 * </p>
 *
 * @since 11.0.0
 */
public interface LwjglInputListener
{
    /**
     * Receives the press or the release of a key. The repeats of a key held down are given by
     * {@link #onKeyRepeated(int)}, and a key without a GLFW key token is not given.
     *
     * @param key The GLFW key token, such as {@code GLFW_KEY_SPACE} ({@code 32}): a position on a US keyboard, from
     *            {@code 32} ({@code GLFW_KEY_SPACE}) to {@code 348} ({@code GLFW_KEY_LAST}).
     * @param pressed {@code true} for a press, {@code false} for a release.
     */
    void onKey(int key, boolean pressed);

    /**
     * Receives a repeat of a key held down, as the system repeats it (REQ-IN-021, ADR-0593). Does nothing by default,
     * for a listener that edits no text.
     *
     * @param key The GLFW key token, pressed before.
     */
    default void onKeyRepeated(int key)
    {
        // No repeat read.
    }

    /**
     * Receives a typed character: the character the keyboard layout and the modifiers give, the repeats of a key held
     * down included, and no control key (backspace, enter and tab are keys, given by {@link #onKey(int, boolean)}).
     *
     * @param codePoint The Unicode code point of the character, not a control character.
     */
    void onCharacter(int codePoint);

    /**
     * Called when the player erases the character before the caret: a press of the backspace key, after its {@link
     * #onKey(int, boolean)}, and each of its repeats.
     */
    void onErase();

    /**
     * Called when the text the input method of the system composes changes, while the text entry of the platform is
     * started. The characters accepted come through {@link #onCharacter(int)}.
     *
     * @param text The text composed, empty once it is typed or cancelled.
     * @param caret The index of the {@code char} the caret stands before.
     */
    void onComposition(String text, int caret);

    /**
     * Receives the press or the release of a mouse button.
     *
     * @param button The GLFW mouse button number, from {@code 0} ({@code GLFW_MOUSE_BUTTON_1}, the left button):
     *            {@code 1} is the right button ({@code GLFW_MOUSE_BUTTON_2}), {@code 2} the middle one
     *            ({@code GLFW_MOUSE_BUTTON_3}), up to {@code 7} ({@code GLFW_MOUSE_BUTTON_8}).
     * @param pressed {@code true} for a press, {@code false} for a release.
     */
    void onMouseButton(int button, boolean pressed);

    /**
     * Receives a position of the mouse cursor, when it moves over the window content (entering it included), and,
     * where the system reports it, outside the content while a mouse button is held.
     *
     * @param x The horizontal position in device pixels of the surface, from the left edge of the window content.
     * @param y The vertical position in device pixels of the surface, from the top edge of the window content, Y down.
     */
    void onCursorMoved(double x, double y);

    /**
     * Receives the exit of the mouse cursor from the window content.
     */
    void onCursorExited();

    /**
     * Receives a change of the focus of the window, which gives it the keyboard.
     *
     * @param focused {@code true} if the window gained the focus, {@code false} if it lost it.
     */
    void onFocusChanged(boolean focused);

    /**
     * Receives a scroll of the mouse wheel or a touchpad over the window, as GLFW reports it (ADR-0351). Does nothing
     * by default, for a listener that reads no wheel.
     *
     * @param xOffset The horizontal offset, in notches of a wheel (a fraction for a smooth wheel or a touchpad),
     *            positive to the right.
     * @param yOffset The vertical offset, in notches of a wheel (a fraction for a smooth wheel or a touchpad), positive
     *            away from the user (the wheel turned up).
     */
    default void onScroll(double xOffset, double yOffset)
    {
        // No wheel read.
    }
}
