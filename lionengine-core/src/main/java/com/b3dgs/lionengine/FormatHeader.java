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
package com.b3dgs.lionengine;

/**
 * The header of the files of a format: the members {@link Configuration#FORMAT} and {@link Configuration#VERSION}
 * that every definition file of the engine starts with, declared in the schema of the format by
 * {@link Schema#header(String, int)} and read together (ADR-0458, REQ-DEF-002).
 *
 * <pre>
 * static final Schema SCHEMA = new Schema();
 * static final FormatHeader HEADER = SCHEMA.header("game.armory", 2);
 * ...
 * final int version = HEADER.read(file);
 * </pre>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class FormatHeader
{
    /** The kind of the files. */
    private final String format;
    /** The highest version read. */
    private final int maxVersion;

    /**
     * Creates a header, declared by its schema.
     *
     * @param format The kind of the files (never {@code null}).
     * @param maxVersion The highest version read, from 1.
     */
    FormatHeader(String format, int maxVersion)
    {
        this.format = format;
        this.maxVersion = maxVersion;
    }

    /**
     * Reads and checks the two members of the header of a file, as {@link Configuration#checkFormat(String, int)}.
     *
     * @param file The root of the file (never {@code null}).
     * @return The version of the file, from 1 to the highest version of the format.
     * @throws DefinitionException If a member is missing or of another type, the file is of another format, or its
     *             version is not supported.
     */
    public int read(Configuration file)
    {
        return file.checkFormat(format, maxVersion);
    }
}
