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
package com.b3dgs.lionengine.input.glfw;

/**
 * Names GLFW gives the keys under the keyboard layout of the player, {@code glfwGetKeyName}, replaced in the tests that
 * have no window (ADR-0472).
 */
@FunctionalInterface
interface KeyNames
{
    /**
     * Returns the name of a printable key. On the thread that initialized GLFW, the loop thread.
     *
     * @param token The GLFW key token.
     * @return The character the key types without modifier, in lower case for a letter, {@code null} if it types none.
     */
    String get(int token);
}
