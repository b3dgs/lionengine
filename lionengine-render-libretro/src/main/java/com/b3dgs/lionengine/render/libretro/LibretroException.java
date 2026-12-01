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
package com.b3dgs.lionengine.render.libretro;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Invalid or unsupported content of a libretro shader file or preset (ADR-0135, REQ-FILTER-008).
 *
 * <p>
 * The loading exception of {@code render-libretro}: the file was read, but a line is malformed, refers to something
 * missing, or asks for a feature the engine does not support (a refused preset key, another input than the original
 * frame and the previous pass, a version of the shading language other than the GLSL ES 1.00 subset). It names the
 * file and the line, from {@code 1}; the message ends with {@code (path:line)}. A missing or unreadable file is not a
 * loading error: it is the resource exception of {@code resources}. Immutable; may be thrown on any thread. Not meant
 * to be serialized: no {@code serialVersionUID} is declared (Sonar S4926).
 * </p>
 *
 * @since 11.0.0
 */
@SuppressWarnings("serial")
public final class LibretroException extends RuntimeException
{
    /**
     * Builds the message.
     *
     * @param message The description of the problem.
     * @param file The file.
     * @param line The line, from {@code 1}.
     * @return The message with its location.
     */
    private static String format(String message, ResourceKey file, int line)
    {
        return message + " (" + file + ':' + line + ')';
    }

    /** Path of the file; kept as a string so that the exception stays serializable. */
    private final String path;
    /** Line, from {@code 1}. */
    private final int line;

    /**
     * Creates the exception.
     *
     * @param message The description of the problem (never {@code null}).
     * @param file The file (never {@code null}).
     * @param line The line, from {@code 1}.
     */
    public LibretroException(String message, ResourceKey file, int line)
    {
        this(message, file, line, null);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param message The description of the problem (never {@code null}).
     * @param file The file (never {@code null}).
     * @param line The line, from {@code 1}.
     * @param cause The underlying failure, for example a refused value, {@code null} if none.
     */
    public LibretroException(String message, ResourceKey file, int line, Throwable cause)
    {
        super(format(message, file, line), cause);

        path = file.path();
        this.line = line;
    }

    /**
     * Returns the file.
     *
     * @return The key of the file (a new equal instance on each call; failures are not a hot path).
     */
    public ResourceKey getFile()
    {
        return new ResourceKey(path);
    }

    /**
     * Returns the line.
     *
     * @return The line, from {@code 1}.
     */
    public int getLine()
    {
        return line;
    }
}
