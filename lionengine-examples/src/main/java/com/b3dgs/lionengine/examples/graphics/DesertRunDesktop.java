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

import java.util.Collections;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Shows {@link DesertRun} in a desktop window: a JPEG backdrop and a PNG sprite sheet read from the files packaged with
 * the classes, with the AWT platform and renderer (REQ-SPRITE-009, REQ-RES-002, REQ-DOC-001, ADR-0105, ADR-0116).
 *
 * <p>
 * The images are packaged in the folder {@link DesertRun#FOLDER} next to the scene class; a stream provider serves
 * each one under its key, until the engine reads packaged files by itself ({@code OQ-181}). The image cache decodes the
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
                                                     new DisplayRequest(ScreenMode.WINDOWED,
                                                                        null,
                                                                        null,
                                                                        ScalingPolicy.FIT,
                                                                        Collections.emptyList()),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        return Game.wire(platform, backend, log);
    }

    /**
     * Opens the window and runs the game until the window is closed. A Java 25 launch entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        create(new Log()).run();
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The desktop platform, with the renderer attached.
     * @param loop The game loop.
     * @param scenes The scenes, the desert being active once the loop has started.
     * @param desert The scene of the desert.
     * @since 11.0.0
     */
    public record Game(AwtPlatform platform, GameLoop loop, SceneManager scenes, DesertRun desert)
    {
        /**
         * Wires the game on a platform and its renderer: the scene draws into a command buffer that the render
         * callback clears, fills and presents each frame.
         *
         * @param platform The desktop platform.
         * @param backend The renderer attached to the platform.
         * @param log The log of the game.
         * @return The game.
         */
        private static Game wire(AwtPlatform platform, RenderBackend backend, Log log)
        {
            final CommandBuffer commands = new CommandBuffer(DesertRun.WIDTH, DesertRun.HEIGHT, COMMANDS);
            final DesertRun desert = new DesertRun(DesertFiles.createCache(backend.getTextureStore()), commands);
            final SceneManager scenes = new SceneManager();
            scenes.switchTo(desert);
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, log, scenes, (alpha, delta) ->
            {
                commands.clear();
                scenes.render(alpha, delta);
                backend.present(commands);
            });
            return new Game(platform, loop, scenes, desert);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then exits the scene, which releases its images.
         * The scene is cleared on the calling thread once the runtime thread has ended.
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            scenes.clear();
        }
    }
}
