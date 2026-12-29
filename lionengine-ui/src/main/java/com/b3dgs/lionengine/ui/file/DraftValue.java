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
package com.b3dgs.lionengine.ui.file;

import com.b3dgs.lionengine.ui.ChoiceValues;

/**
 * The one value of a choice in a draft.
 */
final class DraftValue implements ChoiceValues
{
    /**
     * Creates the value.
     *
     * @return The value.
     */
    static ChoiceValues create()
    {
        return new DraftValue();
    }

    /**
     * Creates the value.
     */
    private DraftValue()
    {
        super();
    }

    @Override
    public int size()
    {
        return 1;
    }

    @Override
    public void get(int index, StringBuilder builder)
    {
        builder.append("Value");
    }
}
