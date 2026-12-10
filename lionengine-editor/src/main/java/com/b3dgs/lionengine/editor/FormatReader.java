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

/**
 * Reads a data file of one format with the engine's own reader of that format, to check it (ADR-0330 decision 2: the
 * editor never re-implements a rule of the engine).
 *
 * <p>
 * An implementation calls the reader of the format, which reads through the parameters of its schema (ADR-0331) and
 * makes the checks of its code, and lets its {@link com.b3dgs.lionengine.DefinitionException} out: for example
 * {@code file -> ItemCatalog.read(file.root())}. What the reader returns is not kept.
 * </p>
 *
 * <p>
 * Called on the thread that runs the command, once per file of the format.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface FormatReader
{
    /**
     * Reads a data file of the format.
     *
     * @param file The file (never {@code null}).
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not a valid file of the format, located at the
     *             faulty value.
     */
    void read(DataFile file);
}
