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
package com.b3dgs.lionengine.network.http;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * The answer of a web server to an {@link HttpRequest} (REQ-NET-019, ADR-0561). Immutable.
 *
 * @since 11.0.0
 */
public final class HttpResponse
{
    /** First status of a success. */
    private static final int SUCCESS = 200;
    /** First status after the successes. */
    private static final int REDIRECTION = 300;

    /** The status. */
    private final int status;
    /** The names then the values of the headers, two by two. */
    private final List<String> headers;
    /** The content. */
    private final byte[] content;

    /**
     * Creates an answer, by the client or by a test of a game.
     *
     * @param status The status, such as {@code 200}.
     * @param headers The names then the values of the headers, two by two, copied.
     * @param content The content, copied (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or a header has no value.
     */
    public HttpResponse(int status, List<String> headers, byte[] content)
    {
        Checks.notNull(headers, "Headers");
        Checks.notNull(content, "Content");
        if (headers.size() % 2 != 0)
        {
            throw new IllegalArgumentException("Header without value: " + headers);
        }
        this.status = status;
        this.headers = List.copyOf(headers);
        this.content = content.clone();
    }

    /**
     * Returns the status.
     *
     * @return The status, such as {@code 200} or {@code 404}.
     */
    public int getStatus()
    {
        return status;
    }

    /**
     * Tells whether the server did what was asked.
     *
     * @return {@code true} for a status in {@code [200, 299]}.
     */
    public boolean isSuccess()
    {
        return status >= SUCCESS && status < REDIRECTION;
    }

    /**
     * Returns the value of a header.
     *
     * @param name The name, whatever its case (never {@code null}).
     * @return The first value, {@code null} without this header. A page sees only the headers its browser shows.
     * @throws IllegalArgumentException If {@code name} is {@code null}.
     */
    public String getHeader(String name)
    {
        Checks.notNull(name, "Header name");
        String value = null;
        for (int i = 0; value == null && i < headers.size(); i += 2)
        {
            if (name.equalsIgnoreCase(headers.get(i)))
            {
                value = headers.get(i + 1);
            }
        }
        return value;
    }

    /**
     * Returns the content.
     *
     * @return The bytes, a new array, empty without content.
     */
    public byte[] getContent()
    {
        return content.clone();
    }

    /**
     * Returns the content as a text in UTF-8.
     *
     * @return The text.
     */
    public String getText()
    {
        return new String(content, StandardCharsets.UTF_8);
    }
}
