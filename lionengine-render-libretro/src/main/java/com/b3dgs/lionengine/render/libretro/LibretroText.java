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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Lines of a text file of the loader, and the same lines without their comments (ADR-0135).
 *
 * <p>
 * The file is read as UTF-8, without a leading byte order mark; lines end with a line feed, a carriage return before
 * it is removed. Line {@code i} of the lists is line {@code i + 1} of the file.
 * </p>
 */
final class LibretroText
{
    /** Size of the read buffer. */
    private static final int BUFFER_SIZE = 4096;
    /** Byte order mark. */
    private static final char BOM = (char) 0xFEFF;
    /** Line separator. */
    private static final char LINE = '\n';
    /** Carriage return. */
    private static final char RETURN = '\r';
    /** Start of a line comment. */
    private static final String LINE_COMMENT = "//";
    /** Start of a block comment. */
    private static final String BLOCK_START = "/*";
    /** End of a block comment. */
    private static final String BLOCK_END = "*/";

    /**
     * Reads the lines of a file.
     *
     * @param resources The resources holding the file.
     * @param file The file.
     * @return The lines, without their line feed and carriage return.
     * @throws ResourceException If the file is missing or cannot be read.
     */
    static List<String> read(Resources resources, ResourceKey file)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (InputStream input = resources.open(file))
        {
            final byte[] buffer = new byte[BUFFER_SIZE];
            int count = input.read(buffer);
            while (count >= 0)
            {
                output.write(buffer, 0, count);
                count = input.read(buffer);
            }
        }
        catch (final IOException exception)
        {
            throw new ResourceException(file, ResourceException.Reason.INACCESSIBLE, exception);
        }
        return split(new String(output.toByteArray(), StandardCharsets.UTF_8));
    }

    /**
     * Splits a text into lines.
     *
     * @param text The text.
     * @return The lines, without their line feed and carriage return, and without a leading byte order mark; a line
     *         feed at the end of the text ends the last line.
     */
    static List<String> split(String text)
    {
        final int from = !text.isEmpty() && text.charAt(0) == BOM ? 1 : 0;
        final List<String> lines = new ArrayList<>();
        int start = from;
        final int length = text.length() > from && text.charAt(text.length() - 1) == LINE ? text.length() - 1
                                                                                        : text.length();
        while (start <= length)
        {
            final int separator = text.indexOf(LINE, start);
            final int end = separator < 0 ? text.length() : separator;
            final int last = end > start && text.charAt(end - 1) == RETURN ? end - 1 : end;
            lines.add(text.substring(start, last));
            start = end + 1;
        }
        return lines;
    }

    /**
     * Returns lines without their GLSL comments: a line comment is removed, a block comment is replaced by a space and
     * may span lines.
     *
     * @param lines The lines.
     * @return The lines without comments, as many.
     */
    static List<String> withoutComments(List<String> lines)
    {
        final List<String> code = new ArrayList<>(lines.size());
        boolean block = false;
        for (int i = 0; i < lines.size(); i++)
        {
            final String line = lines.get(i);
            final StringBuilder text = new StringBuilder(line.length());
            int index = 0;
            while (index < line.length())
            {
                if (block)
                {
                    final int end = line.indexOf(BLOCK_END, index);
                    block = end < 0;
                    index = block ? line.length() : end + BLOCK_END.length();
                }
                else
                {
                    index = code(line, index, text);
                    block = line.startsWith(BLOCK_START, index);
                    index = block ? index + BLOCK_START.length() : line.length();
                }
            }
            code.add(text.toString());
        }
        return code;
    }

    /**
     * Copies the code of a line from an index to the next comment.
     *
     * @param line The line.
     * @param from The index of the first character of code.
     * @param text The code being built, receiving the code and a space for a block comment.
     * @return The index of the comment, the length of the line without comment.
     */
    private static int code(String line, int from, StringBuilder text)
    {
        final int lineComment = line.indexOf(LINE_COMMENT, from);
        final int blockComment = line.indexOf(BLOCK_START, from);
        final int end;
        if (blockComment >= 0 && (lineComment < 0 || blockComment < lineComment))
        {
            end = blockComment;
            text.append(line, from, end).append(' ');
        }
        else
        {
            end = lineComment < 0 ? line.length() : lineComment;
            text.append(line, from, end);
        }
        return end;
    }

    /**
     * Private constructor.
     */
    private LibretroText()
    {
        throw new AssertionError();
    }
}
