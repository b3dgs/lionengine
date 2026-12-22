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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.StringTableBuilder;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.PlayerPatches;
import com.b3dgs.lionengine.edit.live.PlayerScope;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Tests of what a {@link GameSession} refuses before it serves an editor: the in-game editor of a player, a name
 * {@code network} refuses, transports it cannot use, which it closes (ADR-0468).
 */
final class SessionStartTest
{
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
     * The editor of a player, which takes no remote group, is refused at the creation of the session.
     */
    @Test
    void testPlayer()
    {
        final PlayerScope scope = new PlayerScope();
        scope.close();
        final PlayerPatches patches = new PlayerPatches(new SaveStore(new FakeResourceProvider(true)),
                                                        new Resources(fixture.files),
                                                        List.of(SessionFixture.format(SessionFixture.FORMAT)),
                                                        scope);
        final StringTable strings = new StringTableBuilder("en").build();
        final LiveEditor player = new LiveEditor(new InboxSpy(), patches, strings, fixture.log);

        assertThrows(IllegalArgumentException.class,
                     () -> new GameSession(player, SessionFixture.CONFIG, fixture.time, fixture.log));
        player.close();
    }

    /**
     * A name that is not a valid player name is refused with the configuration, before any transport is opened.
     *
     * @param name The name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "   ", "a\nb", "A name longer than twenty-four"
    })
    void testInvalidName(String name)
    {
        assertThrows(IllegalArgumentException.class, () -> new SessionConfig("a:b", 1, name));
    }

    /**
     * A name of the longest length is accepted.
     */
    @Test
    void testLongestName()
    {
        final String name = "x".repeat(24);
        assertDoesNotThrow(() -> new SessionConfig("a:b", 1, name));
    }

    /**
     * Transports the session cannot use are all closed, and the session can start on others.
     */
    @Test
    void testRefusedTransports()
    {
        final ClosingTransport first = new ClosingTransport(fixture.network.open(0));
        final List<Transport> twice = List.of(first, first);

        assertThrows(IllegalArgumentException.class, () -> fixture.session.start(twice));
        assertTrue(first.isClosed());
        assertFalse(fixture.session.isStarted());

        fixture.start();
        assertTrue(fixture.session.isStarted());
    }
}
