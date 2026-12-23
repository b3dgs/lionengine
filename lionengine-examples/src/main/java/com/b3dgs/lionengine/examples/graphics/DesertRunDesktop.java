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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;

/**
 * Shows {@link DesertRun} in a desktop window: a JPEG backdrop and a PNG sprite sheet read from the files packaged with
 * the classes, with the AWT platform and renderer (REQ-SPRITE-009, REQ-RES-002, REQ-DOC-001, ADR-0105, ADR-0116).
 *
 * <p>
 * The images are packaged in the folder {@link DesertRun#FOLDER} next to the scene class; a class-path provider
 * serves each one under its key (ADR-0140). The image cache decodes the
 * JPEG with the ImageIO decoder of {@code graphics-imageio}, registered for {@code jpg} with a pixel limit of the game,
 * and the PNG with the built-in decoder ({@code DesertFiles}). The Android example {@code DesertRunAndroid} runs the
 * same scene with the asset provider and the {@code BitmapFactory} decoder instead. Close the window to stop the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class DesertRunDesktop
{
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    /**
     * Private constructor.
     */
    private DesertRunDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game: a platform with its renderer attached, the scene and the loop, ready to run.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static Game create(Log log)
    {
        final AwtPlatform platform = new AwtPlatform(DesertRun.WIDTH,
                                                     DesertRun.HEIGHT,
                                                     DisplayRequest.of(ScreenMode.WINDOWED),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        return Game.wire(platform, backend, log);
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
     * @param platform The desktop platform, with the renderer attached.
     * @param wiring The loop wiring, which runs the scene.
     * @param desert The scene of the desert.
     * @since 11.0.0
     */
    public record Game(AwtPlatform platform, GameWiring wiring, DesertRun desert)
    {
        // #region hello-wiring
        /**
         * Wires the game on a platform and its renderer: the wiring runs the loop, whose render callback clears the
         * command buffer, has the scene fill it and presents it each frame.
         *
         * @param platform The desktop platform.
         * @param backend The renderer attached to the platform.
         * @param log The log of the game.
         * @return The game.
         */
        private static Game wire(AwtPlatform platform, RenderBackend backend, Log log)
        {
            final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, log);
            final DesertRun desert = new DesertRun(DesertFiles.createCache(backend.getTextureStore()),
                                                   wiring.getCommands());
            return new Game(platform, wiring, desert);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then exits the scene, which releases its images.
         * The scene is left on the calling thread once the runtime thread has ended.
         */
        public void run()
        {
            wiring.start(desert);
            wiring.close();
        }
        // #endregion hello-wiring
    }
}
