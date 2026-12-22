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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;

/**
 * Test {@link PlatformEvents}: the events a full inbox refuses (ADR-0459, REQ-PLATFORM-002).
 */
final class PlatformEventsTest
{
    /** Delivered events, as {@code "KIND width"}. */
    private final List<String> delivered = new ArrayList<>();
    /** Inbox of one event. */
    private final InboxSpy inbox = new InboxSpy(1);
    /** Poster. */
    private final PlatformEvents events = new PlatformEvents();

    /**
     * Posts an event that records its delivery.
     *
     * @param kind The kind of event.
     * @param width The surface width.
     * @return {@code true} if the inbox accepted it.
     */
    private boolean post(PlatformEvent.Kind kind, int width)
    {
        return events.post(inbox,
                           new PostedPlatformEvent(event -> delivered.add(event.getKind() + " "
                                                                          + event.getSurfaceWidth()),
                                                   kind,
                                                   width,
                                                   1));
    }

    /**
     * Runs two frames: a delivery, then a new post of the events kept.
     */
    private void frames()
    {
        for (int i = 0; i < 2; i++)
        {
            inbox.deliverAll();
            events.retry(inbox);
        }
        inbox.deliverAll();
    }

    /**
     * An accepted event is delivered once.
     */
    @Test
    void testAccepted()
    {
        assertTrue(post(PlatformEvent.Kind.SURFACE_RESIZED, 1));
        frames();

        assertEquals(List.of("SURFACE_RESIZED 1"), delivered);
    }

    /**
     * The newest refused resize and the refused background event are posted again, in turn when the inbox holds one
     * event only; a refused focus event is lost.
     */
    @Test
    void testRefused()
    {
        post(PlatformEvent.Kind.CONTEXT_LOST, 0);
        assertFalse(post(PlatformEvent.Kind.SURFACE_RESIZED, 1));
        assertFalse(post(PlatformEvent.Kind.BACKGROUND, 2));
        assertFalse(post(PlatformEvent.Kind.SURFACE_RESIZED, 3));
        assertFalse(post(PlatformEvent.Kind.FOCUS_LOST, 4));
        events.retry(inbox);
        assertEquals(1, inbox.getPendingCount());
        frames();

        assertEquals(List.of("CONTEXT_LOST 0", "SURFACE_RESIZED 3", "BACKGROUND 2"), delivered);
    }

    /**
     * A newer event the inbox accepts replaces the one kept.
     */
    @Test
    void testReplaced()
    {
        post(PlatformEvent.Kind.CONTEXT_LOST, 0);
        assertFalse(post(PlatformEvent.Kind.SURFACE_RESIZED, 1));
        inbox.deliverAll();
        assertTrue(post(PlatformEvent.Kind.SURFACE_RESIZED, 2));
        frames();

        assertEquals(List.of("CONTEXT_LOST 0", "SURFACE_RESIZED 2"), delivered);
    }

    /**
     * A foreground event annuls the background event kept: the loop never saw the application leave; the next
     * background event is posted again.
     */
    @Test
    void testAnnulled()
    {
        post(PlatformEvent.Kind.CONTEXT_LOST, 0);
        assertFalse(post(PlatformEvent.Kind.BACKGROUND, 1));
        assertFalse(post(PlatformEvent.Kind.FOREGROUND, 2));
        frames();
        assertEquals(List.of("CONTEXT_LOST 0"), delivered);

        assertTrue(post(PlatformEvent.Kind.BACKGROUND, 3));
        frames();
        assertEquals(List.of("CONTEXT_LOST 0", "BACKGROUND 3"), delivered);
    }
}
