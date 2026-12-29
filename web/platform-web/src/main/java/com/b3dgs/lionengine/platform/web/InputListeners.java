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

import com.b3dgs.lionengine.platform.PlatformListeners;

/**
 * Input listeners of the platform, told in the order they were added; a listener may add or remove one. Plain Java.
 */
final class InputListeners implements WebInputListener
{
    /** Listeners; replaced, never modified. */
    private WebInputListener[] listeners = new WebInputListener[0];
    /** Told the focus after the listeners. */
    private final FocusHandler focus;

    /**
     * Told the focus of the canvas.
     */
    @FunctionalInterface
    interface FocusHandler
    {
        /**
         * Called when the focus changes.
         *
         * @param focused {@code true} if gained.
         */
        void onFocusChanged(boolean focused);
    }

    /**
     * Creates the listeners, none yet.
     *
     * @param focus Told the focus after them.
     */
    InputListeners(FocusHandler focus)
    {
        super();
        this.focus = focus;
    }

    /**
     * Adds a listener.
     *
     * @param listener The listener.
     */
    void add(WebInputListener listener)
    {
        listeners = PlatformListeners.added(listeners, listener);
    }

    /**
     * Removes a listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void remove(WebInputListener listener)
    {
        listeners = PlatformListeners.removed(listeners, listener);
    }

    @Override
    public void onKey(String code, boolean down, String text)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onKey(code, down, text);
        }
    }

    @Override
    public void onKeyLabel(String code, String text)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onKeyLabel(code, text);
        }
    }

    @Override
    public void onPaste(String text)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onPaste(text);
        }
    }

    @Override
    public void onText(String text)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onText(text);
        }
    }

    @Override
    public void onErase(int characters)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onErase(characters);
        }
    }

    @Override
    public void onComposition(String text, int caret)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onComposition(text, caret);
        }
    }

    @Override
    public void onMouse(double x, double y, int buttons)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onMouse(x, y, buttons);
        }
    }

    @Override
    public void onMouseLeave()
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onMouseLeave();
        }
    }

    @Override
    public void onWheel(double notches)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onWheel(notches);
        }
    }

    @Override
    public void onTouchDown(int id, double x, double y)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onTouchDown(id, x, y);
        }
    }

    @Override
    public void onTouchMove(int id, double x, double y)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onTouchMove(id, x, y);
        }
    }

    @Override
    public void onTouchUp(int id, double x, double y)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onTouchUp(id, x, y);
        }
    }

    @Override
    public void onFrame()
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onFrame();
        }
    }
    @Override
    public void onFocusChanged(boolean focused)
    {
        for (final WebInputListener listener : listeners)
        {
            listener.onFocusChanged(focused);
        }
        focus.onFocusChanged(focused);
    }
}
