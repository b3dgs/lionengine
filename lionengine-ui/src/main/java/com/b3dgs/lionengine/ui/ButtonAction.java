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
 * What a {@link Button} or an {@link ImageButton} does when the player activates it, given to the button by the game so
 * that a menu needs no choice by the id of the widget (REQ-UI-005, ADR-0477).
 *
 * <p>
 * Called synchronously during {@link UiScreen#update(UiInput, double)}, on the runtime thread, after the page of the
 * button, if any, was opened and before the listener of the screen is told ({@link UiListener#onActivated(Widget)}). It
 * may do what the listener may: change the widgets, open or close pages, or close the screen, after which the listener
 * is not told. An exception it throws leaves the update.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ButtonAction
{
    /**
     * Runs the action, once per activation of the button.
     */
    void run();
}
