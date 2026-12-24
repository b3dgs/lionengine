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
package com.b3dgs.lionengine.graphics.skeleton;

import com.b3dgs.lionengine.Checks;

/**
 * The names of a skeleton: those of its bones, its slots, its attachments and its animations.
 */
final class SkeletonNames
{
    /**
     * Checks that a name is written.
     *
     * @param name The name.
     * @param what What it names, for the message: a constant.
     * @return The name.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    static String check(String name, String what)
    {
        Checks.notNull(name, what);
        if (name.isEmpty())
        {
            throw new IllegalArgumentException(what + " must not be empty");
        }
        return name;
    }

    /**
     * Private constructor.
     */
    private SkeletonNames()
    {
        throw new UnsupportedOperationException();
    }
}
