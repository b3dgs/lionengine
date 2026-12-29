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
package com.b3dgs.lionengine.examples.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.debug.DebugOverlay;
import com.b3dgs.lionengine.debug.LogConsole;
import com.b3dgs.lionengine.debug.Profiler;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs the debug overlay example headless: over the recording backend, then wired as on the desktop over the AWT
 * renderer drawing into images in memory (REQ-DEBUG-001 to REQ-DEBUG-004, REQ-DEBUG-006, REQ-DOC-001,
 * ADR-0215).
 */
final class DebugOverlayExampleTest
{
    /** Step and frame time at 60 Hz, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** Frames played: four seconds. */
    private static final int FRAMES = 240;
    /** Tolerance of the rates. */
    private static final double EPSILON = 1.0E-6;
    /** Outline entries of the three crates: four bands each. */
    private static final long BOX_ENTRIES = 12L;
    /** Outline entries of the plank: one line per edge. */
    private static final long PLANK_ENTRIES = 4L;

    /**
     * Returns the number of entries of the outline of the ball, as drawn by {@link Shapes#circle}.
     *
     * @return The number of entries.
     */
    private static long ballEntries()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(DebugOverlayExample.WIDTH, DebugOverlayExample.HEIGHT, 1);
        try (Shapes shapes = new Shapes(backend))
        {
            final double scale = Crates.PIXELS_PER_METER;
            final double x = Crates.BALL_X * scale;
            final double y = DebugOverlayExample.HEIGHT - Crates.BALL_Y * scale;
            shapes.circle(commands, (float) x, (float) y, (float) (Crates.BALL_RADIUS * scale));
        }
        return commands.size();
    }

    /**
     * Counts the entries of a tint.
     *
     * @param frame The recorded frame.
     * @param tint The tint.
     * @return The number of entries.
     */
    private static long count(List<RecordedCommand> frame, int tint)
    {
        return frame.stream().filter(command -> command.getTint() == tint).count();
    }

    /**
     * Presents a frame of the example, as the loop wiring does.
     *
     * @param example The example.
     * @param commands The commands of the frame.
     * @param backend The renderer.
     */
    private static void present(DebugOverlayExample example, CommandBuffer commands, RecordingBackend backend)
    {
        commands.clear();
        example.render(0.5, STEP);
        backend.present(commands);
    }

    /**
     * The crates bounce and log it to the console, the boxes are outlined above the crates, the ball as a circle and
     * the turning plank at its angle, the overlay is drawn last on its layer, and closing puts the sink of the log
     * back.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();
        final DebugFont font = DebugFont.load(backend);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        final LogSink sink = log.getSink();
        final CommandBuffer commands = new CommandBuffer(DebugOverlayExample.WIDTH, DebugOverlayExample.HEIGHT, 1);
        final DebugOverlayExample example = new DebugOverlayExample(backend, commands, font.font(), log);
        example.enter();
        final LogConsole console = example.getConsole();
        assertSame(console, log.getSink());

        for (int i = 0; i < FRAMES; i++)
        {
            example.update(STEP);
            present(example, commands, backend);
        }

        assertTrue(example.getBounces() > 0);
        assertTrue(console.getLineCount() > 0);
        final StringBuilder line = new StringBuilder();
        console.appendLine(0, line);
        assertTrue(line.toString().startsWith(Crates.BOUNCED), line::toString);
        assertEquals(60.0, example.getStats().getFramesPerSecond(), EPSILON);
        assertEquals(60.0, example.getStats().getStepsPerSecond(), EPSILON);
        final List<RecordedCommand> frame = backend.getLastFrame();
        assertTrue(ballEntries() > PLANK_ENTRIES);
        assertEquals(BOX_ENTRIES + ballEntries() + PLANK_ENTRIES, count(frame, CollisionBoxes.DEFAULT_SOLID));
        assertEquals(FRAMES * STEP * Crates.PLANK_SPIN, example.getPlankAngle(), EPSILON);
        assertEquals(4L, count(frame, CollisionBoxes.DEFAULT_TRIGGER));
        assertEquals(3L, count(frame, Crates.CRATE));
        assertEquals(DebugOverlay.DEFAULT_LAYER, frame.get(frame.size() - 1).getLayer());
        assertEquals(1L, count(frame, DebugOverlay.BACKGROUND));

        example.getOverlay().setVisible(false);
        present(example, commands, backend);
        assertTrue(backend.getLastFrame().stream().noneMatch(c -> c.getLayer() == DebugOverlay.DEFAULT_LAYER));

        example.exit();
        font.release();
        assertSame(sink, log.getSink());
    }

    /**
     * Wired as on the desktop, the AWT renderer counts its draw calls, the counter of the JDK counts allocations, the
     * profiler measures the parts of the frame and the systems of the crates, and {@code F3} hides the overlay and
     * stops the measures.
     */
    @Test
    void testDesktopKey()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(DebugOverlayExample.WIDTH,
                                                               DebugOverlayExample.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        final ControllableClock clock = new ControllableClock();
        final DebugOverlayDesktop.Game game = DebugOverlayDesktop.Game.wire(platform, backend, clock, new Log());
        game.wiring().start(game.example());
        platform.iterate();
        clock.advance(FRAME_NANOS);
        platform.iterate();

        final DebugOverlay overlay = game.example().getOverlay();
        assertTrue(overlay.isVisible());
        assertInstanceOf(JdkAllocationCounter.class, overlay.getAllocationCounter());
        assertTrue(overlay.getAllocationCounter().getAllocatedBytes() > 0L);
        assertTrue(backend.getDrawCalls() > 0);

        final Profiler profiler = overlay.getProfiler();
        final StringBuilder sections = new StringBuilder();
        for (int i = 0; i < profiler.getCount(); i++)
        {
            sections.append(profiler.getDepth(i)).append(profiler.getName(i)).append(' ');
        }
        assertEquals("0draw 0present 0update 1TransformCaptureSystem 1MovementSystem ", sections.toString());
        assertTrue(profiler.getFrames() > 0);
        assertTrue(profiler.isEnabled());

        game.input().press(Key.F3);
        clock.advance(FRAME_NANOS);
        platform.iterate();
        game.input().release(Key.F3);
        clock.advance(FRAME_NANOS);
        platform.iterate();

        assertFalse(overlay.isVisible());
        assertFalse(profiler.isEnabled());
        game.close();
    }
}
