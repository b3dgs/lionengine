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
package com.b3dgs.lionengine.editor.session;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.network.NetAddress;

/**
 * Test {@link GameAttachment}: the workspace attached to a running game (ADR-0403).
 */
final class GameAttachmentTest
{
    /** The temporary folder. */
    @TempDir Path temp;

    /**
     * Opens the dust in the game and attaches.
     *
     * @param fixture The fixture.
     */
    private static void attach(AttachmentFixture fixture)
    {
        fixture.editor.getDocument(AttachmentFixture.DUST);
        fixture.attach();
    }

    /**
     * The hello links the opened documents, the journal of the run is replayed, and no document differs.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testAttachReplaysJournal() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            fixture.editor.post(AttachmentFixture.DUST, AttachmentFixture.drag(2L));
            fixture.inbox.deliverAll();
            fixture.attach();

            assertTrue(fixture.attachment.isAttached());
            assertEquals(AttachmentFixture.CONFIG.gameId(), fixture.attachment.getHello().gameId());
            assertEquals(List.of(fixture.dust), fixture.attachment.getLinked());
            assertEquals(2L, fixture.windowDrag());
            assertEquals(List.of(), fixture.attachment.getDifferent());
            assertEquals(List.of(), fixture.events.different);
            assertEquals(List.of(), fixture.events.leftOut);
            assertTrue(fixture.workspace.isChanged(fixture.dust));
        }
    }

    /**
     * A value changed in the window reaches the game, which reloads it.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testWindowChangeReachesGame() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            attach(fixture);
            fixture.workspace.apply(fixture.dust, AttachmentFixture.drag(3L));
            fixture.pump();

            assertEquals(3L, fixture.gameDrag());
            assertEquals(List.of(Long.valueOf(3L)), fixture.reloads);
            assertEquals(List.of(), fixture.attachment.getDifferent());
        }
    }

    /**
     * A file of a format the game follows, which the game did not open yet, is linked by its first change, sent with
     * the base of the project, and the game opens and changes it.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testUnopenedLinkedByChange() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            fixture.attach();
            assertEquals(List.of(), fixture.attachment.getLinked());
            fixture.workspace.open(fixture.dust);
            fixture.workspace.apply(fixture.dust, AttachmentFixture.drag(6L));
            fixture.pump();

            assertEquals(List.of(fixture.dust), fixture.attachment.getLinked());
            assertEquals(6L, fixture.gameDrag());
            assertEquals(List.of(Long.valueOf(6L)), fixture.reloads);
            assertEquals(List.of(), fixture.attachment.getDifferent());
        }
    }

    /**
     * A change made in the game reaches the window, which does not send it back.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testGameChangeReachesWindow() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            attach(fixture);
            fixture.editor.post(AttachmentFixture.DUST, AttachmentFixture.drag(5L));
            fixture.pump();

            assertEquals(5L, fixture.windowDrag());
            assertTrue(fixture.workspace.isChanged(fixture.dust));
            assertEquals(List.of(), fixture.attachment.getDifferent());
            assertEquals(1, fixture.editor.getJournalSize());
        }
    }

    /**
     * A document that differs is told, and the project version sent makes them equal.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testDifferentAndProjectVersion() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            final Path file = fixture.project.resolve(AttachmentFixture.DUST.path());
            Files.writeString(file,
                              Files.readString(file, StandardCharsets.UTF_8).replace("\"drag\": 4", "\"drag\": 7"),
                              StandardCharsets.UTF_8);
            attach(fixture);

            assertEquals(List.of(fixture.dust), fixture.events.different);
            assertEquals(List.of(fixture.dust), fixture.attachment.getDifferent());

            fixture.attachment.sendProjectVersion(fixture.dust);
            fixture.pump();

            assertEquals(7L, fixture.gameDrag());
            assertEquals(List.of(), fixture.attachment.getDifferent());
            assertThrows(IllegalArgumentException.class, () -> fixture.attachment.sendProjectVersion(null));
            final File unknown = new File("unknown.json");
            assertThrows(IllegalArgumentException.class, () -> fixture.attachment.sendProjectVersion(unknown));
        }
    }

    /**
     * A group of a different base, one of whose tests fails, is skipped, the reason naming the test.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testSkipped() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            attach(fixture);
            fixture.workspace.apply(fixture.dust, AttachmentFixture.drag(9L));
            fixture.editor.post(AttachmentFixture.DUST, AttachmentFixture.drag(5L));
            fixture.pump();

            assertTrue(fixture.events.lines.contains("skipped " + AttachmentFixture.DUST.path()
                                                     + ": the base differs and a test failed at /drag"),
                       fixture.events.lines.toString());
        }
    }

    /**
     * A key of the game with no file is left out.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testLeftOut() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            fixture.editor.getDocument(AttachmentFixture.SMOKE);
            attach(fixture);

            assertEquals(List.of(AttachmentFixture.SMOKE.path()), fixture.attachment.getLeftOut());
            assertEquals(List.of(AttachmentFixture.SMOKE.path()), fixture.events.leftOut);

            fixture.editor.post(AttachmentFixture.SMOKE, AttachmentFixture.drag(5L));
            fixture.pump();

            assertTrue(fixture.events.lines.contains("skipped " + AttachmentFixture.SMOKE.path() + ": "
                                                     + GameAttachment.NO_FILE),
                       fixture.events.lines.toString());
        }
    }

    /**
     * A group refused by the game is undone in the window when it is still its last change.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testRefusedUndone() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            attach(fixture);
            fixture.workspace.apply(fixture.dust, AttachmentFixture.drag(AttachmentFixture.MAX_DRAG + 1L));
            fixture.pump();

            assertEquals(AttachmentFixture.OLD_DRAG, fixture.gameDrag());
            assertEquals(AttachmentFixture.OLD_DRAG, fixture.windowDrag());
            assertTrue(fixture.events.lines.contains("refused dust.json true"), fixture.events.lines.toString());
        }
    }

    /**
     * A group refused by the game is kept when the window changed the document since; the next group, of a base the
     * game does not have, is refused and undone, and the document differs.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testRefusedKept() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            attach(fixture);
            fixture.workspace.apply(fixture.dust, AttachmentFixture.drag(AttachmentFixture.MAX_DRAG + 1L));
            fixture.workspace.apply(fixture.dust, AttachmentFixture.drag(2L), false);
            fixture.pump();

            assertEquals(AttachmentFixture.MAX_DRAG + 1L, fixture.windowDrag());
            assertEquals(List.of("refused dust.json false", "refused dust.json true"),
                         fixture.events.lines.stream().filter(line -> line.startsWith("refused")).toList());
            assertEquals(List.of(fixture.dust), fixture.attachment.getDifferent());
        }
    }

    /**
     * The controls reach the game and its state comes back.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testControls() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            attach(fixture);
            fixture.attachment.pause();
            fixture.pump();
            assertTrue(fixture.editor.isPaused());
            fixture.attachment.step();
            fixture.attachment.setSlowdown(2);
            fixture.pump();
            assertEquals(2, fixture.editor.getSlowdown());
            fixture.attachment.resume();
            fixture.pump();

            assertFalse(fixture.editor.isPaused());
            assertTrue(fixture.events.lines.contains("state true 1"), fixture.events.lines.toString());
            assertTrue(fixture.events.lines.contains("state false 2"), fixture.events.lines.toString());
        }
    }

    /**
     * The end of the session is told and the workspace is no longer sent.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testEnded() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            attach(fixture);
            fixture.session.close();
            fixture.pump();

            assertFalse(fixture.attachment.isAttached());
            assertEquals(List.of(), fixture.attachment.getLinked());
            assertTrue(fixture.events.lines.stream().anyMatch(line -> line.startsWith("ended")),
                       fixture.events.lines.toString());

            fixture.workspace.apply(fixture.dust, AttachmentFixture.drag(3L));
            fixture.pump();
            assertEquals(3L, fixture.windowDrag());
        }
    }

    /**
     * A wrong code ends the attachment with its reason.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testWrongCode() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            final var transport = fixture.network.open(0);
            fixture.session.start(List.of(transport));
            fixture.attachment.connect(fixture.network.open(0), transport.getLocalAddress(), "000000", "Editor");
            fixture.pump();

            assertFalse(fixture.attachment.isAttached());
            assertTrue(fixture.events.lines.stream().anyMatch(line -> line.startsWith("ended")),
                       fixture.events.lines.toString());
        }
    }

    /**
     * The arguments are checked.
     *
     * @throws IOException If the fixture fails.
     */
    @Test
    void testArguments() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            assertThrows(IllegalArgumentException.class,
                         () -> new GameAttachment(null, fixture.events, fixture.time));
            assertThrows(IllegalArgumentException.class,
                         () -> new GameAttachment(fixture.workspace, null, fixture.time));
            final NetAddress address = NetAddress.parse("127.0.0.1", 1);
            assertThrows(IllegalArgumentException.class,
                         () -> fixture.attachment.connect((SessionWay) null, address, "1", "E"));
        }
    }

    /**
     * The listener does nothing by default.
     */
    @Test
    void testListenerDefaults()
    {
        final AttachmentListener listener = new AttachmentListener()
        {
            // Defaults only.
        };
        assertDoesNotThrow(() ->
        {
            listener.onAttached(null);
            listener.onLinked(List.of(), List.of());
            listener.onSkipped("key", "reason");
            listener.onRefused(new File("file"), "message", false);
            listener.onState(false, 1);
            listener.onEnded("reason");
        });
    }

    /**
     * Test the project version of a file whose content in the game is not known: it was opened by the group of the
     * window that the game refused. The command does not fail, and the refusal of the game is told (ADR-0469).
     *
     * @throws IOException If the copy fails.
     */
    @Test
    void testProjectVersionUnknownInGame() throws IOException
    {
        try (AttachmentFixture fixture = new AttachmentFixture(temp))
        {
            fixture.attach();
            fixture.workspace.open(fixture.dust);
            fixture.workspace.apply(fixture.dust, AttachmentFixture.drag(AttachmentFixture.MAX_DRAG + 1L));
            fixture.pump();
            assertEquals(List.of(fixture.dust), fixture.attachment.getDifferent());
            fixture.events.lines.clear();

            fixture.attachment.sendProjectVersion(fixture.dust);
            fixture.pump();

            assertEquals(List.of("refused dust.json false"), fixture.events.lines);
        }
    }
}
