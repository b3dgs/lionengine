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

import javax.net.ssl.SSLContext;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.WorkerPool;

/**
 * Opens the WebSocket connections of the desktop and of Android, over the sockets of the system (REQ-NET-020,
 * ADR-0561).
 *
 * <p>
 * The name of the host, the certificates of the system and the long computations of the encryption take a worker; the
 * rest runs in the updates, without a thread. {@code wss://} checks the certificate and the name of the server. Each
 * address of the host is tried in turn. A server silent for 30 s is asked whether it is there, and given up after 30 s
 * more. No proxy, no redirection, no compression. Android asks for the permission {@code android.permission.INTERNET}.
 * </p>
 *
 * <p>
 * Runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class SocketWebSockets implements WebSockets
{
    /** The workers. */
    private final WorkerPool workers;
    /** The certificates trusted, {@code null} for those of the system. */
    private final SSLContext context;
    /** The time. */
    private final Clock clock;

    /**
     * Creates the connections of a platform, which trust the certificates of the system.
     *
     * @param workers The workers of the platform (never {@code null}).
     * @throws IllegalArgumentException If {@code workers} is {@code null}.
     */
    public SocketWebSockets(WorkerPool workers)
    {
        this(workers, null, System::nanoTime);
    }

    /**
     * Creates the connections of a platform, which trust other certificates: those of the server of a studio, or of a
     * test.
     *
     * @param workers The workers of the platform (never {@code null}).
     * @param context The certificates trusted (never {@code null}), initialized.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public SocketWebSockets(WorkerPool workers, SSLContext context)
    {
        this(workers, Checks.notNull(context, "Context"), System::nanoTime);
    }

    /**
     * Creates the connections of a platform.
     *
     * @param workers The workers.
     * @param context The certificates trusted, {@code null} for those of the system.
     * @param clock The time.
     */
    SocketWebSockets(WorkerPool workers, SSLContext context, Clock clock)
    {
        this.workers = Checks.notNull(workers, "Workers");
        this.context = context;
        this.clock = clock;
    }

    @Override
    public WebSocket open(WebSocketConfig config, WebSocketListener listener)
    {
        Checks.notNull(config, "Configuration");
        Checks.notNull(listener, "Listener");
        return new SocketWebSocket(config, listener, workers, context, clock);
    }
}
