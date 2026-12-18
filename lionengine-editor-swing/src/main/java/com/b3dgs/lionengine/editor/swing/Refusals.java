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
package com.b3dgs.lionengine.editor.swing;

import java.util.function.Supplier;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The text of a refusal shown in a tab: what a failed read or a refused change tells the user.
 */
final class Refusals
{
    /**
     * Reads something of the project that a refusal may replace: a file that is not valid, a resource that is missing.
     *
     * @param <T> The type of the value read.
     * @param reading The reading (never {@code null}).
     * @return The value read, or the refusal that stopped the reading, which is kept.
     */
    static <T> Attempt<T> attempt(Supplier<T> reading)
    {
        Attempt<T> result;
        try
        {
            result = new Attempt<>(reading.get(), null);
        }
        catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            result = new Attempt<>(null, exception);
        }
        return result;
    }

    /**
     * Describes a refusal.
     *
     * @param cause The refusal.
     * @return Its message, the name of its class if it has none.
     */
    static String describe(Exception cause)
    {
        final String message = cause.getMessage();
        return message == null ? cause.getClass().getName() : message;
    }

    /**
     * Private constructor.
     */
    private Refusals()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The result of a reading that a refusal may replace.
     *
     * @param <T> The type of the value read.
     * @param value The value read, {@code null} if the reading was refused.
     * @param refusal The refusal that stopped the reading, {@code null} if it succeeded.
     */
    record Attempt<T>(T value, RuntimeException refusal)
    {
        /**
         * Tells whether the reading was refused.
         *
         * @return {@code true} if it was.
         */
        boolean isRefused()
        {
            return refusal != null;
        }
    }
}
