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
package com.b3dgs.lionengine.examples.editing;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveListener;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The groups a running game applies, followed from outside the game, and the groups of the desktop editor posted to it
 * (REQ-EDIT-004, ADR-0401).
 *
 * <p>
 * The game of {@link LiveEditExample} creates its {@link LiveEditor} and registers a reloader of the particle files of
 * its own, which reads a changed file with the loader of the format through {@link EditDocument#over}.
 * Code of its development build (the session of the desktop editor, in a real game) adds a {@link LiveListener} and
 * shows a line over the game with {@link LiveEditor#setNotice(String)}. In one step it posts two groups made outside
 * the game on the hash of the particle file, as the desktop editor sends them, and the in-game editor posts a group of
 * its own. At the start of the next iteration the first remote group is applied (its base is the hash of the file) and
 * told as remote; the second, made on the same base, which is no longer the hash of the file and holds no
 * {@code test}, is refused by the replay rule of the journal and told as refused; the group of the game is applied and
 * told as local. Each line of the result is one event, in order.
 * </p>
 *
 * @since 11.0.0
 */
public final class LiveListenerExample
{
    /** The notice shown over the game. */
    public static final String NOTICE = "Attach: 123456 (port 19890)";
    /** Rate set by the first remote group, in particles per second. */
    public static final long REMOTE_RATE = 32L;
    /** Rate set by the refused remote group, in particles per second. */
    public static final long STALE_RATE = 24L;
    /** Rate set by the group of the game, in particles per second. */
    public static final long LOCAL_RATE = 16L;

    /** The rate member. */
    private static final String RATE = "rate";

    /**
     * Private constructor.
     */
    private LiveListenerExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the game for one step with the three groups posted, then one more iteration that applies them.
     *
     * @param storage The writable storage of the game, which receives the journal.
     * @param log The log of the loop and of the editor.
     * @return The events, in order: the reloads, the groups applied and refused, then the notice shown.
     */
    public static List<String> run(ResourceProvider storage, Log log)
    {
        final SimulatedClock clock = new SimulatedClock();
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, step ->
        {
            // Nothing simulated.
        }, (alpha, elapsed) ->
        {
            // Nothing drawn.
        });
        final Resources resources = LiveEditExample.resources();
        final LiveEditor editor = new LiveEditor(loop.getInbox(),
                                                 resources,
                                                 List.of(LiveEditExample.PARTICLES),
                                                 new SaveStore(storage),
                                                 log);
        final List<String> events = new ArrayList<>();
        final Follower follower = new Follower(events, resources);
        editor.register(ParticleLoader.FORMAT, follower::reload);
        editor.addListener(follower);
        editor.setNotice(NOTICE);

        final ResourceKey key = LiveEditExample.DUST;
        final String base = editor.getDocument(key).getHash();
        editor.postRemote(new JournalGroup(key.path(), 0, base, rate(REMOTE_RATE)));
        editor.postRemote(new JournalGroup(key.path(), 0, base, rate(STALE_RATE)));
        editor.post(key, rate(LOCAL_RATE));
        loop.iterate();
        clock.advance(LoopConfig.DEFAULT.stepNanos());
        loop.iterate();

        events.add("notice " + editor.getNotice());
        editor.close();
        return events;
    }

    /**
     * Creates the group that sets the rate of the particle file.
     *
     * @param rate The rate, in particles per second.
     * @return The group.
     */
    private static OperationGroup rate(long rate)
    {
        return new OperationGroup(List.of(Operation.replace("/" + RATE, rate)));
    }

    /**
     * Follows the groups the game applied, as the session of the desktop editor does.
     */
    private static final class Follower implements LiveListener
    {
        /** The events. */
        private final List<String> events;
        /** The resources of the game. */
        private final Resources resources;

        /**
         * Creates the follower.
         *
         * @param events The events, filled.
         * @param resources The resources of the game.
         */
        Follower(List<String> events, Resources resources)
        {
            this.events = events;
            this.resources = resources;
        }

        /**
         * Reads a changed file with the loader of its format, as a game does for a format of its own: the loader reads
         * the file as edited, and the files it names from the game.
         *
         * @param document The document, changed.
         */
        void reload(EditDocument document)
        {
            final ParticleLoader loader = new ParticleLoader(document.over(resources));
            events.add("reloaded " + Math.round(loader.load(document.getKey()).getRate()));
        }

        @Override
        public void onApplied(EditDocument document, JournalGroup group, boolean remote)
        {
            events.add((remote ? "remote " : "local ") + group.getDocument() + " revision " + group.getRevision());
        }

        @Override
        public void onRefused(ResourceKey key, JournalGroup group, RuntimeException refusal)
        {
            events.add("refused " + key.path() + ": " + refusal.getMessage());
        }
    }
}
