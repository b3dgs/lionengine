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
package com.b3dgs.lionengine.editor.session;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * The group that sends the project's version of a document to a game: an {@code add} of each member of its root but
 * {@code format}, which sets the member whether the game's document holds it or not (no operation may use the root
 * pointer).
 */
final class ProjectVersion
{
    /** Separator of the tokens of a JSON Pointer. */
    private static final String SLASH = "/";
    /** Label of the group. */
    static final String LABEL = "Project version";

    /**
     * Returns the group of a root.
     *
     * @param root The root of the project's document.
     * @return The group.
     */
    static OperationGroup of(JsonObject root)
    {
        final List<Operation> operations = new ArrayList<>(root.size());
        for (int i = 0; i < root.size(); i++)
        {
            final String name = root.getKey(i);
            if (!Configuration.FORMAT.equals(name))
            {
                operations.add(Operation.add(SLASH + name.replace("~", "~0").replace(SLASH, "~1"), root.getValue(i)));
            }
        }
        return new OperationGroup(operations, LABEL);
    }

    /**
     * Private constructor.
     */
    private ProjectVersion()
    {
        throw new UnsupportedOperationException();
    }
}
