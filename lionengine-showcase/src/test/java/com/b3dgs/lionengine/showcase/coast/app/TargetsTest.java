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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.network.http.HttpClient;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.coast.Difficulty;
import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.sun.net.httpserver.HttpServer;

/**
 * Tests of the scores to beat with a server on the loopback, and of the file the website publishes (REQ-NET-019,
 * ADR-0621).
 */
final class TargetsTest
{
    /** The file of the website, from the folder of the module. */
    private static final Path PUBLISHED = Path.of("..", "website", "src", "public", "showcase", "copper-coast.json");
    /** A table. */
    private static final String TABLE = "{\"easy\": 100, \"normal\": 200, \"hard\": 300}";

    /** The callbacks of the loop. */
    private final InboxSpy inbox = new InboxSpy();
    /** The texts. */
    private final GameStrings strings = new GameStrings(Assets.createResources());
    /** The server. */
    private HttpServer server;
    /** What the server answers. */
    private String answer = TABLE;
    /** The status the server answers. */
    private int status = 200;
    /** The requests received. */
    private int requests;
    /** The scores to beat. */
    private Targets targets;

    /**
     * Starts the server.
     *
     * @throws IOException If it cannot start.
     */
    @BeforeEach
    void start() throws IOException
    {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange ->
        {
            requests++;
            final byte[] content = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, content.length);
            exchange.getResponseBody().write(content);
            exchange.close();
        });
        server.start();
        targets = new Targets(new HttpClient(new FakeWorkerPool(0), inbox),
                              "http://127.0.0.1:" + server.getAddress().getPort() + "/scores.json",
                              new Log());
    }

    /**
     * Stops the server.
     */
    @AfterEach
    void stop()
    {
        server.stop(0);
    }

    /**
     * Asks and receives the answer.
     */
    private void ask()
    {
        targets.request();
        assertEquals("WAIT", targets.getText(strings, Difficulty.EASY));
        inbox.deliverAll();
        targets.update();
    }

    /**
     * Nothing is sent before the player asks; the scores come once, one per difficulty.
     */
    @Test
    void testAsk()
    {
        targets.update();
        assertEquals("ASK", targets.getText(strings, Difficulty.EASY));
        assertEquals(0, requests);

        ask();

        assertEquals("100", targets.getText(strings, Difficulty.EASY));
        assertEquals("200", targets.getText(strings, Difficulty.NORMAL));
        assertEquals("300", targets.getText(strings, Difficulty.HARD));
        targets.request();
        inbox.deliverAll();
        assertEquals("100", targets.getText(strings, Difficulty.EASY));
        assertEquals(1, requests);
    }

    /**
     * An error, a page that is no table and a server that is not there are told, and the player may ask again.
     */
    @Test
    void testOffline()
    {
        status = 404;
        ask();
        assertEquals("OFFLINE", targets.getText(strings, Difficulty.EASY));

        status = 200;
        answer = "<html>";
        ask();
        assertEquals("OFFLINE", targets.getText(strings, Difficulty.EASY));

        answer = TABLE;
        ask();
        assertEquals("100", targets.getText(strings, Difficulty.EASY));
    }

    /**
     * A server that is not there is told, without stopping the game.
     */
    @Test
    void testNoServer()
    {
        server.stop(0);
        ask();
        assertEquals("OFFLINE", targets.getText(strings, Difficulty.EASY));
    }

    /**
     * A table without a score, or with a score that is no whole number, is refused.
     */
    @Test
    void testTable()
    {
        assertArrayEquals(new String[]
        {
            "100", "200", "300"
        }, Targets.read(TABLE));
        final String decimal = TABLE.replace("200", "2.5");
        assertThrows(DefinitionException.class, () -> Targets.read("{\"easy\": 100}"));
        assertThrows(DefinitionException.class, () -> Targets.read(decimal));
    }

    /**
     * The file the website publishes holds what the driver of the computer scores at each difficulty.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testPublished() throws IOException
    {
        final Difficulty[] difficulties = Difficulty.values();
        final String[] scores = new String[difficulties.length];
        for (final Difficulty difficulty : difficulties)
        {
            final Race race = new Race();
            race.start(difficulty);
            Drives.pilot(race, Race::isOver);
            scores[difficulty.ordinal()] = Integer.toString(race.getScore());
        }
        assertArrayEquals(scores, Targets.read(Files.readString(PUBLISHED)));
    }
}
