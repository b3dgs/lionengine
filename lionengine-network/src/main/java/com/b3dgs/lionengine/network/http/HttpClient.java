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

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncLoading;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.WorkerPool;

/**
 * Sends requests to web servers without stopping the game: a table of scores, a message of the day, a level shared by a
 * player (REQ-NET-019, ADR-0561).
 *
 * <p>
 * A request runs on a worker of the platform; its answer arrives on the runtime thread, in the {@link AsyncHandle} the
 * game keeps and looks at once per step. An answer of the server, an error {@code 404} included, is
 * {@link com.b3dgs.lionengine.AsyncState#READY}; a server that cannot be reached, that stays silent for the timeout, or
 * whose answer is too large, is {@link com.b3dgs.lionengine.AsyncState#FAILED} with a
 * {@link com.b3dgs.lionengine.network.NetworkException}. A request cancelled may still reach the server. A slow server
 * holds a worker, which loads the resources of the game too: keep the timeout short.
 * </p>
 *
 * <p>
 * Redirections are followed, but from {@code https} to {@code http}. The certificates are checked by the platform.
 * Android asks for the permission {@code android.permission.INTERNET}, and refuses {@code http} from API 28 unless the
 * game allows it. A page reaches its own server, and the others only when they allow it (CORS); its browser decides how
 * long a silent server is waited for, whatever the timeout.
 * </p>
 *
 * <p>
 * Runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class HttpClient
{
    /** The workers. */
    private final WorkerPool workers;
    /** The inbox of the runtime thread. */
    private final Inbox inbox;

    /**
     * Creates a client.
     *
     * @param workers The workers of the platform (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public HttpClient(WorkerPool workers, Inbox inbox)
    {
        this.workers = Checks.notNull(workers, "Workers");
        this.inbox = Checks.notNull(inbox, "Inbox");
    }

    /**
     * Sends a request.
     *
     * @param request The request (never {@code null}).
     * @return The handle of the answer, whose state changes at the delivery of the inbox.
     * @throws IllegalArgumentException If {@code request} is {@code null}.
     * @throws IllegalStateException If the pool of workers is closed.
     */
    public AsyncHandle<HttpResponse> send(HttpRequest request)
    {
        Checks.notNull(request, "Request");
        return AsyncLoading.submit(workers, inbox, new HttpCall(request), response -> response);
    }
}
