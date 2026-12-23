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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.Log;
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
import com.b3dgs.lionengine.resources.FileStorageProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Shows {@link MovingRectangle} in a desktop window and saves a screenshot of the window on {@code F12} (REQ-FE-004,
 * REQ-SAVE-002, REQ-DOC-001, ADR-0199).
 *
 * <p>
 * The {@link LoopHook} of the loop wiring reads the key after each step, and calls {@link ScreenshotExample#save()}
 * after the render, right after {@code present}: the files {@code screenshot-N.png} go to the per-user folder of the
 * game id {@value #GAME_ID}, {@code FileStorageProvider.forUserData}. Resize the window before the key to see that the
 * capture is the surface as presented, bars included.
 * </p>
 *
 * @since 11.0.0
 */
public final class ScreenshotDesktop
{
    /** Id of the game, the name of its per-user folder. */
    public static final String GAME_ID = "lionengine-screenshot-example";
    /** Screenshot: the action of the key that saves the file. */
    public static final Action SCREENSHOT = ScreenshotKeys.SCREENSHOT;

    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    /**
     * Private constructor.
     */
    private ScreenshotDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game in a desktop window, saving in the per-user folder.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static Game create(Log log)
    {
        final AwtPlatform platform = new AwtPlatform(MovingRectangleDesktop.WIDTH,
                                                     MovingRectangleDesktop.HEIGHT,
                                                     DisplayRequest.of(ScreenMode.WINDOWED),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        ExampleWindow.apply(platform);
        final Resources resources = new Resources(FileStorageProvider.forUserData(GAME_ID));
        return Game.wire(platform, backend, resources, System::nanoTime, log);
    }

    /**
     * Opens the window and runs the game until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        create(new Log()).run();
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The platform, with the {@link com.b3dgs.lionengine.platform.awt.AwtSurface} capability.
     * @param wiring The loop wiring, which runs the scene.
     * @param square The scene of the square.
     * @param input The state of the keyboard, to press {@code F12} on in a test.
     * @since 11.0.0
     */
    public record Game(Platform platform, GameWiring wiring, MovingRectangle square, InputState input)
    {
        /**
         * Wires the game: the scene, the keyboard, and a loop hook that saves after the present when the key was
         * pressed.
         *
         * @param platform The platform, not started, with an AWT surface.
         * @param backend The renderer attached to the platform.
         * @param resources The resources, with a writable provider.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(Platform platform, RenderBackend backend, Resources resources, Clock clock, Log log)
        {
            final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, LoopConfig.DEFAULT, clock, log);
            final MovingRectangle square = new MovingRectangle(backend.getTextureStore(),
                                                               wiring.getCommands(),
                                                               MovingRectangleDesktop.WIDTH,
                                                               MovingRectangleDesktop.HEIGHT);
            final InputState input = ScreenshotKeys.createInput();
            wiring.addInput(input);
            wiring.setLoopHook(new ScreenshotHook(input, new ScreenshotExample(resources, backend, platform)));
            ScreenshotKeys.attach(platform, wiring.getInbox(), input);
            return new Game(platform, wiring, square, input);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then exits the scene.
         */
        public void run()
        {
            wiring.start(square);
            wiring.close();
        }
    }

    /**
     * Saves a screenshot after the render that follows a press of the key.
     */
    private static final class ScreenshotHook implements LoopHook
    {
        /** The state of the keyboard. */
        private final InputState input;
        /** The screenshots. */
        private final ScreenshotExample shots;
        /** {@code true} from the press to the next render. */
        private boolean requested;

        /**
         * Creates the hook.
         *
         * @param input The state of the keyboard.
         * @param shots The screenshots.
         */
        ScreenshotHook(InputState input, ScreenshotExample shots)
        {
            this.input = input;
            this.shots = shots;
        }

        @Override
        public void afterStep()
        {
            requested |= input.wasPressed(SCREENSHOT);
        }

        @Override
        public void afterRender()
        {
            if (requested)
            {
                requested = false;
                shots.save();
            }
        }
    }
}
