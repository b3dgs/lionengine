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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Shows {@link DebugOverlayExample} in a desktop window: {@code F3} shows and hides the overlay, which counts the
 * bytes allocated per frame with the counter of the JDK ({@link JdkAllocationCounter}) and the draw calls of the AWT
 * renderer; the log is at {@link LogLevel#INFO}, so the bounces of the crates reach the console (REQ-DEBUG-001 to
 * REQ-DEBUG-004, REQ-DOC-001, ADR-0215).
 *
 * @since 11.0.0
 */
public final class DebugOverlayDesktop
{
    /** Shows and hides the overlay. */
    public static final Action TOGGLE = DebugKeys.TOGGLE;

    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 512;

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
                                                     DisplayRequest.of(ScreenMode.WINDOWED),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        return Game.wire(platform, backend, System::nanoTime, log);
    }

    /**
     * Opens the window and runs the game until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        create(log).run();
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The platform, with the {@link com.b3dgs.lionengine.platform.awt.AwtSurface} capability.
     * @param wiring The loop wiring, which runs the scene.
     * @param example The example, both callbacks of the loop.
     * @param font The font of the overlay.
     * @param input The state of the keyboard, to press {@code F3} on in a test.
     * @since 11.0.0
     */
    public record Game(Platform platform,
                       GameWiring wiring,
                       DebugOverlayExample example,
                       DebugFont font,
                       InputState input)
    {
        /**
         * Wires the game: the font, the example with the allocation counter of the JDK, the keyboard, and a loop
         * hook that toggles the overlay on {@code F3}.
         *
         * @param platform The platform, not started, with an AWT surface.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, LoopConfig.DEFAULT, clock, log);
            final DebugFont font = DebugFont.load(backend.getTextureStore());
            final DebugOverlayExample example = new DebugOverlayExample(backend,
                                                                        wiring.getCommands(),
                                                                        font.font(),
                                                                        log);
            example.getOverlay().setAllocationCounter(new JdkAllocationCounter());
            final InputState input = DebugKeys.createInput();
            wiring.addInput(input);
            wiring.setLoopHook(new LoopHook()
            {
                @Override
                public void afterStep()
                {
                    if (input.wasPressed(TOGGLE))
                    {
                        example.getOverlay().setVisible(!example.getOverlay().isVisible());
                    }
                }
            });
            DebugKeys.attach(platform, wiring.getInbox(), input);
            return new Game(platform, wiring, example, font, input);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then releases the example and the font.
         */
        public void run()
        {
            wiring.start(example);
            close();
        }

        /**
         * Releases the example and the font.
         */
        public void close()
        {
            wiring.close();
            font.release();
        }
    }
}
