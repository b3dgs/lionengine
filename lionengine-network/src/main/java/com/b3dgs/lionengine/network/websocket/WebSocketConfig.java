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

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * The server of a {@link WebSocket} and its options (REQ-NET-020, ADR-0561). Each {@code with} method returns a changed
 * copy. Immutable.
 *
 * <p>
 * A browser sends no header a game chooses, so there is none here: a key of a player goes in the address or in the
 * first message.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebSocketConfig
{
    /** Characters of the name of a protocol. */
    private static final String NAME_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789._-";
    /** Default timeout, in seconds. */
    public static final double DEFAULT_TIMEOUT = 10.0;
    /** Largest timeout, in seconds. */
    public static final double MAX_TIMEOUT = 60.0;
    /** Default largest message received, in bytes. */
    public static final int DEFAULT_MAX_MESSAGE = 1024 * 1024;

    /** Scheme of a connection that is not encrypted. */
    private static final String PLAIN = "ws";
    /** Scheme of an encrypted connection. */
    private static final String SECURE = "wss";
    /** Default port of {@value #PLAIN}. */
    private static final int PLAIN_PORT = 80;
    /** Default port of {@value #SECURE}. */
    private static final int SECURE_PORT = 443;

    /** The address. */
    private final URI uri;
    /** The protocols proposed. */
    private final List<String> protocols;
    /** The timeout, in seconds. */
    private final double timeout;
    /** The largest message received, in bytes. */
    private final int maxMessage;

    /**
     * Creates a configuration with the defaults.
     *
     * @param url The address, {@code ws://} or {@code wss://} (encrypted), its special characters encoded, without
     *            fragment nor user.
     * @throws IllegalArgumentException If {@code url} is {@code null} or not such an address.
     */
    public WebSocketConfig(String url)
    {
        this(parse(url), List.of(), DEFAULT_TIMEOUT, DEFAULT_MAX_MESSAGE);
    }

    /**
     * Creates a configuration.
     *
     * @param uri The address.
     * @param protocols The protocols.
     * @param timeout The timeout, in seconds.
     * @param maxMessage The largest message, in bytes.
     */
    private WebSocketConfig(URI uri, List<String> protocols, double timeout, int maxMessage)
    {
        this.uri = uri;
        this.protocols = protocols;
        this.timeout = timeout;
        this.maxMessage = maxMessage;
    }

    /**
     * Returns this configuration with the protocols the server may choose from.
     *
     * @param names The names, by preference: letters, digits, dots, hyphens and underscores, each once; copied.
     * @return The configuration.
     * @throws IllegalArgumentException If a name is invalid or twice there.
     */
    public WebSocketConfig withProtocols(List<String> names)
    {
        Checks.notNull(names, "Protocols");
        for (int i = 0; i < names.size(); i++)
        {
            final String name = names.get(i);
            if (name == null || !isName(name) || names.indexOf(name) != i)
            {
                throw new IllegalArgumentException("Invalid protocol: " + name);
            }
        }
        return new WebSocketConfig(uri, List.copyOf(names), timeout, maxMessage);
    }

    /**
     * Returns this configuration with another timeout.
     *
     * @param seconds The longest time until the server accepts the connection, in seconds, in
     *            {@code ]0, }{@value #MAX_TIMEOUT}{@code ]}.
     * @return The configuration.
     * @throws IllegalArgumentException If out of range.
     */
    public WebSocketConfig withTimeout(double seconds)
    {
        Checks.positive(seconds, "Timeout");
        if (seconds > MAX_TIMEOUT)
        {
            throw new IllegalArgumentException("Timeout above " + MAX_TIMEOUT + " s: " + seconds);
        }
        return new WebSocketConfig(uri, protocols, seconds, maxMessage);
    }

    /**
     * Returns this configuration with another limit of the messages received.
     *
     * @param bytes The largest message, in bytes, positive: a larger one ends the connection with
     *            {@link WebSocket#TOO_LARGE}. A browser holds the whole message before it is refused.
     * @return The configuration.
     * @throws IllegalArgumentException If not positive.
     */
    public WebSocketConfig withMaxMessage(int bytes)
    {
        return new WebSocketConfig(uri, protocols, timeout, Checks.positive(bytes, "Largest message"));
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
     * Returns the protocols the server may choose from.
     *
     * @return The names, unmodifiable, empty by default.
     */
    public List<String> getProtocols()
    {
        return protocols;
    }

    /**
     * Returns the timeout.
     *
     * @return The timeout, in seconds.
     */
    public double getTimeout()
    {
        return timeout;
    }

    /**
     * Returns the largest message received.
     *
     * @return The bytes.
     */
    public int getMaxMessage()
    {
        return maxMessage;
    }

    /**
     * Tells whether the connection is encrypted.
     *
     * @return {@code true} for {@code wss://}.
     */
    boolean isSecure()
    {
        return SECURE.equalsIgnoreCase(uri.getScheme());
    }

    /**
     * Returns the host to resolve.
     *
     * @return The name or the address, an IPv6 one without its brackets.
     */
    String getHost()
    {
        final String host = uri.getHost();
        return host.charAt(0) == '[' ? host.substring(1, host.length() - 1) : host;
    }

    /**
     * Returns the port.
     *
     * @return The port of the address, or the one of its scheme.
     */
    int getPort()
    {
        final int port;
        if (uri.getPort() < 0)
        {
            port = isSecure() ? SECURE_PORT : PLAIN_PORT;
        }
        else
        {
            port = uri.getPort();
        }
        return port;
    }

    /**
     * Returns the host as the server expects it.
     *
     * @return The host, with its port when the address gives one.
     */
    String getAuthority()
    {
        return uri.getPort() < 0 ? uri.getHost() : uri.getHost() + ':' + uri.getPort();
    }

    /**
     * Returns the resource asked to the server.
     *
     * @return The path and the query.
     */
    String getResource()
    {
        final String path = uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        return uri.getRawQuery() == null ? path : path + '?' + uri.getRawQuery();
    }

    /**
     * Reads an address.
     *
     * @param url The address.
     * @return The address read.
     * @throws IllegalArgumentException If invalid.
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
        final boolean scheme = PLAIN.equalsIgnoreCase(uri.getScheme()) || SECURE.equalsIgnoreCase(uri.getScheme());
        if (!scheme || uri.getHost() == null || uri.getRawFragment() != null || uri.getRawUserInfo() != null)
        {
            throw new IllegalArgumentException("Not an address ws:// or wss://: " + url);
        }
        return uri;
    }

    /**
     * Describes the server without the query, which may hold a secret.
     */
    @Override
    public String toString()
    {
        return uri.getScheme() + "://" + getAuthority() + uri.getRawPath();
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
