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
package com.b3dgs.lionengine.examples.debug;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.debug.DebugOverlay;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.Platform;

/**
 * The keyboard of {@link DebugOverlayDesktop}: {@code F3} shows and hides the debug overlay (REQ-DEBUG-001,
 * REQ-IN-002).
 *
 * @since 11.0.0
 */
final class DebugKeys
{
    /** Shows and hides the overlay. */
    static final Action TOGGLE = new Action(0, "debug", ActionKind.DIGITAL);

    /**
     * Creates the state of the keyboard.
     *
     * @return The input state, {@code F3} bound to {@link #TOGGLE}.
     */
    static InputState createInput()
    {
        return new InputState(new BindingsBuilder().bind(TOGGLE, Key.F3).build());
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
     * Creates the loop hook that shows and hides an overlay on {@link #TOGGLE}, after each step.
     *
     * @param input The input state.
     * @param overlay The overlay.
     * @return The hook, for the wiring of the game.
     */
    static LoopHook createToggle(InputState input, DebugOverlay overlay)
    {
        return new LoopHook()
        {
            @Override
            public void afterStep()
            {
                if (input.wasPressed(TOGGLE))
                {
                    overlay.setVisible(!overlay.isVisible());
                }
            }
        };
    }

    /**
     * Private constructor.
     */
    private DebugKeys()
    {
        throw new UnsupportedOperationException();
    }
}
