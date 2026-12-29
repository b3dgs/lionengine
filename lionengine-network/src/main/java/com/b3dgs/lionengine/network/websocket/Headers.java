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
package com.b3dgs.lionengine.network.websocket;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The first line and the headers of an HTTP request or answer that opens a WebSocket (RFC 6455, section 4).
 */
final class Headers
{
    /** Largest size, in bytes. */
    static final int MAX_SIZE = 16_384;
    /** End of a line. */
    private static final String LINE = "\r\n";
    /** The lines. */
    private static final Pattern LINES = Pattern.compile(LINE);
    /** End of the headers. */
    private static final String END = LINE + LINE;
    /** Separator of the values of a header. */
    private static final String SEPARATOR = ",";

    /** What is received until now. */
    private final StringBuilder text = new StringBuilder();
    /** The values by name in lower case, once whole. */
    private final Map<String, String> values = new HashMap<>();
    /** The first line, once whole. */
    private String start = "";

    /**
     * Creates empty headers.
     */
    Headers()
    {
        super();
    }

    /**
     * Reads the headers, and leaves what follows them.
     *
     * @param input The bytes received, in read mode.
     * @return {@code true} once whole.
     * @throws WebSocketFault If too long, or not headers.
     */
    boolean read(ByteBuffer input) throws WebSocketFault
    {
        boolean whole = false;
        while (!whole && input.hasRemaining())
        {
            // A header is in ISO 8859-1, whose bytes are the first characters.
            text.append((char) Byte.toUnsignedInt(input.get()));
            final int index = text.length() - END.length();
            whole = index >= 0 && text.indexOf(END, index) >= 0;
        }
        if (text.length() > MAX_SIZE)
        {
            throw new WebSocketFault(WebSocket.LOST, "Headers too long");
        }
        if (whole)
        {
            parse();
        }
        return whole;
    }

    /**
     * Returns the first line.
     *
     * @return The line, empty until whole.
     */
    String getStart()
    {
        return start;
    }

    /**
     * Returns the value of a header.
     *
     * @param name The name, in lower case.
     * @return The value, those of a repeated header separated by commas, {@code null} without it.
     */
    String get(String name)
    {
        return values.get(name);
    }

    /**
     * Tells whether a header has a value among those it lists.
     *
     * @param name The name, in lower case.
     * @param value The value, whatever its case.
     * @return {@code true} if listed.
     */
    boolean hasValue(String name, String value)
    {
        boolean found = false;
        for (final String current : String.valueOf(values.get(name)).split(SEPARATOR))
        {
            found = found || value.equalsIgnoreCase(current.trim());
        }
        return found;
    }

    /**
     * Reads the lines.
     *
     * @throws WebSocketFault If one is no header.
     */
    private void parse() throws WebSocketFault
    {
        final String[] lines = LINES.split(text);
        start = lines.length > 0 ? lines[0] : "";
        for (int i = 1; i < lines.length; i++)
        {
            final int separator = lines[i].indexOf(':');
            if (separator <= 0)
            {
                throw new WebSocketFault(WebSocket.LOST, "Invalid header: " + lines[i]);
            }
            final String name = lines[i].substring(0, separator).toLowerCase(Locale.ROOT);
            final String value = lines[i].substring(separator + 1).trim();
            final String previous = values.get(name);
            values.put(name, previous == null ? value : previous + SEPARATOR + value);
        }
    }
}
