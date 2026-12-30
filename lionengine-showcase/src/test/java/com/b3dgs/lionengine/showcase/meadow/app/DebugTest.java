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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.debug.DebugOverlay;
import com.b3dgs.lionengine.debug.LogConsole;
import com.b3dgs.lionengine.debug.Profiler;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the debug overlay of the development build of Fox Hop, over the recording backend: absent by
 * default, shown and hidden by {@code F3} over the play scene with the collision boxes, and the log sink put back when
 * the game closes (REQ-DEBUG-001 to REQ-DEBUG-004, ADR-0215).
 */
final class DebugTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The log of the game. */
    private final Log log = new Log();
    /** The sink of the log before the game. */
    private final LogSink sink = log.getSink();
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    DebugTest()
    {
        super();
    }

    /**
     * Closes the game, once.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
            game = null;
        }
    }

    /**
     * Creates the game and plays up to the end of the ready pause.
     *
     * @param debug {@code true} for a development build.
     */
    private void play(boolean debug)
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend();
        platform.attach(renderer);
        log.setLevel(LogLevel.INFO);
        game = FoxHop.create(GameContexts.create(platform, renderer, () -> now[0], log), debug, false);
        game.start();
        frames(2);
        tap(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Presses and releases a key.
     *
     * @param code The code.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Counts the entries of the last frame on the layer of the overlay.
     *
     * @return The entries of the overlay.
     */
    private long overlay()
    {
        return renderer.getLastFrame().stream().filter(c -> c.getLayer() == DebugOverlay.DEFAULT_LAYER).count();
    }

    /**
     * Counts the entries of the last frame of a tint.
     *
     * @param tint The tint.
     * @return The entries.
     */
    private long tinted(int tint)
    {
        final List<RecordedCommand> frame = renderer.getLastFrame();
        return frame.stream().filter(command -> command.getTint() == tint).count();
    }

    /**
     * Without the argument the game has no tools: {@code F3} draws nothing and the log keeps its sink.
     */
    @Test
    void testOffByDefault()
    {
        play(false);

        assertNull(game.getProbe());
        assertSame(sink, log.getSink());
        tap(Key.F3);
        assertEquals(0L, overlay());
        assertEquals(0L, tinted(CollisionBoxes.DEFAULT_SOLID));
    }

    /**
     * A development build starts hidden, {@code F3} shows the overlay and the boxes of the play scene on the last
     * layer, and {@code F3} again hides them.
     */
    @Test
    void testToggle()
    {
        play(true);

        assertInstanceOf(DebugProbe.class, game.getProbe());
        assertEquals(0L, overlay());
        assertEquals(0L, tinted(CollisionBoxes.DEFAULT_SOLID));

        tap(Key.F3);
        frames(1);

        assertTrue(overlay() > 0L);
        assertEquals(1L, tinted(DebugOverlay.BACKGROUND));
        assertEquals(DebugOverlay.DEFAULT_LAYER, renderer.getLastFrame().get(renderer.getLastFrame().size() - 1)
                                                         .getLayer());
        assertTrue(tinted(CollisionBoxes.DEFAULT_SOLID) + tinted(CollisionBoxes.DEFAULT_TRIGGER) > 0L);
        assertTrue(((DebugProbe) game.getProbe()).getOverlay().isVisible());

        tap(Key.F3);
        frames(1);

        assertEquals(0L, overlay());
        assertEquals(0L, tinted(CollisionBoxes.DEFAULT_SOLID));
        assertFalse(((DebugProbe) game.getProbe()).getOverlay().isVisible());
    }

    /**
     * The profiler measures the systems of the world while the overlay is shown, and nothing while it is hidden.
     */
    @Test
    void testProfiler()
    {
        play(true);
        final Profiler profiler = ((DebugProbe) game.getProbe()).getProfiler();
        assertFalse(profiler.isEnabled());
        assertEquals(0, profiler.getCount());
        tap(Key.F3);
        frames(3);
        assertTrue(profiler.isEnabled());
        final List<String> names = new ArrayList<>();
        for (int i = 0; i < profiler.getCount(); i++)
        {
            names.add(profiler.getName(i));
        }
        assertTrue(names.contains(DynamicsSystem.class.getSimpleName()), names.toString());
        tap(Key.F3);
        assertFalse(profiler.isEnabled());
    }

    /**
     * The console of a development build is in front of the log, shows what the game logs, and gives the sink back when
     * the game closes.
     */
    @Test
    void testLogSink()
    {
        play(true);
        final DebugProbe probe = (DebugProbe) game.getProbe();
        final LogConsole console = probe.getConsole();
        assertSame(console, log.getSink());

        log.log(LogLevel.INFO, "debug line");

        assertEquals(1, console.getLineCount());
        game.close();
        game = null;
        assertSame(sink, log.getSink());
    }
}
