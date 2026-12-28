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
package com.b3dgs.lionengine.platform.awt;

import java.awt.Canvas;
import java.awt.im.InputMethodRequests;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Canvas of the window, which lets the input method of the system compose while the game asks for a text (ADR-0550).
 */
@SuppressWarnings("serial")
final class AwtCanvas extends Canvas
{
    /** Answers to the input method, holding {@code null} while the game asks for no text. */
    private final transient AtomicReference<InputMethodRequests> answers = new AtomicReference<>();

    /**
     * Creates the canvas, without answers.
     */
    AwtCanvas()
    {
        super();
    }

    /**
     * Sets the answers to the input method.
     *
     * @param requests The answers, {@code null} for none.
     */
    void setRequests(InputMethodRequests requests)
    {
        answers.set(requests);
    }

    @Override
    public InputMethodRequests getInputMethodRequests()
    {
        return answers.get();
    }
}
