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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Runs the launcher of the editor over fake standard output and error, as a test sees a command line.
 *
 * @param code The exit code.
 * @param out The standard output, line feeds normalized to {@code \n}.
 * @param err The standard error, line feeds normalized to {@code \n}.
 */
record Launch(int code, String out, String err)
{
    /**
     * Runs a command with the extension of the engine modules.
     *
     * @param args The command and its arguments.
     * @return The result.
     */
    static Launch engine(String... args)
    {
        return run(args, new EngineExtension());
    }

    /**
     * Runs a command over a registry filled by these extensions alone.
     *
     * @param args The command and its arguments.
     * @param extensions The extensions.
     * @return The result.
     */
    static Launch run(String[] args, EditorExtension... extensions)
    {
        return run("", args, extensions);
    }

    /**
     * Runs a command over a registry filled by these extensions alone, with a standard input.
     *
     * @param input The standard input.
     * @param args The command and its arguments.
     * @param extensions The extensions.
     * @return The result.
     */
    static Launch run(String input, String[] args, EditorExtension... extensions)
    {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            final EditorRegistry registry = new EditorRegistry();
            for (final EditorExtension extension : extensions)
            {
                extension.register(registry);
            }
            code = CommandLine.run(args,
                                   registry,
                                   new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                                   outStream,
                                   errStream);
        }
        return new Launch(code, normalize(out), normalize(err));
    }

    /**
     * Returns the text of a stream, line feeds normalized.
     *
     * @param stream The stream.
     * @return The text.
     */
    private static String normalize(ByteArrayOutputStream stream)
    {
        return stream.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
