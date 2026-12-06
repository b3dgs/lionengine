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

import java.util.Collections;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Shows {@link DebugOverlayExample} in a desktop window: {@code F3} shows and hides the overlay, which counts the
 * bytes allocated per frame with the counter of the JDK ({@link JdkAllocationCounter}) and the draw calls of the AWT
 * renderer; the log is at {@link LogLevel#INFO}, so the bounces of the crates reach the console (REQ-DEBUG-001 to
 * REQ-DEBUG-004, REQ-DOC-001, ADR-0213).
 *
 * @since 11.0.0
 */
public final class DebugOverlayDesktop
{
    /** Shows and hides the overlay. */
    public static final Action TOGGLE = DebugKeys.TOGGLE;

    /**
     * Private constructor.
     */
    private DebugOverlayDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game in a desktop window.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static Game create(Log log)
    {
        final AwtPlatform platform = new AwtPlatform(DebugOverlayExample.WIDTH,
                                                     DebugOverlayExample.HEIGHT,
                                                     new DisplayRequest(ScreenMode.WINDOWED,
                                                                        null,
                                                                        null,
                                                                        ScalingPolicy.FIT,
                                                                        Collections.emptyList()),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        return Game.wire(platform, backend, System::nanoTime, log);
    }

    /**
     * Opens the window and runs the game until the window is closed. A Java 25 launch entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        create(log).run();
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The platform, with the {@link com.b3dgs.lionengine.platform.awt.AwtSurface} capability.
     * @param loop The game loop.
     * @param example The example, both callbacks of the loop.
     * @param font The font of the overlay.
     * @param input The state of the keyboard, to press {@code F3} on in a test.
     * @since 11.0.0
     */
    public record Game(Platform platform, GameLoop loop, DebugOverlayExample example, DebugFont font, InputState input)
    {
        /**
         * Wires the game: the font, the example with the allocation counter of the JDK, the keyboard, and an update
         * that toggles the overlay on {@code F3}.
         *
         * @param platform The platform, not started, with an AWT surface.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final DebugFont font = DebugFont.load(backend.getTextureStore());
            final DebugOverlayExample example = new DebugOverlayExample(backend, font.font(), log);
            example.getOverlay().setAllocationCounter(new JdkAllocationCounter());
            final InputState input = DebugKeys.createInput();
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, step ->
            {
                input.advance();
                if (input.wasPressed(TOGGLE))
                {
                    example.getOverlay().setVisible(!example.getOverlay().isVisible());
                }
                example.update(step);
            }, example);
            DebugKeys.attach(platform, loop.getInbox(), input);
            return new Game(platform, loop, example, font, input);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then releases the example and the font.
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            close();
        }

        /**
         * Releases the example and the font.
         */
        public void close()
        {
            example.close();
            font.release();
        }
    }
}
