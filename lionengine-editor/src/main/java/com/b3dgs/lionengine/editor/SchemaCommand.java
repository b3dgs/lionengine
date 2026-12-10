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
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.List;

import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;

/**
 * The command {@code schema <folder>}: writes the JSON Schema (draft 2020-12) of each format of the registry that
 * publishes its schema, as {@code <folder>/<format>.schema.json}, and of each trait id whose factory declares one, as
 * {@code <folder>/traits/<namespace>.<name>.schema.json} (REQ-EDIT-010, ADR-0331 decision 5, editor-command-line.md).
 *
 * <p>
 * Each written file is named on the standard output, one line each, in registration order. A file that exists is
 * replaced. Exit code {@link CommandLine#SUCCESS}, or {@link CommandLine#USAGE} when a file cannot be written.
 * </p>
 */
final class SchemaCommand
{
    /** Suffix of a schema file. */
    static final String SUFFIX = ".schema.json";
    /** Sub-folder of the schemas of the trait ids. */
    static final String TRAITS = "traits";

    /** The registry. */
    private final EditorRegistry registry;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;

    /**
     * Creates the command.
     *
     * @param registry The registry of the formats and the trait factories.
     * @param out The standard output.
     * @param err The standard error.
     */
    SchemaCommand(EditorRegistry registry, PrintStream out, PrintStream err)
    {
        this.registry = registry;
        this.out = out;
        this.err = err;
    }

    /**
     * Runs the command.
     *
     * @param folder The folder receiving the files.
     * @return The exit code.
     */
    int run(File folder)
    {
        final TraitFactoryRegistry traits = registry.getTraits();
        final JsonSchemaMapping mapping = new JsonSchemaMapping(traits);
        int code = CommandLine.SUCCESS;
        try
        {
            final List<String> formats = registry.getFormats();
            final int count = formats.size();
            for (int i = 0; i < count; i++)
            {
                final String format = formats.get(i);
                final Schema schema = registry.getSchema(format);
                if (schema != null)
                {
                    write(folder, format + SUFFIX, mapping.write(format, schema));
                }
            }
            final File traitsFolder = new File(folder, TRAITS);
            final List<String> ids = traits.getIds();
            final int size = ids.size();
            for (int i = 0; i < size; i++)
            {
                final String id = ids.get(i);
                final Schema schema = traits.getSchema(id);
                if (schema != null)
                {
                    write(traitsFolder, id.replace(':', '.') + SUFFIX, mapping.write(id, schema));
                }
            }
        }
        catch (final IOException exception)
        {
            err.println("Cannot write the schemas to " + folder.getPath() + ": " + describe(exception));
            code = CommandLine.USAGE;
        }
        return code;
    }

    /**
     * Describes an output error for the report.
     *
     * @param exception The error.
     * @return Its message, its class name if it has none.
     */
    private static String describe(IOException exception)
    {
        final String message = exception.getMessage();
        return message == null ? exception.getClass().getName() : message;
    }

    /**
     * Writes a schema file, creating its folder.
     *
     * @param folder The folder of the file.
     * @param name The name of the file.
     * @param bytes The document.
     * @throws IOException If the folder or the file cannot be written.
     */
    private void write(File folder, String name, byte[] bytes) throws IOException
    {
        final File file = new File(folder, name);
        Files.createDirectories(folder.toPath());
        Files.write(file.toPath(), bytes);
        out.println(file.getPath());
    }
}
