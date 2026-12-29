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
 * Listener that writes one word for each call.
 */
final class RecordingListener implements WebInputListener
{
    /** Words. */
    private final StringBuilder calls;

    /**
     * Creates the listener.
     *
     * @param calls Where the words are written.
     */
    RecordingListener(StringBuilder calls)
    {
        super();
        this.calls = calls;
    }

    @Override
    public void onKey(String code, boolean down, String text)
    {
        calls.append("key ");
    }

    @Override
    public void onKeyLabel(String code, String text)
    {
        calls.append("label ");
    }

    @Override
    public void onPaste(String text)
    {
        calls.append("paste ");
    }

    @Override
    public void onText(String text)
    {
        calls.append("text ");
    }

    @Override
    public void onErase(int characters)
    {
        calls.append("erase ");
    }

    @Override
    public void onComposition(String text, int caret)
    {
        calls.append("composition ");
    }

    @Override
    public void onMouse(double x, double y, int buttons)
    {
        calls.append("mouse ");
    }

    @Override
    public void onMouseLeave()
    {
        calls.append("leave ");
    }

    @Override
    public void onWheel(double notches)
    {
        calls.append("wheel ");
    }

    @Override
    public void onTouchDown(int id, double x, double y)
    {
        calls.append("down ");
    }

    @Override
    public void onTouchMove(int id, double x, double y)
    {
        calls.append("move ");
    }

    @Override
    public void onTouchUp(int id, double x, double y)
    {
        calls.append("up ");
    }

    @Override
    public void onFocusChanged(boolean focused)
    {
        calls.append("focus ");
    }

    @Override
    public void onFrame()
    {
        calls.append("frame ");
    }
}
