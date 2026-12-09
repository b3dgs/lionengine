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
package com.b3dgs.lionengine.examples.floor;

import java.util.Collections;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Shows the scene of {@link PerspectiveFloorExample} in a desktop window, with the AWT platform, renderer and keyboard
 * (REQ-FLOOR-001, REQ-FLOOR-003, REQ-DOC-001, ADR-0256, ADR-0289).
 *
 * <p>
 * A window of {@value PerspectiveFloorExample#WIDTH} by {@value PerspectiveFloorExample#HEIGHT} pixels scaled with
 * {@code FIT}, the font of the graphics examples, the image cache of {@link FloorArt}, the keys of {@link FloorKeys},
 * and a loop that advances the input state and steps the scene, then clears the command buffer, lets the scene fill
 * it and presents it. The scene scrolls by itself; close the window to stop.
 * </p>
 *
 * @since 11.0.0
 */
public final class PerspectiveFloorDesktop
{
    /** Initial capacity of the command buffer: the planes, the mountains and the glyphs of the text. */
    static final int COMMANDS = 192;

    /**
     * Private constructor.
     */
    private PerspectiveFloorDesktop()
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
        final AwtPlatform platform = new AwtPlatform(PerspectiveFloorExample.WIDTH,
                                                     PerspectiveFloorExample.HEIGHT,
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
     * @param input The state of the keyboard, advanced once per step.
     * @param font The font of the game, released by {@link #close()}.
     * @since 11.0.0
     */
    public record Game(Platform platform,
                       GameLoop loop,
                       PerspectiveFloorExample scene,
                       InputState input,
                       FloorFont font)
    {
        /**
         * Wires the game on a platform and its renderer: the font, the image cache and the scene on the texture store
         * of the renderer, the keyboard of the platform attached to the input state, and the loop.
         *
         * @param platform The platform, not started, with an AWT surface.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final TextureStore textures = backend.getTextureStore();
            final FloorFont font = FloorFont.load(textures);
            final PerspectiveFloorExample scene = new PerspectiveFloorExample(FloorArt.createCache(textures),
                                                                              font.font());
            final InputState input = new InputState(FloorKeys.createBindings());
            final CommandBuffer commands = new CommandBuffer(PerspectiveFloorExample.WIDTH,
                                                             PerspectiveFloorExample.HEIGHT,
                                                             COMMANDS);
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, step ->
            {
                input.advance();
                scene.update(input, step);
            }, (alpha, delta) ->
            {
                commands.clear();
                scene.render(commands, alpha);
                backend.present(commands);
            });
            new AwtInput(platform, loop.getInbox()).attach(input);
            return new Game(platform, loop, scene, input, font);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then closes the scene and releases the font,
         * on the calling thread once the runtime thread has ended.
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            close();
        }

        /**
         * Closes the scene, which releases its images, then releases the font.
         */
        public void close()
        {
            scene.close();
            font.release();
        }
    }
}
