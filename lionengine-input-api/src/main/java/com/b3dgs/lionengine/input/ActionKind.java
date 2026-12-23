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
package com.b3dgs.lionengine.input;

/**
 * Kind of an {@link Action}: what game logic reads from it (REQ-IN-001, REQ-IN-004, ADR-0035, ADR-0096, ADR-0098,
 * ADR-0472).
 *
 * @since 11.0.0
 */
public enum ActionKind
{
    /**
     * A button: down or up, with a pressed and a released edge per update step ({@link InputState#isDown(Action)},
     * {@link InputState#wasPressed(Action)}, {@link InputState#wasReleased(Action)}). It binds buttons and gamepad
     * axes, each axis held from a threshold on ({@link BindingsBuilder#bindThreshold(Action, int, int, double)}).
     */
    DIGITAL,
    /**
     * An axis: a value in {@code [-1, 1]} taken from the binding of largest magnitude, read with {@link
     * InputState#getValue(Action)}. It binds buttons, each giving {@code 1} or {@code -1} while held, and gamepad axes
     * with a dead zone ({@link BindingsBuilder#bind(Action, int...)}, {@link BindingsBuilder#bindNegative(Action,
     * int...)}, {@link BindingsBuilder#bindAxis(Action, int, int, double)}).
     */
    ANALOG;
}
