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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.session.EditorLink;
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.edit.session.LinkListener;
import com.b3dgs.lionengine.edit.session.SessionHello;
import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.meadow.Physics;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the session of the desktop editor attached to the Fox Hop development build (REQ-EDIT-005, editor-attachment.md,
 * "In the game", ADR-0406): started with the in-game editor and closed with it, its code in the notice line, the dust's
 * {@code drag} changed by an editor link followed by the puffs, a crate changed in the game sent to the link, no
 * session without a development build, a port in use logged.
 */
final class AttachTest
{
    /** The time of a frame, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames in a second. */
    private static final int SECOND = 60;
    /** The drag sent by the link. */
    private static final double NEW_DRAG = 8.0;
    /** The crate file. */
    private static final ResourceKey CRATE = new ResourceKey("levels/light-crate.json");

    /** The settings and log. */
    private final SettingsFixture saves = new SettingsFixture();
    /** The clock. */
    private final long[] now = new long[1];
    /** The loopback network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** The events of the link. */
    private final Events events = new Events();
    /** The link of the editor. */
    private final EditorLink link = new EditorLink(events, () -> now[0]);
    /** The platform. */
    private HeadlessPlatform platform;
    /** The game. */
    private Game game;

    /**
     * Closes the link and the game.
     */
    @AfterEach
    void close()
    {
        link.close();
        if (game != null)
        {
            game.close();
            game = null;
        }
    }

    /**
     * Starts Fox Hop and enters the play scene.
     *
     * @param attach The session of the in-game editor, {@code null} for no editor.
     */
    private void play(EditorAttach attach)
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = FoxHop.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()), false, attach);
        game.keepSettings(saves.getStore());
        game.start();
        frames(2);
        game.getInput().press(Key.ENTER);
        frames(1);
        game.getInput().release(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 3);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Runs frames of the game, the link updated after each.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
            link.update();
        }
    }

    /**
     * Returns the in-game editor.
     *
     * @return The editor.
     */
    private LiveEditor editor()
    {
        return assertInstanceOf(LiveEditing.class, game.getEditing()).getEditor();
    }

    /**
     * Returns the drag of the running dust.
     *
     * @return The drag.
     */
    private double drag()
    {
        return game.getParticles().getDust().getRunEmitter().getDefinition().getDrag();
    }

    /**
     * Plays with a session over the loopback network and attaches the link.
     *
     * @return The session.
     */
    private DesktopAttach attach()
    {
        final Transport[] opened = new Transport[1];
        final DesktopAttach attach = new DesktopAttach(() ->
        {
            opened[0] = network.open(SessionProtocol.DEFAULT_PORT);
            return List.of(opened[0]);
        }, () -> now[0], saves.getLog());
        play(attach);
        final GameSession session = attach.getSession();
        assertNotNull(session);
        assertTrue(editor().getNotice().startsWith(GameSession.NOTICE_ATTACH + session.getCode()),
                   editor().getNotice());
        link.connect(network.open(0), opened[0].getLocalAddress(), session.getCode(), "Editor");
        frames(20);
        assertTrue(link.isAttached());
        return attach;
    }

    /**
     * The dust's drag changed by the link is followed by the puffs from the next step; the hello describes Fox Hop.
     */
    @Test
    void testDragFromLink()
    {
        attach();
        assertEquals(EditorAttach.GAME_ID, events.hello.gameId());
        assertEquals(GameSession.NOTICE_ATTACHED + "Editor", editor().getNotice());
        assertTrue(events.hello.formats().contains(ParticleLoader.FORMAT),
                   events.hello.formats().toString());
        final String base = editor().getDocument(Dust.RUN_FILE).getHash();

        final OperationGroup group = new OperationGroup(List.of(Operation.replace("/drag", NEW_DRAG)), "drag");
        link.send(new JournalGroup(Dust.RUN_FILE.path(), 0, base, group));
        frames(30);

        assertEquals(NEW_DRAG, drag(), events.lines + " " + saves.getMessages());
        assertTrue(events.lines.stream().anyMatch(line -> line.startsWith("applied")), events.lines.toString());
    }

    /**
     * A crate changed in the game reaches the link.
     */
    @Test
    void testCrateFromGame()
    {
        attach();
        editor().post(CRATE,
                      new OperationGroup(List.of(Operation.replace("/traits/" + Physics.RIGID_BODY + "/halfWidth",
                                                                   0.6)),
                                         "crate"));
        frames(3);

        assertTrue(events.lines.contains("group " + CRATE.path()), events.lines.toString());
    }

    /**
     * The session ends with the play scene.
     */
    @Test
    void testClosedWithEditor()
    {
        final DesktopAttach attach = attach();
        game.close();
        game = null;

        assertNull(attach.getSession());
    }

    /**
     * No session without a development build.
     */
    @Test
    void testNoSession()
    {
        play(null);

        assertNull(game.getEditing());
    }

    /**
     * The desktop session over UDP on {@code 127.0.0.1}: started with the development build; a port in use is logged
     * and the game goes on.
     */
    @Test
    void testDesktopPort()
    {
        final DesktopAttach busy;
        try (Transport blocker = SessionWay.UDP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT))
        {
            assertNotNull(blocker.getLocalAddress());
            busy = new DesktopAttach(() -> now[0], saves.getLog());
            play(busy);
            assertNull(busy.getSession());
            assertTrue(saves.getMessages().stream().anyMatch(line -> line.contains(DesktopAttach.NOT_STARTED)),
                       saves.getMessages().toString());
            busy.update();
            game.close();
            game = null;
        }
        final DesktopAttach free = new DesktopAttach(() -> now[0], saves.getLog());
        play(free);
        assertNotNull(free.getSession());
        assertTrue(editor().getNotice().endsWith("(port " + SessionProtocol.DEFAULT_PORT + ")"), editor().getNotice());
    }

    /**
     * Records what the link is told.
     */
    private static final class Events implements LinkListener
    {
        /** The lines. */
        private final List<String> lines = new ArrayList<>();
        /** The hello. */
        private SessionHello hello;

        @Override
        public void onHello(SessionHello received)
        {
            hello = received;
        }

        @Override
        public void onGroup(JournalGroup group)
        {
            lines.add("group " + group.getDocument());
        }

        @Override
        public void onApplied(int number, String key, int revision, String hash)
        {
            lines.add("applied " + key);
        }
    }
}
