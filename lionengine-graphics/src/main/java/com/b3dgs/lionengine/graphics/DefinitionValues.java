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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What the readers of the definition files of the module share: the resource keys, the members of an optional group
 * and the names of an enumeration.
 */
final class DefinitionValues
{
    /** Separator of the folders of a key. */
    private static final char SLASH = '/';

    /**
     * Reads a member that is a resource key.
     *
     * @param configuration The configuration of the object that holds the member.
     * @param parameter The parameter of the member.
     * @return The key.
     * @throws DefinitionException If the member is missing or not a valid resource key, located at it.
     */
    static ResourceKey readKey(Configuration configuration, Parameter<String> parameter)
    {
        final String path = parameter.read(configuration);
        try
        {
            return new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = configuration.createError(parameter.getName(), exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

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
     * Reads an integer member of a group, the default of its parameter when the group is absent.
     *
     * @param group The configuration of the group, {@code null} if absent.
     * @param parameter The parameter of the member.
     * @return The value.
     */
    static int readInt(Configuration group, Parameter<Integer> parameter)
    {
        return group == null ? parameter.getDefault().intValue() : parameter.readInt(group);
    }

    /**
     * Reads a real member of a group, the default of its parameter when the group is absent.
     *
     * @param group The configuration of the group, {@code null} if absent.
     * @param parameter The parameter of the member.
     * @return The value.
     */
    static double readDouble(Configuration group, Parameter<Double> parameter)
    {
        return group == null ? parameter.getDefault().doubleValue() : parameter.readDouble(group);
    }

    /**
     * Reads a boolean member of a group, the default of its parameter when the group is absent.
     *
     * @param group The configuration of the group, {@code null} if absent.
     * @param parameter The parameter of the member.
     * @return The value.
     */
    static boolean readBoolean(Configuration group, Parameter<Boolean> parameter)
    {
        return group == null ? parameter.getDefault().booleanValue() : parameter.readBoolean(group);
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
