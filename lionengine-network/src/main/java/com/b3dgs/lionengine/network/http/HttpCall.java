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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.AsyncWork;
import com.b3dgs.lionengine.network.NetworkException;

/**
 * One request sent on a worker, through the connection of the platform: the one class the JDK, Android and the Java
 * library of the web front-end all have (ADR-0561).
 */
final class HttpCall implements AsyncWork<HttpResponse>
{
    /** Milliseconds per second. */
    private static final double MILLIS = 1000.0;
    /** Size of the reads, in bytes. */
    private static final int BUFFER = 8192;
    /** First status of an error, whose content is read from another stream. */
    private static final int ERROR = 400;

    /** The request. */
    private final HttpRequest request;

    /**
     * Creates the work.
     *
     * @param request The request.
     */
    HttpCall(HttpRequest request)
    {
        this.request = request;
    }

    @Override
    public HttpResponse execute()
    {
        try
        {
            final HttpURLConnection connection = (HttpURLConnection) URI.create(request.getUrl())
                                                                        .toURL()
                                                                        .openConnection();
            try
            {
                return exchange(connection);
            }
            finally
            {
                connection.disconnect();
            }
        }
        catch (final IOException exception)
        {
            throw new NetworkException("Request failed: " + request, exception);
        }
    }

    /**
     * Sends the request and reads the answer.
     *
     * @param connection The connection, not opened.
     * @return The answer.
     * @throws IOException If the server cannot be reached or stops answering, or its answer is too large.
     */
    private HttpResponse exchange(HttpURLConnection connection) throws IOException
    {
        final int timeout = Math.max(1, (int) Math.round(request.getTimeout() * MILLIS));
        connection.setConnectTimeout(timeout);
        connection.setReadTimeout(timeout);
        connection.setRequestMethod(request.getMethod().name());
        final List<String> headers = request.getHeaders();
        for (int i = 0; i < headers.size(); i += 2)
        {
            connection.addRequestProperty(headers.get(i), headers.get(i + 1));
        }
        final byte[] content = request.getContent();
        if (content != null)
        {
            connection.setDoOutput(true);
            try (OutputStream output = connection.getOutputStream())
            {
                output.write(content);
            }
        }
        final int status = connection.getResponseCode();
        if (status <= 0)
        {
            // What a page gets instead of a failure, and what a server that does not speak HTTP gives.
            throw new IOException("No valid answer");
        }
        return new HttpResponse(status, readHeaders(connection), readContent(connection, status));
    }

    /**
     * Reads the headers of the answer.
     *
     * @param connection The connection.
     * @return The names then the values, two by two.
     */
    private static List<String> readHeaders(HttpURLConnection connection)
    {
        final List<String> headers = new ArrayList<>();
        int index = 0;
        String value = connection.getHeaderField(index);
        while (value != null)
        {
            // The status line has no name.
            final String name = connection.getHeaderFieldKey(index);
            if (name != null)
            {
                headers.add(name);
                headers.add(value);
            }
            index++;
            value = connection.getHeaderField(index);
        }
        return headers;
    }

    /**
     * Reads the content of the answer.
     *
     * @param connection The connection.
     * @param status The status.
     * @return The content, empty without one.
     * @throws IOException If the server stops answering or its answer is too large.
     */
    private byte[] readContent(HttpURLConnection connection, int status) throws IOException
    {
        final ByteArrayOutputStream content = new ByteArrayOutputStream();
        try (InputStream input = status < ERROR ? connection.getInputStream() : connection.getErrorStream())
        {
            if (input != null)
            {
                copy(input, content);
            }
        }
        return content.toByteArray();
    }

    /**
     * Copies an answer to its end.
     *
     * @param input The answer.
     * @param content The content.
     * @throws IOException If the server stops answering or its answer is too large.
     */
    private void copy(InputStream input, ByteArrayOutputStream content) throws IOException
    {
        final byte[] buffer = new byte[BUFFER];
        int read = input.read(buffer);
        while (read >= 0)
        {
            if (read > request.getMaxBytes() - content.size())
            {
                throw new IOException("Answer larger than " + request.getMaxBytes() + " bytes");
            }
            content.write(buffer, 0, read);
            read = input.read(buffer);
        }
    }
}
