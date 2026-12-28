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

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * A request to a web server: its method, its address, its headers and its content (REQ-NET-019, ADR-0561).
 *
 * <p>
 * {@link #get(String)} and {@link #post(String, String, String)} make the usual ones; each {@code with} method returns
 * a changed copy. Immutable; may be used from any thread and sent several times.
 * </p>
 *
 * @since 11.0.0
 */
public final class HttpRequest
{
    /** Characters of the name of a header. */
    private static final String NAME_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-";
    /** Content type of a JSON document. */
    public static final String JSON = "application/json; charset=utf-8";
    /** Default timeout, in seconds. */
    public static final double DEFAULT_TIMEOUT = 10.0;
    /** Largest timeout, in seconds. */
    public static final double MAX_TIMEOUT = 300.0;
    /** Default largest content of an answer, in bytes. */
    public static final int DEFAULT_MAX_BYTES = 16 * 1024 * 1024;

    /** Name of the header of the type of the content. */
    private static final String CONTENT_TYPE = "Content-Type";

    /**
     * Creates a request that reads a resource.
     *
     * @param url The address, {@code http://} or {@code https://}, its special characters encoded.
     * @return The request.
     * @throws IllegalArgumentException If the address is {@code null} or not one of these.
     */
    public static HttpRequest get(String url)
    {
        return new HttpRequest(HttpMethod.GET, url);
    }

    /**
     * Creates a request that sends a text, in UTF-8.
     *
     * @param url The address, {@code http://} or {@code https://}, its special characters encoded.
     * @param contentType The type of the text, such as {@link #JSON} (never {@code null}).
     * @param text The text (never {@code null}).
     * @return The request.
     * @throws IllegalArgumentException If an argument is {@code null} or the address is invalid.
     */
    public static HttpRequest post(String url, String contentType, String text)
    {
        Checks.notNull(text, "Text");
        return new HttpRequest(HttpMethod.POST, url).withContent(contentType, text.getBytes(StandardCharsets.UTF_8));
    }

    /** The method. */
    private final HttpMethod method;
    /** The address. */
    private final URI uri;
    /** The names then the values of the headers, two by two. */
    private final List<String> headers;
    /** The content, {@code null} for none. */
    private final byte[] content;
    /** The timeout, in seconds. */
    private final double timeout;
    /** The largest content of the answer, in bytes. */
    private final int maxBytes;

    /**
     * Creates a request without header nor content.
     *
     * @param method The method (never {@code null}).
     * @param url The address, {@code http://} or {@code https://}, its special characters encoded.
     * @throws IllegalArgumentException If an argument is {@code null} or the address is invalid.
     */
    public HttpRequest(HttpMethod method, String url)
    {
        this(Checks.notNull(method, "Method"), parse(url), List.of(), null, DEFAULT_TIMEOUT, DEFAULT_MAX_BYTES);
    }

    /**
     * Creates a request.
     *
     * @param method The method.
     * @param uri The address.
     * @param headers The headers.
     * @param content The content, {@code null} for none.
     * @param timeout The timeout, in seconds.
     * @param maxBytes The largest content of the answer, in bytes.
     */
    private HttpRequest(HttpMethod method,
                        URI uri,
                        List<String> headers,
                        byte[] content,
                        double timeout,
                        int maxBytes)
    {
        this.method = method;
        this.uri = uri;
        this.headers = headers;
        this.content = content;
        this.timeout = timeout;
        this.maxBytes = maxBytes;
    }

    /**
     * Returns this request with one more header.
     *
     * @param name The name, letters, digits and hyphens. A browser refuses to send some, such as {@code Host}.
     * @param value The value, without a line break (never {@code null}).
     * @return The request.
     * @throws IllegalArgumentException If an argument is invalid.
     */
    public HttpRequest withHeader(String name, String value)
    {
        Checks.notNull(name, "Header name");
        Checks.notNull(value, "Header value");
        if (!isName(name) || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0)
        {
            throw new IllegalArgumentException("Invalid header: " + name);
        }
        final List<String> changed = new ArrayList<>(headers);
        changed.add(name);
        changed.add(value);
        return new HttpRequest(method, uri, List.copyOf(changed), content, timeout, maxBytes);
    }

    /**
     * Returns this request with a content.
     *
     * @param contentType The type of the content, such as {@code image/png} (never {@code null}).
     * @param data The content, copied (never {@code null}).
     * @return The request.
     * @throws IllegalArgumentException If an argument is {@code null}, or the method is {@link HttpMethod#GET} or
     *             {@link HttpMethod#HEAD}, which carry none.
     */
    public HttpRequest withContent(String contentType, byte[] data)
    {
        Checks.notNull(data, "Data");
        if (method == HttpMethod.GET || method == HttpMethod.HEAD)
        {
            throw new IllegalArgumentException("No content with the method " + method);
        }
        final HttpRequest typed = withHeader(CONTENT_TYPE, contentType);
        return new HttpRequest(method, uri, typed.headers, data.clone(), timeout, maxBytes);
    }

    /**
     * Returns this request with another timeout.
     *
     * @param seconds The longest time to connect, then the longest silence of the server, in seconds, in
     *            {@code ]0, }{@value #MAX_TIMEOUT}{@code ]}.
     * @return The request.
     * @throws IllegalArgumentException If out of range.
     */
    public HttpRequest withTimeout(double seconds)
    {
        Checks.positive(seconds, "Timeout");
        if (seconds > MAX_TIMEOUT)
        {
            throw new IllegalArgumentException("Timeout above " + MAX_TIMEOUT + " s: " + seconds);
        }
        return new HttpRequest(method, uri, headers, content, seconds, maxBytes);
    }

    /**
     * Returns this request with another limit of the answer.
     *
     * @param bytes The largest content accepted, in bytes, positive: a larger one fails the request.
     * @return The request.
     * @throws IllegalArgumentException If not positive.
     */
    public HttpRequest withMaxBytes(int bytes)
    {
        return new HttpRequest(method, uri, headers, content, timeout, Checks.positive(bytes, "Largest content"));
    }

    /**
     * Returns the method.
     *
     * @return The method.
     */
    public HttpMethod getMethod()
    {
        return method;
    }

    /**
     * Returns the address.
     *
     * @return The address, as given.
     */
    public String getUrl()
    {
        return uri.toString();
    }

    /**
     * Returns the headers.
     *
     * @return The names then the values, two by two.
     */
    List<String> getHeaders()
    {
        return headers;
    }

    /**
     * Returns the content.
     *
     * @return The content, not copied, {@code null} for none.
     */
    byte[] getContent()
    {
        return content;
    }

    /**
     * Returns the timeout.
     *
     * @return The timeout, in seconds.
     */
    double getTimeout()
    {
        return timeout;
    }

    /**
     * Returns the largest content of the answer.
     *
     * @return The bytes.
     */
    int getMaxBytes()
    {
        return maxBytes;
    }

    /**
     * Reads an address.
     *
     * @param url The address.
     * @return The address read.
     * @throws IllegalArgumentException If {@code null} or not an absolute address of a web server.
     */
    private static URI parse(String url)
    {
        Checks.notNull(url, "URL");
        final URI uri;
        try
        {
            uri = new URI(url);
        }
        catch (final URISyntaxException exception)
        {
            throw new IllegalArgumentException("Invalid URL: " + url, exception);
        }
        if (uri.getHost() == null || !"http".equalsIgnoreCase(uri.getScheme())
                                     && !"https".equalsIgnoreCase(uri.getScheme()))
        {
            throw new IllegalArgumentException("Not an address http:// or https://: " + url);
        }
        return uri;
    }

    /**
     * Describes the request without its query, its headers nor its content, which may hold secrets.
     */
    @Override
    public String toString()
    {
        return method + " " + uri.getScheme() + "://" + uri.getHost() + uri.getRawPath();
    }

    /**
     * Tells whether a text is a name.
     *
     * @param name The text.
     * @return {@code true} if it has a character, and only those of a name.
     */
    private static boolean isName(String name)
    {
        boolean valid = !name.isEmpty();
        for (int i = 0; valid && i < name.length(); i++)
        {
            valid = NAME_CHARACTERS.indexOf(name.charAt(i)) >= 0;
        }
        return valid;
    }
}
