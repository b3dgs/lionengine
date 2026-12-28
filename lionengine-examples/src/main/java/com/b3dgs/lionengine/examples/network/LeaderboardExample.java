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
package com.b3dgs.lionengine.examples.network;

import java.util.List;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.network.http.HttpClient;
import com.b3dgs.lionengine.network.http.HttpRequest;
import com.b3dgs.lionengine.network.http.HttpResponse;

/**
 * Scores kept by a web server (REQ-NET-019, ADR-0561): the game sends a score, the server answers with the best ones, a
 * line each.
 *
 * <p>
 * The {@link HttpClient} takes the workers and the inbox of the game, {@code context.getPlatform().getWorkerPool()} and
 * the inbox of the loop: the request runs on a worker, and {@link #update()} looks at its state once per step. A server
 * that answers an error has answered: the status tells it. A server that is not there is a failure. Neither stops the
 * game.
 * </p>
 *
 * @since 11.0.0
 */
public final class LeaderboardExample
{
    /** Longest wait for the server, in seconds. */
    private static final double TIMEOUT = 5.0;
    /** Largest table read, in bytes. */
    private static final int MAX_BYTES = 16_384;

    /** Sends the requests. */
    private final HttpClient client;
    /** The address of the table. */
    private final String url;
    /** The request on its way, {@code null} if none. */
    private AsyncHandle<HttpResponse> pending;
    /** The lines of the table. */
    private List<String> table = List.of();
    /** What the player sees. */
    private String message = "";

    /**
     * Creates a table without line.
     *
     * @param client Sends the requests (never {@code null}).
     * @param url The address of the table (never {@code null}).
     */
    public LeaderboardExample(HttpClient client, String url)
    {
        this.client = Checks.notNull(client, "Client");
        this.url = Checks.notNull(url, "Address");
    }

    /**
     * Sends a score. The request before, if any, is forgotten.
     *
     * @param score The score.
     */
    public void submit(int score)
    {
        if (pending != null)
        {
            pending.cancel();
        }
        message = "Sending";
        pending = client.send(HttpRequest.post(url, HttpRequest.JSON, "{\"score\":" + score + "}")
                                         .withTimeout(TIMEOUT)
                                         .withMaxBytes(MAX_BYTES));
    }

    /**
     * Looks at the request: once per step.
     */
    public void update()
    {
        if (pending != null && pending.getState() != AsyncState.PENDING)
        {
            if (pending.getState() == AsyncState.READY)
            {
                show(pending.get());
            }
            else
            {
                message = "No connection";
            }
            pending = null;
        }
    }

    /**
     * Shows the answer.
     *
     * @param response The answer.
     */
    private void show(HttpResponse response)
    {
        if (response.isSuccess())
        {
            table = List.of(response.getText().split("\n"));
            message = "";
        }
        else
        {
            message = "Error " + response.getStatus();
        }
    }

    /**
     * Returns the last table received.
     *
     * @return The lines, unmodifiable.
     */
    public List<String> getTable()
    {
        return table;
    }

    /**
     * Returns what to show beside the table.
     *
     * @return The message, empty if the table is up to date.
     */
    public String getMessage()
    {
        return message;
    }
}
