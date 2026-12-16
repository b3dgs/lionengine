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
package com.b3dgs.lionengine.edit.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;

/**
 * Tests of the session over real sockets on {@code 127.0.0.1}: UDP, and TCP as {@code adb forward} carries it, the game
 * listening on both (ADR-0400, ADR-0402).
 */
final class SessionSocketTest
{
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
    /** Pause between two updates, in nanoseconds. */
    private static final long PAUSE = TimeUnit.MILLISECONDS.toNanos(1L);

    /** The game, its session started by the tests. */
    private final SessionFixture fixture = new SessionFixture();
    /** The real time. */
    private final NetworkTime time = System::nanoTime;
    /** The session on the real time. */
    private final GameSession session = new GameSession(fixture.editor, SessionFixture.CONFIG, time, fixture.log);

    /**
     * Closes the fixture.
     */
    @AfterEach
    void tearDown()
    {
        session.close();
        fixture.close();
    }

    /**
     * Attaches a link on a way, changes the rate from it, waits for the answer, then leaves.
     *
     * @param way The way.
     * @param game The address of the game on that way.
     */
    private void attachAndChange(SessionWay way, NetAddress game)
    {
        final SessionFixture.Events events = new SessionFixture.Events();
        try (EditorLink link = new EditorLink(events, time))
        {
            link.connect(way, game, session.getCode(), SessionFixture.EDITOR);
            assertTrue(run(link, link::isAttached), events.lines.toString());
            link.send(fixture.dust(SessionFixture.rate(SessionFixture.NEW_RATE)));
            assertTrue(run(link, () -> events.lines.size() == 3), events.lines.toString());
            assertTrue(events.lines.get(2).startsWith("applied 1 particles/dust.json"), events.lines.toString());
        }
        assertTrue(run(null, () -> !session.isAttached()));
    }

    /**
     * Updates the game and a link until a condition holds or the time is out.
     *
     * @param link The link, {@code null} for none.
     * @param condition The condition.
     * @return {@code true} if it holds.
     */
    private boolean run(EditorLink link, BooleanSupplier condition)
    {
        final long start = System.nanoTime();
        while (!condition.getAsBoolean() && System.nanoTime() - start < TIMEOUT)
        {
            fixture.inbox.deliverAll();
            session.update();
            if (link != null)
            {
                link.update();
            }
            LockSupport.parkNanos(PAUSE);
        }
        return condition.getAsBoolean();
    }

    /**
     * The game listens on UDP and TCP; an editor attaches over UDP, then another over TCP.
     */
    @Test
    void testUdpAndTcp()
    {
        final Transport udp = SessionWay.UDP.openGame(SessionWay.LOOPBACK, 0);
        final Transport tcp = SessionWay.TCP.openGame(SessionWay.LOOPBACK, 0);
        session.start(List.of(udp, tcp));
        attachAndChange(SessionWay.UDP, udp.getLocalAddress());
        attachAndChange(SessionWay.TCP, tcp.getLocalAddress());
        assertEquals(2, fixture.reloads.size());
    }
}
