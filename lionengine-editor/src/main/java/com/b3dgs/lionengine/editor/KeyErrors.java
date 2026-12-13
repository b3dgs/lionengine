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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * Turns a resource that a data file names and that cannot be read into an error of the file, located at the value
 * that names it (ADR-0384): the first text of the file, in the order of the file, equal to the path of the key of the
 * resource, with the member that holds it as parameter; the root of the file when no text names it.
 */
final class KeyErrors
{
    /**
     * Returns the error of a data file for a resource it names.
     *
     * @param root The root of the file.
     * @param exception The exception of the resource.
     * @return The error, located at the value naming the resource, its cause the exception.
     */
    static DefinitionException of(JsonValue root, ResourceException exception)
    {
        final Found found = find(root, null, exception.getKey().path());
        final DefinitionException error;
        if (found == null)
        {
            error = new DefinitionException(exception.getMessage(), root, null, null);
        }
        else
        {
            error = new DefinitionException(exception.getMessage(), found.value(), null, found.member());
        }
        error.initCause(exception);
        return error;
    }

    /**
     * Finds the first text equal to a path in a value.
     *
     * @param value The value.
     * @param member The member holding the value, {@code null} for the root.
     * @param path The path of the key.
     * @return The text found and its member, {@code null} if none.
     */
    private static Found find(JsonValue value, String member, String path)
    {
        final Found found;
        switch (value.getKind())
        {
            case STRING -> found = path.equals(value.asString()) ? new Found(value, member) : null;
            case OBJECT -> found = findMember(value.asObject(), path);
            case ARRAY -> found = findElement(value.asArray(), member, path);
            default -> found = null;
        }
        return found;
    }

    /**
     * Finds the first text equal to a path in the members of an object.
     *
     * @param object The object.
     * @param path The path of the key.
     * @return The text found and its member, {@code null} if none.
     */
    private static Found findMember(JsonObject object, String path)
    {
        Found found = null;
        final int count = object.size();
        for (int i = 0; found == null && i < count; i++)
        {
            found = find(object.getValue(i), object.getKey(i), path);
        }
        return found;
    }

    /**
     * Finds the first text equal to a path in the elements of an array.
     *
     * @param array The array.
     * @param member The member holding the array.
     * @param path The path of the key.
     * @return The text found and the member of the array, {@code null} if none.
     */
    private static Found findElement(JsonArray array, String member, String path)
    {
        Found found = null;
        final int count = array.size();
        for (int i = 0; found == null && i < count; i++)
        {
            found = find(array.get(i), member, path);
        }
        return found;
    }

    /**
     * Private constructor.
     */
    private KeyErrors()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * A text found and the member holding it.
     *
     * @param value The text.
     * @param member The member, {@code null} for the root.
     */
    private record Found(JsonValue value, String member)
    {
        // Data only.
    }
}
