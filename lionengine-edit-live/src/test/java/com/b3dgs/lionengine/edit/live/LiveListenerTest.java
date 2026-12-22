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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Tests of the listeners and remote groups of {@link LiveEditor}: every group applied is told to the listeners, local
 * or remote; a remote group is applied by the replay rule and refused for a format with no reloader (ADR-0401).
 */
final class LiveListenerTest
{
    /** Rate refused by the particle reader. */
    private static final long NEGATIVE_RATE = -1L;
    /** The rate member. */
    private static final String RATE = "/rate";
    /** A hash that is not the one of the document. */
    private static final String OTHER = "sha-256:0000";

    /** The inbox, delivered by the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** The editor. */
    private final LiveEditor editor = new LiveEditor(inbox,
                                                     new Resources(LiveTesting.files()),
                                                     List.of(LiveTesting.PARTICLES),
                                                     new SaveStore(new FakeResourceProvider(true)),
                                                     new Log());
    /** The listener. */
    private final Recorder recorder = new Recorder();
    /** The rates seen by the reloader. */
    private final List<Long> reloads = new ArrayList<>();

    /**
     * Registers the reloader and the listener.
     */
    LiveListenerTest()
    {
        editor.register(LiveTesting.PARTICLES.name(),
                        document -> reloads.add(Long.valueOf(document.getRoot().get("rate").asLong())));
        editor.addListener(recorder);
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
     * Creates a remote group of the dust file.
     *
     * @param base The hash it was made on.
     * @param group The operations.
     * @return The group.
     */
    private static JournalGroup remote(String base, OperationGroup group)
    {
        return new JournalGroup(LiveTesting.DUST.path(), 0, base, group);
    }

    /**
     * Returns the hash of the dust file.
     *
     * @return The hash.
     */
    private String hash()
    {
        return editor.getDocument(LiveTesting.DUST).getHash();
    }

    /**
     * The groups posted, undone and redone are told as local, with the group added to the journal of the run.
     */
    @Test
    void testLocal()
    {
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
        inbox.deliverAll();
        assertTrue(editor.postUndo(LiveTesting.DUST));
        inbox.deliverAll();

        assertEquals(List.of("local 1", "local 2"), recorder.events);
        assertEquals(editor.getJournalGroups(), recorder.groups);
        assertSame(editor.getDocument(LiveTesting.DUST), recorder.documents.get(0));
        assertEquals(LiveTesting.OLD_RATE, editor.getDocument(LiveTesting.DUST).getRoot().get("rate").asLong());
    }

    /**
     * A remote group made on the hash of the document is applied, reloaded, journaled with its base and told as
     * remote.
     */
    @Test
    void testRemote()
    {
        final String base = hash();
        assertTrue(editor.postRemote(remote(base, LiveTesting.rate(LiveTesting.NEW_RATE))));
        inbox.deliverAll();

        assertEquals(List.of("remote 1"), recorder.events);
        assertEquals(List.of(Long.valueOf(LiveTesting.NEW_RATE)), reloads);
        final List<JournalGroup> groups = editor.getJournalGroups();
        assertEquals(1, groups.size());
        assertEquals(base, groups.get(0).getBase());
        assertEquals(0, groups.get(0).getRevision());
        assertEquals(LiveTesting.DUST.path(), groups.get(0).getDocument());
        assertEquals(Operation.Kind.TEST, groups.get(0).getGroup().get(0).getKind());
        assertEquals(1, editor.getDocument(LiveTesting.DUST).getRevision());
        assertEquals(0, editor.getRefusalCount());
    }

    /**
     * A remote group made on another hash is applied only if it holds tests that all pass.
     */
    @Test
    void testRemoteOtherBase()
    {
        final OperationGroup tested = new OperationGroup(List.of(Operation.test(RATE, LiveTesting.OLD_RATE),
                                                                 Operation.replace(RATE, LiveTesting.NEW_RATE)));
        final OperationGroup failing = new OperationGroup(List.of(Operation.test(RATE, LiveTesting.OLD_RATE),
                                                                  Operation.replace(RATE, NEGATIVE_RATE)));
        assertTrue(editor.postRemote(remote(OTHER, LiveTesting.rate(LiveTesting.NEW_RATE))));
        assertTrue(editor.postRemote(remote(OTHER, tested)));
        assertTrue(editor.postRemote(remote(OTHER, failing)));
        inbox.deliverAll();

        assertEquals(List.of("refused particles/dust.json", "remote 1"), recorder.events.subList(0, 2));
        assertEquals("refused particles/dust.json", recorder.events.get(2));
        assertEquals(List.of(Long.valueOf(LiveTesting.NEW_RATE)), reloads);
        assertEquals(2, editor.getRefusalCount());
        assertTrue(editor.getLastRefusal().getMessage().startsWith(Documents.NOT_APPLIED),
                   editor.getLastRefusal().getMessage());
        assertEquals(LiveTesting.NEW_RATE, editor.getDocument(LiveTesting.DUST).getRoot().get("rate").asLong());
    }

    /**
     * A remote group the reader refuses changes nothing and is told as refused.
     */
    @Test
    void testRemoteInvalid()
    {
        final String base = hash();
        assertTrue(editor.postRemote(remote(base, LiveTesting.rate(NEGATIVE_RATE))));
        inbox.deliverAll();

        assertEquals(List.of("refused particles/dust.json"), recorder.events);
        final DefinitionException refusal = assertInstanceOf(DefinitionException.class, recorder.refusal);
        assertEquals(LiveTesting.DUST.path(), refusal.getSource());
        assertEquals("$.rate", refusal.getPath());
        assertSame(refusal, editor.getLastRefusal());
        assertEquals(base, hash());
        assertTrue(reloads.isEmpty());
        assertTrue(editor.getJournalGroups().isEmpty());
    }

    /**
     * A remote group of a format with no reloader, or of a file with no format, is refused.
     */
    @Test
    void testRemoteNotReloaded()
    {
        final LiveEditor other = new LiveEditor(inbox,
                                                new Resources(LiveTesting.files()),
                                                List.of(LiveTesting.PARTICLES),
                                                new SaveStore(new FakeResourceProvider(true)),
                                                new Log());
        final Recorder seen = new Recorder();
        other.addListener(seen);
        assertTrue(other.getReloadedFormats().isEmpty());
        assertEquals(List.of(LiveTesting.PARTICLES.name()), editor.getReloadedFormats());
        final String base = other.getDocument(LiveTesting.DUST).getHash();
        assertTrue(other.postRemote(remote(base, LiveTesting.rate(LiveTesting.NEW_RATE))));
        assertTrue(other.postRemote(new JournalGroup(LiveTesting.CRATE.path(), 0, base, LiveTesting.speed(1.0))));
        inbox.deliverAll();

        assertEquals(List.of("refused particles/dust.json", "refused objects/crate.json"), seen.events);
        assertNotNull(other.getLastRefusal());
        assertEquals(2, other.getRefusalCount());
        assertEquals(LiveTesting.OLD_RATE, other.getDocument(LiveTesting.DUST).getRoot().get("rate").asLong());
        other.close();
        assertFalse(other.postRemote(remote(base, LiveTesting.rate(LiveTesting.NEW_RATE))));
    }

    /**
     * A local refusal is told to nobody; a listener removed is told nothing; the documents opened are listed.
     */
    @Test
    void testLocalRefusedAndRemoved()
    {
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(NEGATIVE_RATE)));
        inbox.deliverAll();
        assertTrue(recorder.events.isEmpty());
        assertEquals(1, editor.getRefusalCount());

        editor.removeListener(recorder);
        editor.removeListener(recorder);
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
        inbox.deliverAll();
        assertTrue(recorder.events.isEmpty());
        assertEquals(List.of(editor.getDocument(LiveTesting.DUST)), editor.getDocuments());
    }

    /**
     * The arguments are checked; a notice is kept and counted.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> editor.postRemote(null));
        assertThrows(IllegalArgumentException.class, () -> editor.addListener(null));
        assertThrows(IllegalArgumentException.class, () -> editor.setNotice(null));
        assertEquals("", editor.getNotice());
        editor.setNotice("Attach: 123456 (port 19890)");
        assertEquals("Attach: 123456 (port 19890)", editor.getNotice());
        assertEquals(1, editor.getNoticeCount());
    }

    /**
     * A listener that records what it is told.
     */
    private static final class Recorder implements LiveListener
    {
        /** The events, as text. */
        private final List<String> events = new ArrayList<>();
        /** The last refusal. */
        private RuntimeException refusal;
        /** The groups applied. */
        private final List<JournalGroup> groups = new ArrayList<>();
        /** The documents of the groups applied. */
        private final List<EditDocument> documents = new ArrayList<>();

        /**
         * Creates the recorder.
         */
        Recorder()
        {
            super();
        }

        @Override
        public void onApplied(EditDocument document, JournalGroup group, boolean remote)
        {
            events.add((remote ? "remote " : "local ") + document.getRevision());
            groups.add(group);
            documents.add(document);
        }

        @Override
        public void onRefused(ResourceKey key, JournalGroup group, RuntimeException refusal)
        {
            events.add("refused " + key.path());
            this.refusal = refusal;
        }
    }
}
