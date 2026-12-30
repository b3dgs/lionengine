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
package com.b3dgs.lionengine.testsupport.take;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * A program in place of {@code ffmpeg}: writes what it reads to the file named by its last argument, after a line with
 * its arguments. With the first argument {@code fail}, ends with 3.
 */
public final class CopyEncoder
{
    /** Code of a failure. */
    public static final int FAILED = 3;

    /**
     * Runs the program.
     *
     * @param arguments The arguments of {@code ffmpeg}, after {@code fail} or not.
     * @throws IOException If the file cannot be written.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] arguments) throws IOException
    {
        if ("fail".equals(arguments[0]))
        {
            System.exit(FAILED);
        }
        final Path target = Paths.get(arguments[arguments.length - 1]);
        try (OutputStream output = Files.newOutputStream(target))
        {
            output.write((String.join(" ", arguments) + "\n").getBytes(StandardCharsets.UTF_8));
            System.in.transferTo(output);
        }
    }

    /**
     * Private constructor.
     */
    private CopyEncoder()
    {
        throw new UnsupportedOperationException();
    }
}
