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
package com.b3dgs.lionengine.examples.resources;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.examples.resources.SaveOnBackgroundExample.Progress;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link SaveOnBackgroundExample} on the headless platform: the progress is saved when the application goes to the
 * background, only if it changed, and read back at the next start (REQ-DOC-001, REQ-SAVE-006, REQ-SAVE-007).
 */
final class SaveOnBackgroundExampleTest
{
    /** Logical frame size of the test. */
    private static final int SIZE = 64;
    /** Backup key of the progress, which exists once the progress was saved twice. */
    private static final ResourceKey BACKUP = new ResourceKey(SaveOnBackgroundExample.PROGRESS_KEY.path() + ".bak");

    /** The memory the saves go to, kept across the starts of a test. */
    private final MemoryProvider memory = new MemoryProvider();
    /** The store of the saves. */
    private final SaveStore store = new SaveStore(memory);
    /** Levels of the messages logged. */
    private final List<LogLevel> logged = new ArrayList<>();
    /** The log of the game, recording the levels. */
    private final Log log = new Log((level, message, error) -> logged.add(level));
    /** Game loop of the platform. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
    {
        // Nothing updates.
    }, (alpha, delta) ->
    {
        // Nothing renders.
    });
    /** The platform of the game, started. */
    private final HeadlessPlatform platform = new HeadlessPlatform(SIZE,
                                                                   SIZE,
                                                                   new DisplayRequest(ScreenMode.WINDOWED,
                                                                                      null,
                                                                                      null,
                                                                                      ScalingPolicy.FIT,
                                                                                      Collections.emptyList()),
                                                                   new Log().getSink());

    /**
     * Creates the test: the platform is started.
     */
    SaveOnBackgroundExampleTest()
    {
        platform.start(loop, loop.getInbox());
    }

    /**
     * Posts a lifecycle event and runs the frame that delivers it.
     *
     * @param kind The background or the foreground.
     */
    private void deliver(PlatformEvent.Kind kind)
    {
        platform.post(kind);
        platform.iterate();
    }

    /**
     * Counts the warnings logged.
     *
     * @return The number of warnings.
     */
    private long warnings()
    {
        return logged.stream().filter(LogLevel.WARNING::equals).count();
    }

    /**
     * The progress changed during play is written when the application goes to the background, and read back at the
     * next start; nothing was written before, and nothing is written when it comes back.
     */
    @Test
    void testSavedInTheBackground()
    {
        final SaveOnBackgroundExample game = SaveOnBackgroundExample.attach(platform, store, log);
        assertEquals(Progress.DEFAULTS, game.getProgress());
        assertFalse(game.isProgressAtRisk());
        assertEquals(0L, warnings());

        game.reach(3, 450);
        platform.iterate();
        assertFalse(memory.has(SaveOnBackgroundExample.PROGRESS_KEY));

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertTrue(memory.has(SaveOnBackgroundExample.PROGRESS_KEY));
        deliver(PlatformEvent.Kind.FOREGROUND);
        game.detach();

        final SaveOnBackgroundExample next = SaveOnBackgroundExample.attach(platform, store, log);
        assertEquals(new Progress(3, 450), next.getProgress());
        assertFalse(next.isProgressAtRisk());
        assertEquals(0L, warnings());
    }

    /**
     * A background of a progress that did not change since the last save writes nothing: the key is not replaced, so no
     * backup is made.
     */
    @Test
    void testNothingToSave()
    {
        final SaveOnBackgroundExample game = SaveOnBackgroundExample.attach(platform, store, log);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertFalse(memory.has(SaveOnBackgroundExample.PROGRESS_KEY));

        game.reach(2, 10);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        deliver(PlatformEvent.Kind.BACKGROUND);
        assertTrue(memory.has(SaveOnBackgroundExample.PROGRESS_KEY));
        assertFalse(memory.has(BACKUP));

        game.reach(4, 20);
        deliver(PlatformEvent.Kind.BACKGROUND);
        assertTrue(memory.has(BACKUP));
    }

    /**
     * A detached game no longer saves.
     */
    @Test
    void testDetach()
    {
        final SaveOnBackgroundExample game = SaveOnBackgroundExample.attach(platform, store, log);
        game.detach();
        game.detach();
        game.reach(5, 99);

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertFalse(memory.has(SaveOnBackgroundExample.PROGRESS_KEY));
        game.save();
        assertTrue(memory.has(SaveOnBackgroundExample.PROGRESS_KEY));
    }

    /**
     * A corrupt file and a file of a newer version give the defaults with a warning, and the game goes on;
     * the refused content is kept aside at the start, the first one refused only, so that the second one is at risk.
     */
    @Test
    void testUnreadableProgress()
    {
        store.write(SaveOnBackgroundExample.PROGRESS_KEY, "{\"format\": ".getBytes(StandardCharsets.UTF_8));
        final SaveOnBackgroundExample corrupt = SaveOnBackgroundExample.attach(platform, store, log);
        corrupt.detach();
        assertEquals(Progress.DEFAULTS, corrupt.getProgress());
        assertEquals(1L, warnings());
        assertFalse(corrupt.isProgressAtRisk());
        assertTrue(store.delete(SaveOnBackgroundExample.REFUSED_KEY));

        final byte[] newer = new JsonWriter().beginObject()
                                             .name(Configuration.FORMAT)
                                             .value(SaveOnBackgroundExample.FORMAT)
                                             .name(Configuration.VERSION)
                                             .value(SaveOnBackgroundExample.VERSION + 1)
                                             .endObject()
                                             .toBytes();
        store.write(SaveOnBackgroundExample.PROGRESS_KEY, newer);
        final SaveOnBackgroundExample later = SaveOnBackgroundExample.attach(platform, store, log);
        assertEquals(Progress.DEFAULTS, later.getProgress());
        assertEquals(2L, warnings());

        assertFalse(later.isProgressAtRisk());
        assertArrayEquals(newer, store.read(SaveOnBackgroundExample.REFUSED_KEY, (key, data) -> data));
        later.detach();

        store.write(SaveOnBackgroundExample.PROGRESS_KEY, "{".getBytes(StandardCharsets.UTF_8));
        assertTrue(SaveOnBackgroundExample.attach(platform, store, log).isProgressAtRisk());
    }

    /**
     * A bad member gives its default with a warning, and the other member keeps its value; a member that a later
     * version of the game added is ignored.
     */
    @Test
    void testBadMember()
    {
        final String text = """
            {
              "format": "example.progress",
              "version": 1,
              "level": "three",
              "score": 450,
              "lives": 2
            }
            """;
        store.write(SaveOnBackgroundExample.PROGRESS_KEY, text.getBytes(StandardCharsets.UTF_8));

        final SaveOnBackgroundExample game = SaveOnBackgroundExample.attach(platform, store, log);

        assertEquals(new Progress(Progress.DEFAULTS.level(), 450), game.getProgress());
        assertEquals(1L, warnings());
        assertFalse(game.isSavingOff());
        assertTrue(game.save());
    }
}
