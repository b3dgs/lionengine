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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Shows the scene of {@link RasterEffectsExample} in a desktop window, with the AWT platform and renderer
 * (REQ-RASTER-001 to REQ-RASTER-004, REQ-DOC-001, ADR-0245, ADR-0249).
 *
 * <p>
 * A window of {@value RasterEffectsExample#WIDTH} by {@value RasterEffectsExample#HEIGHT} pixels scaled with {@code
 * FIT}, and the loop wiring that steps the scene, then clears the command buffer, lets the scene fill it and presents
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
        create(new Log()).run();
    }

    /**
     * The scene in a desktop window, ready to run.
     *
     * @param platform The platform, with the renderer attached.
     * @param wiring The loop wiring, which runs the scene.
     * @param scene The scene.
     * @since 11.0.0
     */
    public record Game(Platform platform, GameWiring wiring, RasterEffectsExample scene)
    {
        /**
         * Wires the game on a platform and its renderer: the image cache of the game and the scene on the texture store
         * of the renderer, and the loop wiring.
         *
         * @param platform The platform, not started.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, LoopConfig.DEFAULT, clock, log);
            final Resources resources = RasterArt.createResources();
            final ImageCache cache = new ImageCache(resources, backend.getTextureStore());
            final RasterEffectsExample scene = new RasterEffectsExample(resources, cache, backend.getTextureStore());
            return new Game(platform, wiring, scene);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then closes the scene, on the calling thread
         * once the runtime thread has ended.
         */
        public void run()
        {
            wiring.start(new RasterScene(scene, wiring.getCommands()));
            close();
        }

        /**
         * Leaves the wiring and closes the scene, which releases its images, its index maps and its line palettes.
         */
        public void close()
        {
            wiring.close();
            scene.close();
        }
    }
}
