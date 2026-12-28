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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.network.http.HttpClient;
import com.sun.net.httpserver.HttpServer;

/**
 * Test {@link LeaderboardExample} with a server on the loopback (REQ-NET-019, ADR-0561).
 */
final class LeaderboardExampleTest
{
    /**
     * The score is sent and the table comes back; an error and an absent server keep the last table.
     *
     * @throws IOException If the server cannot start.
     */
    @Test
    void testScores() throws IOException
    {
        final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/scores", exchange ->
        {
            final String score = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            final byte[] table = ("Ann 90\nMe " + score).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders("{\"score\":-1}".equals(score) ? 400 : 200, table.length);
            exchange.getResponseBody().write(table);
            exchange.close();
        });
        server.start();
        final InboxSpy inbox = new InboxSpy();
        final HttpClient client = new HttpClient(new FakeWorkerPool(0), inbox);
        final LeaderboardExample example = new LeaderboardExample(client,
                                                                  "http://127.0.0.1:" + server.getAddress().getPort()
                                                                          + "/scores");
        example.submit(30);
        example.submit(40);
        example.update();
        assertEquals("Sending", example.getMessage());
        inbox.deliverAll();
        example.update();
        assertEquals("", example.getMessage());
        assertEquals(List.of("Ann 90", "Me {\"score\":40}"), example.getTable());

        example.submit(-1);
        inbox.deliverAll();
        example.update();
        assertEquals("Error 400", example.getMessage());

        server.stop(0);
        example.submit(50);
        inbox.deliverAll();
        example.update();
        assertEquals("No connection", example.getMessage());
        assertEquals(2, example.getTable().size());
    }
}
