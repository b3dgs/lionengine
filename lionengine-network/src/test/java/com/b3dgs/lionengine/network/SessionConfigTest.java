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
package com.b3dgs.lionengine.network;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link ServerConfig}, {@link ClientConfig} and the rules of names, game ids and the content hash: defaults,
 * copies, ranges and refusals (REQ-NET-005, REQ-NET-006, ADR-0039 sections 4 to 6, ADR-0103).
 */
final class SessionConfigTest
{
    /** Precision of the comparisons. */
    private static final double EPSILON = 1e-12;
    /** Address of a server. */
    private static final NetAddress SERVER = NetAddress.parse("192.168.1.2", UdpTransport.DEFAULT_PORT);

    /**
     * The default server configuration holds the default values of ADR-0039 and the trimmed name.
     */
    @Test
    void testServerDefaults()
    {
        final ServerConfig config = new ServerConfig("  My server ", "mygame:arena", -3);

        assertEquals("My server", config.getServerName());
        assertEquals("mygame:arena", config.getGameId());
        assertEquals(-3, config.getGameVersion());
        assertEquals(0, config.getExtraContentHash());
        assertEquals(16, config.getMaxPlayers());
        assertEquals(10.0, config.getTimeout(), EPSILON);
        assertEquals(60, config.getStepRate());
        assertEquals(3, config.getSnapshotInterval());
        assertEquals(32, config.getRequestBurst());
        assertEquals(16, config.getRequestRate());
    }

    /**
     * Each copy changes one value and keeps the others; the original is unchanged.
     */
    @Test
    void testServerCopies()
    {
        final ServerConfig config = new ServerConfig("A", "a:b", 1);
        final ServerConfig changed = config.withExtraContentHash(5)
                                           .withMaxPlayers(64)
                                           .withTimeout(1.0)
                                           .withStepRate(1000)
                                           .withSnapshotInterval(60)
                                           .withRequestLimit(256, 100);

        assertEquals(5, changed.getExtraContentHash());
        assertEquals(64, changed.getMaxPlayers());
        assertEquals(1.0, changed.getTimeout(), EPSILON);
        assertEquals(1000, changed.getStepRate());
        assertEquals(60, changed.getSnapshotInterval());
        assertEquals(256, changed.withMaxPlayers(2).getRequestBurst());
        assertEquals(100, changed.withMaxPlayers(2).getRequestRate());
        assertEquals("A", changed.getServerName());
        assertEquals("a:b", changed.getGameId());
        assertEquals(1, changed.getGameVersion());
        assertEquals(16, config.getMaxPlayers());
        assertNotSame(config, config.withMaxPlayers(16));
    }

    /**
     * Values out of their range are refused.
     */
    @Test
    void testServerRanges()
    {
        final ServerConfig config = new ServerConfig("A", "a:b", 1);

        assertEquals(1, config.withMaxPlayers(1).getMaxPlayers());
        assertEquals(1, config.withStepRate(1).getStepRate());
        assertEquals(1, config.withSnapshotInterval(1).getSnapshotInterval());
        assertEquals(60.0, config.withTimeout(60.0).getTimeout(), EPSILON);
        assertThrows(IllegalArgumentException.class, () -> config.withMaxPlayers(0));
        assertThrows(IllegalArgumentException.class, () -> config.withMaxPlayers(65));
        assertThrows(IllegalArgumentException.class, () -> config.withStepRate(0));
        assertThrows(IllegalArgumentException.class, () -> config.withStepRate(1001));
        assertThrows(IllegalArgumentException.class, () -> config.withSnapshotInterval(0));
        assertThrows(IllegalArgumentException.class, () -> config.withSnapshotInterval(61));
        assertThrows(IllegalArgumentException.class, () -> config.withTimeout(0.999));
        assertThrows(IllegalArgumentException.class, () -> config.withTimeout(60.001));
        assertThrows(IllegalArgumentException.class, () -> config.withTimeout(Double.NaN));
    }

    /**
     * A request limit out of its range is refused.
     */
    @Test
    void testRequestLimitRanges()
    {
        final ServerConfig config = new ServerConfig("A", "a:b", 1);

        assertEquals(1, config.withRequestLimit(1, 2).getRequestBurst());
        assertEquals(2, config.withRequestLimit(1, 2).getRequestRate());
        assertThrows(IllegalArgumentException.class, () -> config.withRequestLimit(0, 1));
        assertThrows(IllegalArgumentException.class, () -> config.withRequestLimit(257, 1));
        assertThrows(IllegalArgumentException.class, () -> config.withRequestLimit(1, 0));
        assertThrows(IllegalArgumentException.class, () -> config.withRequestLimit(1, 101));
    }

    /**
     * Invalid server names and game ids are refused.
     *
     * @param name The server name.
     * @param gameId The game id.
     */
    @ParameterizedTest
    @CsvSource(value =
    {
        "'', a:b", "'   ', a:b", "abcdefghijklmnopqrstuvwxy, a:b", "A, ''", "A, ab", "A, :b", "A, a:", "A, A:b",
        "A, a:B", "A, 1a:b", "A, a:b:c", "A, a b:c", "NULL, a:b", "A, NULL"
    }, nullValues = "NULL")
    void testServerRefused(String name, String gameId)
    {
        assertThrows(IllegalArgumentException.class, () -> new ServerConfig(name, gameId, 1));
    }

    /**
     * A game id has at most 64 characters, on both sides (ADR-0110).
     */
    @Test
    void testGameIdLength()
    {
        final String longest = "a:" + "b".repeat(ServerConfig.MAX_GAME_ID_LENGTH - 2);
        final String longer = longest + "c";
        final NetAddress server = NetAddress.parse("192.0.2.1", UdpTransport.DEFAULT_PORT);

        assertEquals(longest, new ServerConfig("A", longest, 1).getGameId());
        assertEquals(longest, new ClientConfig(server, "B", longest, 1).getGameId());
        assertThrows(IllegalArgumentException.class, () -> new ServerConfig("A", longer, 1));
        assertThrows(IllegalArgumentException.class, () -> new ClientConfig(server, "B", longer, 1));
    }

    /**
     * The client configuration holds its values and copies the authentication data both ways.
     */
    @Test
    void testClient()
    {
        final byte[] data =
        {
            1, 2, 3
        };
        final ClientConfig config = new ClientConfig(SERVER, " Ann ", "my-game:arena_2", 7);
        final ClientConfig changed = config.withExtraContentHash(9).withAuthData(data).withTimeout(2.5);
        data[0] = 9;

        assertEquals(SERVER, config.getServer());
        assertEquals(" Ann ", config.getPlayerName());
        assertEquals("my-game:arena_2", config.getGameId());
        assertEquals(7, config.getGameVersion());
        assertEquals(0, config.getExtraContentHash());
        assertEquals(0, config.getAuthData().length);
        assertEquals(10.0, config.getTimeout(), EPSILON);
        assertEquals(9, changed.getExtraContentHash());
        assertEquals(2.5, changed.getTimeout(), EPSILON);
        assertArrayEquals(new byte[]
        {
            1, 2, 3
        }, changed.getAuthData());
        changed.getAuthData()[0] = 9;
        assertEquals(1, changed.getAuthData()[0]);
        assertEquals(" Ann ", changed.getPlayerName());
    }

    /**
     * Invalid client values are refused.
     */
    @Test
    void testClientRefused()
    {
        final ClientConfig config = new ClientConfig(SERVER, "Ann", "a:b", 1);
        final NetAddress ephemeral = NetAddress.parse("192.168.1.2", 0);

        assertEquals(ClientConfig.MAX_AUTH_DATA,
                     config.withAuthData(new byte[ClientConfig.MAX_AUTH_DATA]).getAuthData().length);
        assertThrows(IllegalArgumentException.class, () -> new ClientConfig(null, "Ann", "a:b", 1));
        assertThrows(IllegalArgumentException.class, () -> new ClientConfig(ephemeral, "Ann", "a:b", 1));
        assertThrows(IllegalArgumentException.class, () -> new ClientConfig(SERVER, null, "a:b", 1));
        assertThrows(IllegalArgumentException.class, () -> new ClientConfig(SERVER, "Ann", "ab", 1));
        assertThrows(IllegalArgumentException.class, () -> config.withAuthData(null));
        assertThrows(IllegalArgumentException.class,
                     () -> config.withAuthData(new byte[ClientConfig.MAX_AUTH_DATA + 1]));
        assertThrows(IllegalArgumentException.class, () -> config.withTimeout(0.5));
    }

    /**
     * Names: trimmed, 1 to 24 characters, no control character; compared in lower case with the root locale.
     *
     * @param name A valid name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "A", " Ann ", "abcdefghijklmnopqrstuvwx", "Zoë", "İstanbul", "a b", "😀"
    })
    void testValidNames(String name)
    {
        assertEquals(name.trim(), Names.validName(name));
    }

    /**
     * Invalid names: empty after trimming, over 24 characters, or with a control character.
     *
     * @param name An invalid name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", " ", "\t\n", "abcdefghijklmnopqrstuvwxy", "a\u0000b", "a\u007Fb", "a\u0085b", "a\tb"
    })
    void testInvalidNames(String name)
    {
        assertNull(Names.validName(name));
    }

    /**
     * A missing name is invalid; the comparison key ignores case with the root locale.
     */
    @Test
    void testNameKey()
    {
        assertNull(Names.validName(null));
        assertEquals("ann", Names.key("ANN"));
        assertEquals("i̇stanbul", Names.key("İstanbul"));
        assertTrue(Names.isRegistryId("a-1_:b"));
        assertFalse(Names.isRegistryId("a-1_:"));
        assertFalse(Names.isRegistryId(null));
    }

    /**
     * The content hash is the 32-bit FNV-1a of the extra content hash as 4 big-endian bytes, checked against values
     * computed independently (Python).
     *
     * @param extra The extra content hash.
     * @param expected The hash.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 1268118805", "1, 1251341186", "-1, -485093455", "305419896, 1528059109"
    })
    void testContentHash(int extra, int expected)
    {
        assertEquals(expected, ContentHash.of(MessageTypes.NONE, extra));
    }

    /**
     * The wire codes of the reasons are their positions; other codes are unknown.
     */
    @Test
    void testReasonCodes()
    {
        assertEquals(0, RejectReason.PROTOCOL_MISMATCH.getCode());
        for (final RejectReason reason : RejectReason.values())
        {
            assertEquals(reason, RejectReason.fromCode(reason.getCode()));
        }
        for (final DisconnectReason reason : DisconnectReason.values())
        {
            assertEquals(reason, DisconnectReason.fromCode(reason.getCode()));
        }
        assertNull(RejectReason.fromCode(-1));
        assertNull(RejectReason.fromCode(RejectReason.values().length));
        assertNull(DisconnectReason.fromCode(-1));
        assertNull(DisconnectReason.fromCode(DisconnectReason.values().length));
    }
}
