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
package com.b3dgs.lionengine.showcase.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.edit.session.SessionConfig;
import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.session.AttachmentListener;
import com.b3dgs.lionengine.editor.session.GameAttachment;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.resources.file.FileStorageProvider;
import com.b3dgs.lionengine.showcase.meadow.app.EditorAttach;

/**
 * Test the workspace of {@link FoxHopEditor} attached to the session of a game over the files of Fox Hop
 * (editor-attachment.md batch 6, ADR-0406): the keys of the window are those of the game, a dust's drag changed in the
 * window reaches the game's reloader, a crate changed in the game changes the window's file.
 */
final class FoxHopAttachTest
{
    /** The files of Fox Hop. */
    private static final Path GAME = Path.of("../lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase"
                                             + "/meadow");
    /** The dust. */
    private static final ResourceKey DUST = new ResourceKey("particles/dust.json");
    /** The crate. */
    private static final ResourceKey CRATE = new ResourceKey("levels/light-crate.json");
    /** The particle format. */
    private static final String PARTICLES = "lionengine.particles";
    /** The object format. */
    private static final String OBJECT = "lionengine.object";

    /**
     * Copies the files of Fox Hop.
     *
     * @param to The folder.
     * @throws IOException If a copy fails.
     */
    private static void copy(Path to) throws IOException
    {
        try (Stream<Path> walk = Files.walk(GAME))
        {
            for (final Path path : walk.toList())
            {
                final Path target = to.resolve(GAME.relativize(path).toString());
                if (Files.isDirectory(path))
                {
                    Files.createDirectories(target);
                }
                else
                {
                    Files.copy(path, target);
                }
            }
        }
    }

    /**
     * The workspace attached to a game over the files of Fox Hop.
     *
     * @param temp The copies of the files and the storage of the game.
     * @throws IOException If a copy fails.
     */
    @Test
    void testAttach(@TempDir Path temp) throws IOException
    {
        final Path project = temp.resolve("project");
        final Path game = temp.resolve("game");
        copy(project);
        copy(game);
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new FoxHopEditor().register(registry);
        final Deque<InboxEvent> inbox = new ArrayDeque<>();
        final List<String> reloads = new ArrayList<>();
        final long[] now = new long[1];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Workspace workspace = new Workspace(registry, List.of(project.toFile()));
        final LiveEditor editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                                 new Queue(inbox),
                                                 new Resources(new FileProvider(game.toFile())),
                                                 List.of(registry.getEditFormat(PARTICLES),
                                                         registry.getEditFormat(OBJECT)),
                                                 new SaveStore(new FileStorageProvider(temp.resolve("save").toFile())),
                                                 new Log());
        try (GameSession session = new GameSession(editor,
                                                   new SessionConfig(EditorAttach.GAME_ID,
                                                                     EditorAttach.GAME_VERSION,
                                                                     EditorAttach.NAME),
                                                   () -> now[0],
                                                   new Log());
             GameAttachment attachment = new GameAttachment(workspace, new AttachmentListener()
             {
                 // Nothing told.
             }, () -> now[0]))
        {
            editor.register(PARTICLES, document -> reloads.add(document.getKey().path()));
            editor.register(OBJECT, document -> reloads.add(document.getKey().path()));
            final Transport transport = network.open(SessionProtocol.DEFAULT_PORT);
            session.start(List.of(transport));
            attachment.connect(network.open(0), transport.getLocalAddress(), session.getCode(), "Editor");
            final Runnable pump = () ->
            {
                for (int i = 0; i < 20; i++)
                {
                    now[0] += 1_000_000L;
                    while (!inbox.isEmpty())
                    {
                        inbox.poll().deliver();
                    }
                    session.update();
                    attachment.update();
                }
            };
            pump.run();
            assertTrue(attachment.isAttached());

            final File dust = project.resolve(DUST.path()).toFile();
            workspace.open(dust);
            workspace.apply(dust, new OperationGroup(List.of(Operation.replace("/drag", 8.0)), "drag"));
            pump.run();
            assertEquals(8.0, editor.getDocument(DUST).getRoot().get("drag").asDouble());
            assertEquals(List.of(DUST.path()), reloads);

            editor.post(CRATE,
                        new OperationGroup(List.of(Operation.replace("/traits/lionengine:rigid-body/halfWidth", 0.6)),
                                           "crate"));
            pump.run();
            final File crate = project.resolve(CRATE.path()).toFile();
            assertTrue(workspace.isChanged(crate));
            assertEquals(0.6,
                         workspace.getDocument(crate)
                                  .getRoot()
                                  .get("traits")
                                  .asObject()
                                  .get("lionengine:rigid-body")
                                  .asObject()
                                  .get("halfWidth")
                                  .asDouble());
        }
        finally
        {
            editor.close();
        }
    }

    /**
     * An inbox over a queue, delivered by the test.
     */
    private static final class Queue implements Inbox
    {
        /** The events. */
        private final Deque<InboxEvent> events;

        /**
         * Creates the inbox.
         *
         * @param events The events, filled.
         */
        Queue(Deque<InboxEvent> events)
        {
            this.events = events;
        }

        @Override
        public boolean post(InboxEvent event)
        {
            return events.add(event);
        }

        @Override
        public void deliverAll()
        {
            while (!events.isEmpty())
            {
                events.poll().deliver();
            }
        }

        @Override
        public long getDroppedCount()
        {
            return 0L;
        }
    }
}
