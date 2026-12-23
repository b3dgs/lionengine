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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;

/**
 * What the readers of the definition files of the module share: the members of an optional group, each one its default
 * when the group is absent.
 */
final class GroupValues
{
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
     * Private constructor.
     */
    private GroupValues()
    {
        throw new UnsupportedOperationException();
    }
}
