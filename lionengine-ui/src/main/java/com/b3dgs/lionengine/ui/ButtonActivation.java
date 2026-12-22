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
package com.b3dgs.lionengine.ui;

/**
 * The activation shared by {@link Button} and {@link ImageButton}: the page, then the action, then the listener
 * (REQ-UI-003, REQ-UI-005, ADR-0198 decision 8, ADR-0477).
 */
final class ButtonActivation
{
    /**
     * Opens the page of a button, runs its action, then tells the listener unless the action closed the screen.
     *
     * @param screen The screen of the button.
     * @param button The button.
     * @param action The action of the button, {@code null} for none.
     */
    static void activate(UiScreen screen, Widget button, ButtonAction action)
    {
        screen.openTarget(button);
        if (action != null)
        {
            action.run();
        }
        if (!screen.isClosed())
        {
            screen.activated(button);
        }
    }

    /**
     * Private constructor.
     */
    private ButtonActivation()
    {
        throw new UnsupportedOperationException();
    }
}
