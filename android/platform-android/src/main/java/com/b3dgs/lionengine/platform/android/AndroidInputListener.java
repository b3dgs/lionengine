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
package com.b3dgs.lionengine.platform.android;

import android.view.KeyEvent;
import android.view.MotionEvent;

/**
 * Receiver of the input of the surface of an {@link AndroidPlatform}: its key events, touch events, generic motion
 * events and window focus, for an input adapter such as {@code AndroidInput} of {@code input-android} (ADR-0035,
 * ADR-0114, ADR-0122, REQ-IN-002).
 *
 * <p>
 * Added with {@link AndroidPlatform#addInputListener(AndroidInputListener)}. Every method is called on the main thread
 * by the surface ({@link AndroidPlatform#getView()}), once the platform has started, before the surface's own handling:
 * an event is offered to the listeners in the order they were added until one consumes it. The back key reaches the
 * listeners too, whatever they return: the platform then posts its close request, as it does without a listener. From
 * API 33, where the back callback replaces the back key for a game that opts in for it (and for every game targeting
 * API 36 or higher), the platform gives each back callback to the listeners as a down event followed by an up event of
 * {@link KeyEvent#KEYCODE_BACK}, before its close request. The events belong to Android: a listener reads them during
 * the call and keeps no reference.
 * </p>
 *
 * @since 11.0.0
 */
public interface AndroidInputListener
{
    /**
     * Receives a key event of the surface: a key down (with its repeat count) or a key up.
     *
     * @param event The key event (never {@code null}).
     * @return {@code true} if the key is consumed: neither the next listeners nor the system act on it (the back key
     *         excepted), {@code false} to pass it on.
     */
    boolean onKey(KeyEvent event);

    /**
     * Receives a touch event of the surface, positions in pixels of the surface from its top-left corner.
     *
     * @param event The touch event (never {@code null}).
     * @return {@code true} if the event is consumed, {@code false} to pass it on.
     */
    boolean onTouch(MotionEvent event);

    /**
     * Receives a generic motion event of the surface: joystick axes of a gamepad, hover of a mouse.
     *
     * @param event The generic motion event (never {@code null}).
     * @return {@code true} if the event is consumed, {@code false} to pass it on.
     */
    boolean onGenericMotion(MotionEvent event);

    /**
     * Called when the input method, such as the on-screen keyboard, types a text, while the text entry of the platform
     * is started. An input method may also send keys, which come through {@link #onKey(KeyEvent)}.
     *
     * @param text The text, which may hold line breaks.
     */
    void onText(String text);

    /**
     * Called when the input method erases characters already typed.
     *
     * @param characters The number of characters before the caret (one or more).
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
     * Receives a change of the focus of the window of the surface. Every listener receives it.
     *
     * @param focused {@code true} if the window gained the focus, {@code false} if it lost it.
     */
    void onFocusChanged(boolean focused);
}
