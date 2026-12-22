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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.Transport;

/**
 * Tests of the transport of an {@link EditorLink}: closed when a value of the connection is invalid, at each refusal of
 * the game and at the end of a session, so that a link used again holds one socket at most (ADR-0468).
 */
final class EditorLinkTransportTest
{
    /** A code no game draws. */
    private static final String WRONG = "abcdef";
    /** Updates enough to join or to be refused. */
    private static final int UPDATES = 20;

    /** The game and its session. */
    private final SessionFixture fixture = new SessionFixture();

    /**
     * Closes the fixture.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * Opens a transport of the editor.
     *
     * @return The transport.
     */
    private ClosingTransport open()
    {
        return new ClosingTransport(fixture.network.open(0));
    }

    /**
     * An invalid value closes the transport given, and leaves the link ready for another connection.
     */
    @Test
    void testInvalidArgument()
    {
        final Transport game = fixture.start();
        final NetAddress address = game.getLocalAddress();
        final String code = fixture.session.getCode();
        final ClosingTransport noCode = open();
        final ClosingTransport noGame = open();
        final ClosingTransport longCode = open();
        final String tooLong = "1".repeat(1024);

        assertThrows(IllegalArgumentException.class,
                     () -> fixture.link.connect(noCode, address, null, SessionFixture.EDITOR));
        assertThrows(IllegalArgumentException.class,
                     () -> fixture.link.connect(noGame, null, code, SessionFixture.EDITOR));
        assertThrows(IllegalArgumentException.class,
                     () -> fixture.link.connect(longCode, address, tooLong, SessionFixture.EDITOR));
        assertThrows(IllegalArgumentException.class,
                     () -> fixture.link.connect((Transport) null, address, code, SessionFixture.EDITOR));

        assertTrue(noCode.isClosed());
        assertTrue(noGame.isClosed());
        assertTrue(longCode.isClosed());
        assertEquals(ConnectionState.DISCONNECTED, fixture.link.getState());
    }

    /**
     * Each refused code closes the transport of its attempt; the link then connects with the right code on another one,
     * closed when the session ends.
     */
    @Test
    void testRefusedCode()
    {
        final NetAddress address = fixture.start().getLocalAddress();
        for (int i = 0; i < 2; i++)
        {
            final ClosingTransport refused = open();
            fixture.link.connect(refused, address, WRONG, SessionFixture.EDITOR);
            assertFalse(refused.isClosed());
            fixture.pump(UPDATES, fixture.link);
            assertTrue(refused.isClosed());
        }
        final ClosingTransport joined = open();
        fixture.link.connect(joined, address, fixture.session.getCode(), SessionFixture.EDITOR);
        fixture.pump(UPDATES, fixture.link);
        assertTrue(fixture.link.isAttached());
        assertFalse(joined.isClosed());

        fixture.session.stop();
        fixture.pump(UPDATES, fixture.link);
        assertEquals(ConnectionState.DISCONNECTED, fixture.link.getState());
        assertTrue(joined.isClosed());
    }

    /**
     * A transport given while a session runs stays the caller's, open.
     */
    @Test
    void testAlreadyConnected()
    {
        final NetAddress address = fixture.attach().getLocalAddress();
        final String code = fixture.session.getCode();
        try (ClosingTransport other = open())
        {
            assertThrows(IllegalStateException.class,
                         () -> fixture.link.connect(other, address, code, SessionFixture.EDITOR));
            assertFalse(other.isClosed());
        }
        assertTrue(fixture.link.isAttached());
    }
}
