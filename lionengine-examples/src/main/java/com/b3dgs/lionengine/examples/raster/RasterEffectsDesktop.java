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
package com.b3dgs.lionengine.examples.raster;

import java.util.Collections;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Shows the scene of {@link RasterEffectsExample} in a desktop window, with the AWT platform and renderer
 * (REQ-RASTER-001 to REQ-RASTER-004, REQ-DOC-001, ADR-0245, ADR-0249).
 *
 * <p>
 * A window of {@value RasterEffectsExample#WIDTH} by {@value RasterEffectsExample#HEIGHT} pixels scaled with
 * {@code FIT}, and a loop that steps the scene, then clears the command buffer, lets the scene fill it and presents
 * it. The scene plays by itself. Close the window to stop.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterEffectsDesktop
{
    /** Initial capacity of the command buffer: the chunks of the view, the hero and the heads-up display. */
    static final int COMMANDS = 16;

    /**
     * Private constructor.
     */
    private RasterEffectsDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game in a desktop window: the platform with its renderer attached, the scene and the loop, ready to
     * run.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static Game create(Log log)
    {
        final AwtPlatform platform = new AwtPlatform(RasterEffectsExample.WIDTH,
                                                     RasterEffectsExample.HEIGHT,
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
        create(new Log()).run();
    }

    /**
     * The scene in a desktop window, ready to run.
     *
     * @param platform The platform, with the renderer attached.
     * @param loop The game loop.
     * @param scene The scene.
     * @since 11.0.0
     */
    public record Game(Platform platform, GameLoop loop, RasterEffectsExample scene)
    {
        /**
         * Wires the game on a platform and its renderer: the image cache of the game and the scene on the texture store
         * of the renderer, and the loop.
         *
         * @param platform The platform, not started.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final Resources resources = RasterArt.createResources();
            final ImageCache cache = new ImageCache(resources, backend.getTextureStore());
            final RasterEffectsExample scene = new RasterEffectsExample(resources, cache, backend.getTextureStore());
            final CommandBuffer commands = new CommandBuffer(RasterEffectsExample.WIDTH,
                                                             RasterEffectsExample.HEIGHT,
                                                             COMMANDS);
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, step ->
            {
                scene.update();
            }, (alpha, delta) ->
            {
                commands.clear();
                scene.render(commands);
                backend.present(commands);
            });
            return new Game(platform, loop, scene);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then closes the scene, on the calling thread
         * once the runtime thread has ended.
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            close();
        }

        /**
         * Closes the scene, which releases its images, its index maps and its line palettes.
         */
        public void close()
        {
            scene.close();
        }
    }
}
