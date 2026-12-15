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
package com.b3dgs.lionengine.examples.editor;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.session.SessionHello;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.session.AttachmentListener;
import com.b3dgs.lionengine.editor.session.GameAttachment;
import com.b3dgs.lionengine.examples.edit.LiveEditExample;
import com.b3dgs.lionengine.examples.edit.SessionGame;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * The workspace of the desktop editor attached to a running game, both in one process over a loopback network
 * (REQ-EDIT-005, ADR-0403).
 *
 * <p>
 * The game of {@link SessionGame} runs its session; the project folder holds the same particle file as the game. A
 * {@link GameAttachment} over a {@link Workspace} of that folder joins with the pairing code: the hello links the file
 * of the project to the document the game opened, and none differs. A change of the rate applied to the workspace is
 * sent to the game, whose reloader sees the new rate.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameAttachmentExample
{
    /** The rate applied to the workspace, in particles per second. */
    public static final long RATE = 40L;
    /** The name of the editor. */
    public static final String EDITOR = "Desktop Editor";

    /** Steps run at most for each wait. */
    private static final int STEPS = 120;
    /** Events once the game reloaded the change: attached, different, reloaded. */
    private static final int DONE = 3;

    /**
     * Private constructor.
     */
    private GameAttachmentExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Writes the particle file of the game in the project folder, attaches the workspace of that folder to the game,
     * then changes the rate in the workspace.
     *
     * @param folder The project folder.
     * @param storage The writable storage of the game.
     * @param log The log of the game.
     * @return What happened, in order: the attachment, the files that differ, the reload of the game.
     * @throws IOException If the file cannot be written.
     */
    public static List<String> run(File folder, ResourceProvider storage, Log log) throws IOException
    {
        final Path path = folder.toPath().resolve(LiveEditExample.DUST.path());
        Files.createDirectories(path.getParent());
        Files.writeString(path, LiveEditExample.DUST_FILE, StandardCharsets.UTF_8);
        final File file = path.toFile();
        final List<String> events = new ArrayList<>();
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder));
        try (SessionGame game = new SessionGame(storage, log, events);
             GameAttachment attachment = new GameAttachment(workspace, new Events(events), game::nanoTime))
        {
            attachment.connect(game.openEditor(), game.getAddress(), game.getCode(), EDITOR);
            for (int i = 0; i < STEPS && attachment.getLinked().isEmpty(); i++)
            {
                game.step();
                attachment.update();
            }
            workspace.apply(file, new OperationGroup(List.of(Operation.replace("/rate", RATE)), "rate"));
            for (int i = 0; i < STEPS && events.size() < DONE; i++)
            {
                game.step();
                attachment.update();
            }
        }
        return events;
    }

    /**
     * The listener of the attachment.
     */
    private static final class Events implements AttachmentListener
    {
        /** The events. */
        private final List<String> lines;

        /**
         * Creates the listener.
         *
         * @param lines The events, filled.
         */
        Events(List<String> lines)
        {
            this.lines = lines;
        }

        @Override
        public void attached(SessionHello hello)
        {
            lines.add("attached " + hello.gameId());
        }

        @Override
        public void linked(List<File> different, List<String> leftOut)
        {
            lines.add("different " + different.size());
        }
    }
}
