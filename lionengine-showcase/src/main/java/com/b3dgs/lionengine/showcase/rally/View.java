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
package com.b3dgs.lionengine.showcase.rally;

/**
 * How the court is shown: the controls follow the view, so that a paddle always moves the way its keys and the mouse
 * point on screen.
 */
enum View
{
    /** Player 1 on the left, player 2 on the right; the paddles move up and down. */
    HORIZONTAL("HORIZONTAL"),
    /** Player 1 at the bottom, player 2 at the top; the paddles move left and right. */
    VERTICAL("VERTICAL");

    /** Label shown in the menu. */
    private final String label;

    /**
     * Creates a view.
     *
     * @param label The label shown in the menu.
     */
    View(String label)
    {
        this.label = label;
    }

    /**
     * Returns the label shown in the menu.
     *
     * @return The label.
     */
    String getLabel()
    {
        return label;
    }
}
