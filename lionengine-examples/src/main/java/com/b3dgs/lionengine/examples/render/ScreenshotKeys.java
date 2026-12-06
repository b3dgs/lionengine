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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.Platform;

/**
 * The keyboard of {@link ScreenshotDesktop}: {@code F12} is the screenshot action (REQ-FE-004, REQ-IN-002).
 *
 * @since 11.0.0
 */
final class ScreenshotKeys
{
    /** Screenshot: the action of the key that saves the file. */
    static final Action SCREENSHOT = new Action(0, "screenshot", ActionKind.DIGITAL);

    /**
     * Creates the state of the keyboard.
     *
     * @return The input state, {@code F12} bound to {@link #SCREENSHOT}.
     */
    static InputState createInput()
    {
        return new InputState(new BindingsBuilder().bind(SCREENSHOT, Key.F12).build());
    }

    /**
     * Attaches the keyboard of the platform to the input state.
     *
     * @param platform The platform, with an AWT surface.
     * @param inbox The inbox of the loop.
     * @param input The input state.
     */
    static void attach(Platform platform, Inbox inbox, InputState input)
    {
        new AwtInput(platform, inbox).attach(input);
    }

    /**
     * Private constructor.
     */
    private ScreenshotKeys()
    {
        throw new UnsupportedOperationException();
    }
}
