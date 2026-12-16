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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * Tests of {@link LiveEditor}: groups posted to the inbox of a game loop on a controllable clock, applied at the start of
 * a turn and never during a step, refused, undone and redone; the journal saved and replayed.
 */
final class LiveEditorTest
{
    /** Steps run by one iteration of the tests. */
    private static final int STEPS_PER_ITERATION = 3;
    /** Step of the loop in which the tests post. */
    private static final int POST_STEP = 2;
    /** Rate refused by the particle reader. */
    private static final long NEGATIVE_RATE = -1L;

    /** The files of the game. */
    private final FakeResourceProvider files = LiveTesting.files();
    /** The resources of the game. */
    private final Resources resources = new Resources(files);
    /** The writable storage of the game. */
    private final FakeResourceProvider storage = new FakeResourceProvider(true);
    /** The messages logged. */
    private final List<String> logged = new ArrayList<>();
    /** The log of the editor. */
    private final Log log = new Log((level, message, error) -> logged.add(level + " " + message));
    /** The clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** The game: posts in a step, reads the document at each step. */
    private final Game game = new Game();
    /** The loop. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, game, (alpha, elapsed) ->
    {
        // Nothing drawn.
    });
    /** The editor. */
    private final LiveEditor editor = create(loop.getInbox());

    /**
     * Creates an editor over the files of the tests.
     *
     * @param inbox The inbox.
     * @return The editor.
     */
    private LiveEditor create(Inbox inbox)
    {
        return new LiveEditor(EditProfile.DEVELOPMENT,
                              inbox,
                              resources,
                              List.of(LiveTesting.PARTICLES),
                              new SaveStore(storage),
                              log);
    }

    /**
     * Runs one iteration of {@value #STEPS_PER_ITERATION} steps.
     */
    private void iterate()
    {
        clock.advance(LoopConfig.DEFAULT.stepNanos() * STEPS_PER_ITERATION);
        loop.iterate();
    }

    /**
     * A group posted during a step is applied at the start of the next iteration, before its first step: the steps
     * after the post in the same iteration see the old revision, the reloader runs between two steps.
     */
    @Test
    void testAppliedBetweenSteps()
    {
        final List<Integer> reloads = new ArrayList<>();
        editor.register(LiveTesting.PARTICLES.name(), document -> reloads.add(Integer.valueOf(game.steps)));
        game.post = LiveTesting.rate(LiveTesting.NEW_RATE);
        loop.iterate();
        iterate();
        iterate();

        assertEquals(List.of(Integer.valueOf(0),
                             Integer.valueOf(0),
                             Integer.valueOf(0),
                             Integer.valueOf(1),
                             Integer.valueOf(1),
                             Integer.valueOf(1)),
                     game.revisions);
        assertEquals(List.of(Integer.valueOf(STEPS_PER_ITERATION)), reloads);
        assertEquals(LiveTesting.NEW_RATE, editor.getDocument(LiveTesting.DUST).getRoot().get("rate").asLong());
        assertEquals(1, editor.getJournalSize());
        assertEquals(0, editor.getRefusalCount());
    }

    /**
     * A refused group changes nothing, enters no journal, is reported and logged; the loop goes on.
     */
    @Test
    void testRefused()
    {
        final List<EditDocument> reloads = new ArrayList<>();
        editor.register(LiveTesting.PARTICLES.name(), reloads::add);
        final String hash = editor.getDocument(LiveTesting.DUST).getHash();
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(NEGATIVE_RATE)));
        iterate();

        assertEquals(hash, editor.getDocument(LiveTesting.DUST).getHash());
        assertEquals(0, editor.getDocument(LiveTesting.DUST).getRevision());
        assertEquals(0, editor.getJournalSize());
        assertTrue(reloads.isEmpty());
        assertEquals(1, editor.getRefusalCount());
        final DefinitionException refusal = assertInstanceOf(DefinitionException.class, editor.getLastRefusal());
        assertTrue(refusal.getMessage().contains("rate"), refusal.getMessage());
        assertEquals(1, logged.size());
        assertTrue(logged.get(0).startsWith(LogLevel.WARNING + " Edit refused: particles/dust.json"), logged.get(0));
        assertEquals(LoopState.RUNNING, loop.getState());
    }

    /**
     * A file the editor has no format for, or that is missing, is refused and reported.
     */
    @Test
    void testRefusedFile()
    {
        assertTrue(editor.post(LiveTesting.CRATE, LiveTesting.speed(1.0)));
        assertTrue(editor.post(new ResourceKey("missing.json"), LiveTesting.rate(1L)));
        iterate();

        assertEquals(2, editor.getRefusalCount());
        assertFalse(editor.isOpened(LiveTesting.CRATE));
        final DefinitionException format = assertThrows(DefinitionException.class,
                                                        () -> editor.getDocument(LiveTesting.CRATE));
        assertTrue(format.getMessage().contains("No edit format for the format lionengine.object"),
                   format.getMessage());
    }

    /**
     * Undo and redo travel through the inbox, are journaled and call the reloaders; nothing to undo is reported.
     */
    @Test
    void testUndoRedo()
    {
        final List<Long> rates = new ArrayList<>();
        editor.register(LiveTesting.PARTICLES.name(),
                        document -> rates.add(Long.valueOf(document.getRoot().get("rate").asLong())));
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
        iterate();
        assertTrue(editor.postUndo(LiveTesting.DUST));
        iterate();
        assertTrue(editor.postRedo(LiveTesting.DUST));
        iterate();
        assertTrue(editor.postRedo(LiveTesting.DUST));
        iterate();

        assertEquals(List.of(Long.valueOf(LiveTesting.NEW_RATE),
                             Long.valueOf(LiveTesting.OLD_RATE),
                             Long.valueOf(LiveTesting.NEW_RATE)),
                     rates);
        assertEquals(3, editor.getJournalSize());
        assertEquals(1, editor.getRefusalCount());
        assertInstanceOf(IllegalStateException.class, editor.getLastRefusal());
    }

    /**
     * Groups posted one after the other with merge join one undo step.
     */
    @Test
    void testMerge()
    {
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE + 1L), true));
        assertTrue(editor.postUndo(LiveTesting.DUST));
        iterate();

        final EditDocument document = editor.getDocument(LiveTesting.DUST);
        assertEquals(LiveTesting.OLD_RATE, document.getRoot().get("rate").asLong());
        assertFalse(document.canUndo());
        assertEquals(3, editor.getJournalSize());
    }

    /**
     * The saved journal, read back from the store, replays on a copy of the files to the bytes of the documents of the
     * editor; closing saves it too.
     */
    @Test
    void testJournalReplays()
    {
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE * 2L)));
        assertTrue(editor.postUndo(LiveTesting.DUST));
        iterate();
        editor.save();

        final SaveStore store = new SaveStore(storage);
        final Journal journal = store.read(LiveEditor.JOURNAL, (key, data) -> Journal.read(data, key.path()));
        assertEquals(3, journal.size());
        final EditDocument copy = EditDocument.open(LiveTesting.bytes(LiveTesting.DUST_FILE),
                                                    LiveTesting.DUST,
                                                    LiveTesting.PARTICLES,
                                                    new Resources(LiveTesting.files()));
        final ReplayResult result = journal.replay(List.of(copy));

        assertTrue(result.isComplete());
        assertArrayEquals(editor.getDocument(LiveTesting.DUST).toBytes(), copy.toBytes());

        assertTrue(editor.postRedo(LiveTesting.DUST));
        iterate();
        editor.close();
        assertEquals(4, store.read(LiveEditor.JOURNAL, (key, data) -> Journal.read(data, key.path())).size());
    }

    /**
     * A closed editor ignores the changes still in the inbox, accepts no post and refuses its other calls; a second
     * close does nothing.
     */
    @Test
    void testClose()
    {
        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
        editor.close();
        editor.close();
        iterate();

        assertTrue(editor.isClosed());
        assertFalse(editor.isOpened(LiveTesting.DUST));
        assertEquals(0, editor.getJournalSize());
        assertFalse(editor.post(LiveTesting.DUST, LiveTesting.rate(1L)));
        assertFalse(editor.postUndo(LiveTesting.DUST));
        assertFalse(editor.postRedo(LiveTesting.DUST));
        assertThrows(IllegalStateException.class, editor::save);
        assertThrows(IllegalStateException.class, () -> editor.getDocument(LiveTesting.DUST));
        assertThrows(IllegalStateException.class, () -> editor.register("a", document -> game.steps++));
        assertNull(editor.getLastRefusal());
    }

    /**
     * A full inbox refuses a post.
     */
    @Test
    void testInboxFull()
    {
        final LiveEditor refused = create(new InboxSpy(1));

        assertTrue(refused.post(LiveTesting.DUST, LiveTesting.rate(1L)));
        assertFalse(refused.post(LiveTesting.DUST, LiveTesting.rate(2L)));
        assertEquals(EditProfile.DEVELOPMENT, refused.getProfile());
    }

    /**
     * The arguments are checked; the player profile needs the constructor of a player.
     */
    @Test
    void testArguments()
    {
        final Inbox inbox = loop.getInbox();
        final SaveStore store = new SaveStore(storage);
        final List<EditFormat> formats = List.of(LiveTesting.PARTICLES);
        final List<EditFormat> twice = List.of(LiveTesting.PARTICLES, LiveTesting.PARTICLES);
        assertThrows(IllegalArgumentException.class,
                     () -> new LiveEditor(EditProfile.PLAYER, inbox, resources, formats, store, log));
        assertThrows(IllegalArgumentException.class,
                     () -> new LiveEditor(null, inbox, resources, formats, store, log));
        assertThrows(IllegalArgumentException.class,
                     () -> new LiveEditor(EditProfile.DEVELOPMENT, inbox, resources, formats, null, log));
        assertThrows(IllegalArgumentException.class,
                     () -> new LiveEditor(EditProfile.DEVELOPMENT, inbox, resources, twice, store, log));
        final OperationGroup group = LiveTesting.rate(1L);
        assertThrows(IllegalArgumentException.class, () -> editor.post(null, group));
        assertThrows(IllegalArgumentException.class, () -> editor.post(LiveTesting.DUST, null));
        assertThrows(IllegalArgumentException.class, () -> editor.postUndo(null));
        assertThrows(IllegalArgumentException.class, () -> editor.register(null, document -> game.steps++));
        assertThrows(IllegalArgumentException.class, () -> editor.getDocument(null));
    }

    /**
     * The game of the tests: counts its steps, records the revision of the particle document at each step and posts a
     * group in step {@value LiveEditorTest#POST_STEP}.
     */
    private final class Game implements UpdateCallback
    {
        /** The revisions seen at each step. */
        private final List<Integer> revisions = new ArrayList<>();
        /** The group to post, {@code null} if none. */
        private OperationGroup post;
        /** The steps run. */
        private int steps;

        /**
         * Creates the game.
         */
        Game()
        {
            super();
        }

        @Override
        public void update(double seconds)
        {
            steps++;
            if (post != null)
            {
                revisions.add(Integer.valueOf(editor.getDocument(LiveTesting.DUST).getRevision()));
                if (steps == POST_STEP)
                {
                    assertTrue(editor.post(LiveTesting.DUST, post));
                }
            }
        }
    }
}
