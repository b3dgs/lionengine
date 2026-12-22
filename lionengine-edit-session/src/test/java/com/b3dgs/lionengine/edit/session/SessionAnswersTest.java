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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.live.LiveListener;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of the answers of a {@link GameSession} beside a listener of the game that throws: each group of the editor
 * keeps its number and its answer (ADR-0468).
 */
final class SessionAnswersTest
{
    /** Updates enough for a group and its answer. */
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
     * Two groups applied in the game are answered as applied, under their own numbers, though a listener of the game
     * told before the session throws at each.
     */
    @Test
    void testFailingListener()
    {
        fixture.editor.addListener(new Failing());
        fixture.attach();
        for (int i = 1; i <= 2; i++)
        {
            assertEquals(i, fixture.link.send(fixture.dust(SessionFixture.rate(SessionFixture.NEW_RATE + i))));
            assertThrows(IllegalArgumentException.class, () -> fixture.pump(UPDATES, fixture.link));
            fixture.pump(UPDATES, fixture.link);
        }

        assertEquals(List.of("applied 1 particles/dust.json 1", "applied 2 particles/dust.json 2"),
                     fixture.events.lines.subList(2, fixture.events.lines.size()));
        assertEquals(0, fixture.editor.getRefusalCount());
    }

    /**
     * A listener that throws at each group.
     */
    private static final class Failing implements LiveListener
    {
        /**
         * Creates the listener.
         */
        Failing()
        {
            super();
        }

        @Override
        public void onApplied(EditDocument document, JournalGroup group, boolean remote)
        {
            throw new IllegalArgumentException(group.getDocument());
        }

        @Override
        public void onRefused(ResourceKey key, JournalGroup group, RuntimeException refusal)
        {
            throw new IllegalArgumentException(key.path());
        }
    }
}
