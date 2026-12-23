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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What the readers of the definition files of the module share: the file named beside another one and the names of an
 * enumeration.
 */
final class DefinitionValues
{
    /** Separator of the folders of a key. */
    private static final char SLASH = '/';

    /**
     * Returns the path of a file named beside another one.
     *
     * @param key The key of the file that names it.
     * @param name The name of the file.
     * @return The path, in the folder of the key.
     */
    static String beside(ResourceKey key, String name)
    {
        final int folder = key.path().lastIndexOf(SLASH);
        return folder < 0 ? name : key.path().substring(0, folder + 1) + name;
    }

    /**
     * Gives the names of the values of an enumeration, for a choice.
     *
     * @param values The values.
     * @return The names, in order.
     */
    static String[] names(Enum<?>[] values)
    {
        final String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++)
        {
            names[i] = values[i].name();
        }
        return names;
    }

    /**
     * Private constructor.
     */
    private DefinitionValues()
    {
        throw new UnsupportedOperationException();
    }
}
