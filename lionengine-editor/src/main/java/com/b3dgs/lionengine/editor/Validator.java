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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.function.Function;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The check of the command {@code validate} as an API: reads a data file with the engine's reader of its format and
 * gives its format and its problem (REQ-EDIT-010, ADR-0341 decisions 3 and 4, ADR-0361). The command and the
 * {@link Workspace} run this same code.
 *
 * <p>
 * The file is read by the strict {@link JsonReader} of {@code core}, its path as source; a file that is not valid JSON
 * has a problem and no format. A file whose root is an object with a text member
 * {@value com.b3dgs.lionengine.Configuration#FORMAT} naming a format of the registry is read by the
 * {@link FormatReader} of that format, as a {@link DataFile} with the resources of its resource root
 * ({@link EditorRegistry#getRoots()}), else of its own folder; the {@link DefinitionException} the reader throws is
 * the problem of the file. Any other file has its format, or none, and no problem.
 * </p>
 *
 * <p>
 * Not thread-safe: one thread uses it at a time, as the readers of the registry it calls.
 * </p>
 *
 * @since 11.0.0
 */
public final class Validator
{
    /** The registry. */
    private final EditorRegistry registry;
    /** The JSON reader. */
    private final JsonReader reader = new JsonReader();

    /**
     * Creates the check of the data files of a registry.
     *
     * @param registry The registry of the formats and the resource roots, filled by the extensions (never
     *            {@code null}).
     * @throws IllegalArgumentException If the registry is {@code null}.
     */
    public Validator(EditorRegistry registry)
    {
        Checks.notNull(registry, "Registry");
        this.registry = registry;
    }

    /**
     * Checks a data file, read with the resources of its resource root, else of its own folder, as the command
     * {@code validate} does: the file and those it names as they are on the disk.
     *
     * @param file The file (never {@code null}).
     * @return The file, its format and its problem; the problem names the file as given.
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IOException If the file cannot be read.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the reader of its format cannot read a resource it
     *             needs, which no engine reader of {@link EngineExtension} lets out.
     */
    public ProjectFile check(File file) throws IOException
    {
        Checks.notNull(file, "File");
        return check(file, null, Files.readAllBytes(file.toPath()), DataFiles.NONE_EDITED);
    }

    /**
     * Checks the content of a data file.
     *
     * @param file The file, its path the source of the reports.
     * @param fallback The folder serving the file when no folder holding it is a resource root, {@code null} for the
     *            folder of the file.
     * @param bytes The content of the file.
     * @param edited Gives the bytes of a file of the same resources as edited, {@code null} to read the file.
     * @return The file, its format and its problem.
     */
    ProjectFile check(File file, File fallback, byte[] bytes, Function<ResourceKey, byte[]> edited)
    {
        final String source = file.getPath();
        String format = null;
        Problem problem = null;
        try
        {
            final JsonValue root = reader.read(bytes, source);
            format = DataFiles.formatOf(root);
            final FormatReader formatReader = format == null ? null : registry.getReader(format, edited);
            if (formatReader != null)
            {
                formatReader.read(DataFiles.open(file, fallback, source, root, registry.getRoots(), edited));
            }
        }
        catch (final DefinitionException exception)
        {
            problem = Problem.of(file, exception);
        }
        return new ProjectFile(file, format, problem);
    }
}
