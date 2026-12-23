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
package com.b3dgs.lionengine.showcase.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.session.EditorLink;
import com.b3dgs.lionengine.edit.session.GameSession;
import com.b3dgs.lionengine.edit.session.LinkListener;
import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.meadow.app.DevelopmentBuild;
import com.b3dgs.lionengine.showcase.meadow.app.Game;

/**
 * Device test of the desktop editor attached to Fox Hop on Android (REQ-EDIT-005, editor-attachment.md, "In the game",
 * ADR-0407): in a development build the game serves the session over UDP and TCP on port
 * {@value SessionProtocol#DEFAULT_PORT}; an editor link on the device joins over UDP on {@code 127.0.0.1} with the code
 * of the notice line and changes the dust's {@code drag}, which the puffs follow, then leaves and a link joins over TCP
 * on {@code 127.0.0.1}, the way of {@code adb forward}. Compiled in a development build only (its source folder is
 * added by {@code -Pshowcase.develop=true}); the Android verification job runs it with that property.
 */
@RunWith(AndroidJUnit4.class)
public final class AttachDeviceTest
{
    /** The dust of a run. */
    private static final ResourceKey DUST = new ResourceKey("particles/dust.json");
    /** The drag sent by the link. */
    private static final double NEW_DRAG = 8.0;
    /** Longest wait of a step, in milliseconds. */
    private static final long TIMEOUT_MILLIS = 60_000L;
    /** Pause between two updates of the link, in milliseconds. */
    private static final long POLL_MILLIS = 15L;
    /** The name of the editor. */
    private static final String EDITOR = "Device test";

    /**
     * Returns the pairing code shown in the notice line, waiting for the session to wait for an editor.
     *
     * @param game The game.
     * @return The code.
     * @throws InterruptedException If interrupted.
     */
    private static String code(Game game) throws InterruptedException
    {
        final long end = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
        String notice = ShowcaseActivityTest.read(game, () -> DevelopmentBuild.getEditor(game).getNotice());
        while (notice == null || !notice.startsWith(GameSession.NOTICE_ATTACH))
        {
            assertTrue("The session waits for an editor: " + notice, SystemClock.uptimeMillis() < end);
            SystemClock.sleep(POLL_MILLIS);
            notice = ShowcaseActivityTest.read(game, () -> DevelopmentBuild.getEditor(game).getNotice());
        }
        final int start = GameSession.NOTICE_ATTACH.length();
        return notice.substring(start, start + SessionProtocol.CODE_LENGTH);
    }

    /**
     * Updates the link until it is attached.
     *
     * @param link The link.
     */
    private static void attached(EditorLink link)
    {
        final long end = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
        while (!link.isAttached())
        {
            assertTrue("The link attaches: " + link.getState(), SystemClock.uptimeMillis() < end);
            link.update();
            SystemClock.sleep(POLL_MILLIS);
        }
    }

    /**
     * Joins over a way with the code of the notice line.
     *
     * @param game The game.
     * @param way The way.
     * @return The attached link.
     * @throws InterruptedException If interrupted.
     */
    private static EditorLink join(Game game, SessionWay way) throws InterruptedException
    {
        final EditorLink link = new EditorLink(new LinkListener()
        {
            // Nothing recorded: the test reads the game.
        }, System::nanoTime);
        link.connect(way,
                     NetAddress.parse(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT),
                     code(game),
                     EDITOR);
        attached(link);
        return link;
    }

    /**
     * The link over UDP changes the dust's drag, followed by the game; then a link joins over TCP.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testAttachOverUdpThenTcp() throws InterruptedException
    {
        try (ActivityScenario<FoxHopAndroid> scenario = ActivityScenario.launch(FoxHopAndroid.class))
        {
            final Game game = ShowcaseActivityTest.play(scenario);
            try (EditorLink udp = join(game, SessionWay.UDP))
            {
                final String base = ShowcaseActivityTest.read(game,
                                                              () -> DevelopmentBuild.getEditor(game)
                                                                                    .getDocument(DUST)
                                                                                    .getHash());
                udp.send(new JournalGroup(DUST.path(),
                                          0,
                                          base,
                                          new OperationGroup(List.of(Operation.replace("/drag", NEW_DRAG)), "drag")));
                final long end = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
                while (ShowcaseActivityTest.read(game,
                                                 () -> DevelopmentBuild.getDefinition(game, DUST).getDrag()) != NEW_DRAG)
                {
                    assertTrue("The game follows the drag of the editor", SystemClock.uptimeMillis() < end);
                    udp.update();
                    SystemClock.sleep(POLL_MILLIS);
                }
            }
            try (EditorLink tcp = join(game, SessionWay.TCP))
            {
                assertEquals(GameSession.NOTICE_ATTACHED + EDITOR,
                             ShowcaseActivityTest.read(game, () -> DevelopmentBuild.getEditor(game).getNotice()));
            }
        }
    }
}
