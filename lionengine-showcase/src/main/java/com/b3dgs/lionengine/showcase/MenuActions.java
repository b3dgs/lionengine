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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.input.Action;

/**
 * The actions of a game that drive its menus: the four directions, the confirmation, the way back and the button of
 * the pointer (ADR-0223).
 *
 * <p>
 * Every game declares its own actions over the same bindings of the keys, the gamepad and the Android back key; this
 * record names the ones its menus read, for {@link MenuUi}.
 * </p>
 *
 * @param up The action that moves the choice to the option above.
 * @param down The action that moves the choice to the option below.
 * @param left The action that changes the value of the option chosen to the previous one.
 * @param right The action that changes the value of the option chosen to the next one.
 * @param confirm The action that activates the option chosen.
 * @param back The action that goes back to the previous page, or quits from the first one.
 * @param click The action of the primary button of the pointer: the left mouse button, or a finger.
 * @since 11.0.0
 */
public record MenuActions(Action up, Action down, Action left, Action right, Action confirm, Action back, Action click)
{
    // Names the actions the menus read.
}
