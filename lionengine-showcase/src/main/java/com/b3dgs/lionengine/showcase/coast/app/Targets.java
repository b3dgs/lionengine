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
package com.b3dgs.lionengine.showcase.coast.app;

import java.util.Locale;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.network.http.HttpClient;
import com.b3dgs.lionengine.network.http.HttpRequest;
import com.b3dgs.lionengine.network.http.HttpResponse;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.coast.Difficulty;

/**
 * The scores to beat, one per difficulty, read from the website of the project when the player asks for them
 * (REQ-NET-019, ADR-0621).
 *
 * <p>
 * Nothing is sent before the player asks, and the request carries nothing about them. The request runs on a worker,
 * and {@link #update()} looks at its answer once per step: the game never waits for it. Without a network, or with an
 * answer that is not a table of scores, the menu tells it and the player may ask again.
 * </p>
 */
final class Targets
{
    /** Address of the table, a file of the website. */
    static final String URL = "https://b3dgs.github.io/lionengine/showcase/copper-coast.json";
    /** Key of the text before the player asks. */
    static final String ASK = "target.ask";
    /** Key of the text while the request is on its way. */
    static final String WAIT = "target.wait";
    /** Key of the text without an answer. */
    static final String OFFLINE = "target.offline";
    /** Longest wait for the website, in seconds. */
    private static final double TIMEOUT = 5.0;
    /** Largest table read, in bytes. */
    private static final int MAX_BYTES = 4096;
    /** Number of difficulties. */
    private static final int COUNT = Difficulty.values().length;

    /**
     * Creates the targets of the website, none known.
     *
     * @param workers The workers of the platform.
     * @param inbox The inbox of the loop.
     * @param log The log of the game.
     * @return The targets.
     */
    static Targets create(WorkerPool workers, Inbox inbox, Log log)
    {
        return new Targets(new HttpClient(workers, inbox), URL, log);
    }

    /**
     * Reads a table: one whole number per difficulty, under its name in small letters.
     *
     * @param text The table, a JSON object.
     * @return The scores by difficulty, written.
     * @throws DefinitionException If a score is missing or is not a whole number, or the text is no JSON.
     */
    static String[] read(String text)
    {
        final Configuration table = new Configuration(new JsonReader().read(text, URL).asObject());
        final String[] scores = new String[COUNT];
        for (final Difficulty difficulty : Difficulty.values())
        {
            final String name = difficulty.name().toLowerCase(Locale.ROOT);
            scores[difficulty.ordinal()] = Integer.toString(table.getInt(name));
        }
        return scores;
    }

    /** Sends the request. */
    private final HttpClient client;
    /** Address of the table. */
    private final String address;
    /** The log of the game. */
    private final Log log;
    /** The request on its way, {@code null} if none. */
    private AsyncHandle<HttpResponse> pending;
    /** Scores by difficulty, written, {@code null} before an answer. */
    private String[] scores;
    /** Key of the text shown while there is no score. */
    private String state = ASK;

    /**
     * Creates the targets, none known.
     *
     * @param client Sends the request.
     * @param address The address of the table.
     * @param log The log of the game.
     */
    Targets(HttpClient client, String address, Log log)
    {
        this.client = client;
        this.address = address;
        this.log = log;
    }

    /**
     * Asks for the scores, unless they are known or on their way.
     */
    void request()
    {
        if (scores == null && pending == null)
        {
            state = WAIT;
            pending = client.send(HttpRequest.get(address).withTimeout(TIMEOUT).withMaxBytes(MAX_BYTES));
        }
    }

    /**
     * Looks at the answer, once per step.
     */
    void update()
    {
        if (pending != null && pending.getState() != AsyncState.PENDING)
        {
            state = OFFLINE;
            if (pending.getState() == AsyncState.READY && pending.get().isSuccess())
            {
                try
                {
                    scores = read(pending.get().getText());
                }
                catch (final DefinitionException exception)
                {
                    // A page of a hotel network, for example: no table, as without a network.
                    log.log(LogLevel.WARNING, "No score to beat in " + address, exception);
                }
            }
            pending = null;
        }
    }

    /**
     * Returns what the menu shows.
     *
     * @param strings The texts.
     * @param difficulty The difficulty chosen.
     * @return The score to beat, or why there is none yet.
     */
    String getText(GameStrings strings, Difficulty difficulty)
    {
        return scores == null ? strings.get(state) : scores[difficulty.ordinal()];
    }
}
