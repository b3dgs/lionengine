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
package com.b3dgs.lionengine.edit.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Tests of a {@link LiveListener} that throws: the change stays applied, never reported as refused, the other listeners
 * are told of it, and the exception goes to the loop (ADR-0468).
 */
final class ListenerFailureTest
{
    /** What the failing listener throws, of a type the editor takes for a refusal when a change throws it. */
    private final IllegalArgumentException failure = new IllegalArgumentException("Listener");
    /** The inbox, delivered by the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** The editor. */
    private final LiveEditor editor = new LiveEditor(inbox,
                                                     new Resources(LiveTesting.files()),
                                                     List.of(LiveTesting.PARTICLES),
                                                     new SaveStore(new FakeResourceProvider(true)),
                                                     new Log());
    /** What the listeners were told, in order. */
    private final List<String> events = new ArrayList<>();

    /**
     * Registers a reloader, a listener that throws, then one that does not.
     */
    ListenerFailureTest()
    {
        editor.register(LiveTesting.PARTICLES.name(), document -> events.add("reload"));
        editor.addListener(new Told("first", failure));
        editor.addListener(new Told("second", null));
    }

    /**
     * Closes the editor.
     */
    @AfterEach
    void tearDown()
    {
        editor.close();
    }

    /**
     * Delivers the inbox, which throws what the listener threw.
     */
    private void deliver()
    {
        assertSame(failure, assertThrows(IllegalArgumentException.class, inbox::deliverAll));
    }

    /**
     * A group posted, an undo and a redo stay applied.
     */
    @Test
    void testLocal()
    {
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
        deliver();
        assertTrue(editor.postUndo(LiveTesting.DUST));
        deliver();
        assertTrue(editor.postRedo(LiveTesting.DUST));
        deliver();

        assertEquals(LiveTesting.NEW_RATE, editor.getDocument(LiveTesting.DUST).getRoot().get("rate").asLong());
        assertEquals(3, editor.getJournalSize());
        assertEquals(0, editor.getRefusalCount());
        assertNull(editor.getLastRefusal());
        final List<String> once = List.of("reload", "first applied", "second applied");
        assertEquals(once, events.subList(0, once.size()));
        assertEquals(once.size() * 3, events.size());
    }

    /**
     * A remote group applied is never told as refused after it was told as applied; one refused is told to every
     * listener.
     */
    @Test
    void testRemote()
    {
        final String base = editor.getDocument(LiveTesting.DUST).getHash();
        assertTrue(editor.postRemote(group(base, LiveTesting.rate(LiveTesting.NEW_RATE))));
        deliver();
        assertEquals(List.of("reload", "first applied", "second applied"), events);
        assertEquals(0, editor.getRefusalCount());

        events.clear();
        assertTrue(editor.postRemote(group(base, LiveTesting.rate(LiveTesting.NEW_RATE))));
        deliver();
        assertEquals(List.of("first refused", "second refused"), events);
        assertEquals(1, editor.getRefusalCount());
    }

    /**
     * Creates a remote group of the dust file.
     *
     * @param base The hash it was made on.
     * @param group The operations.
     * @return The group.
     */
    private static JournalGroup group(String base, OperationGroup group)
    {
        return new JournalGroup(LiveTesting.DUST.path(), 0, base, group);
    }

    /**
     * A listener that writes what it is told, then throws or not.
     */
    private final class Told implements LiveListener
    {
        /** The name. */
        private final String name;
        /** What it throws, {@code null} if nothing. */
        private final IllegalArgumentException thrown;

        /**
         * Creates the listener.
         *
         * @param name The name.
         * @param thrown What it throws, {@code null} if nothing.
         */
        Told(String name, IllegalArgumentException thrown)
        {
            this.name = name;
            this.thrown = thrown;
        }

        @Override
        public void onApplied(EditDocument document, JournalGroup group, boolean remote)
        {
            tell("applied");
        }

        @Override
        public void onRefused(ResourceKey key, JournalGroup group, RuntimeException refusal)
        {
            tell("refused");
        }

        /**
         * Writes an event, then throws or not.
         *
         * @param event The event.
         */
        private void tell(String event)
        {
            events.add(name + " " + event);
            if (thrown != null)
            {
                throw thrown;
            }
        }
    }
}
