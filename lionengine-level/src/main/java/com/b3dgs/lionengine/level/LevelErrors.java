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
package com.b3dgs.lionengine.level;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The errors of the reader of a level beyond those of its parameters: an error located at an element of a list, and the
 * resource keys checked at their value.
 */
final class LevelErrors
{
    /**
     * Creates an error about a value of a member, an element of a list, located at the value and naming the member as
     * the errors of its object name it.
     *
     * @param configuration The configuration of the object holding the member.
     * @param name The name of the member.
     * @param value The faulty value.
     * @param message The error description.
     * @return The error, to throw.
     */
    static DefinitionException at(Configuration configuration, String name, JsonValue value, String message)
    {
        final DefinitionException named = configuration.createError(name, message);
        return new DefinitionException(message, value, named.getId(), named.getParameter());
    }

    /**
     * Reads a resource key given by a member.
     *
     * @param configuration The configuration of the object holding the member.
     * @param name The name of the member.
     * @param text The text of the key.
     * @return The key.
     * @throws DefinitionException If the text is not a valid key, located at the member.
     */
    static ResourceKey key(Configuration configuration, String name, String text)
    {
        try
        {
            return new ResourceKey(text);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = configuration.createError(name, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads a resource key given by an element of a list.
     *
     * @param configuration The configuration of the object holding the list.
     * @param name The name of the list.
     * @param element The element, a text.
     * @return The key.
     * @throws DefinitionException If the text is not a valid key, located at the element.
     */
    static ResourceKey key(Configuration configuration, String name, JsonValue element)
    {
        try
        {
            return new ResourceKey(element.asString());
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = at(configuration, name, element, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Private constructor.
     */
    private LevelErrors()
    {
        throw new UnsupportedOperationException();
    }
}
