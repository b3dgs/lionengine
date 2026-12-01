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
package com.b3dgs.lionengine.examples.android;

import java.util.Collections;

import android.app.Activity;
import android.os.Bundle;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.examples.render.MovingRectangle;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Shows {@link MovingRectangle} on an Android device, with the Android platform and the OpenGL ES 2.0 renderer
 * (REQ-FE-002, REQ-DOC-001, ADR-0114).
 *
 * <p>
 * The scene is the one of the desktop example {@code MovingRectangleDesktop}, unchanged; only the wiring differs: the
 * activity creates the {@link AndroidPlatform} in {@code onCreate}, attaches a {@link GlRenderBackend}, wires the
 * scene and the loop as on the desktop, and starts the platform, which returns at once and runs the loop on its GL
 * thread. The logical frame of 320 by 240 pixels is scaled to the screen with {@code FIT}, black bars around it. The
 * back key stops the game and closes the activity; the scene is cleared in {@code onDestroy}, once the loop no longer
 * runs. The manifest declares the configuration changes, so that a rotation resizes the surface instead of recreating
 * the activity.
 * </p>
 *
 * @since 11.0.0
 */
public final class MovingRectangleAndroid extends Activity
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;

    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    /** The scenes, the square being active once the loop has started. */
    private SceneManager scenes;

    /**
     * Creates the activity.
     */
    public MovingRectangleAndroid()
    {
        super();
    }

    /**
     * Creates the platform, its renderer, the scene and the loop, and starts the game.
     *
     * @param state The saved state, unused: the game starts again.
     */
    @Override
    protected void onCreate(Bundle state)
    {
        super.onCreate(state);
        final Log log = new Log(new AndroidLogSink());
        final AndroidPlatform platform = new AndroidPlatform(this,
                                                             WIDTH,
                                                             HEIGHT,
                                                             new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                                                null,
                                                                                null,
                                                                                ScalingPolicy.FIT,
                                                                                Collections.emptyList()),
                                                             log.getSink());
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources());
        platform.attach(backend);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, COMMANDS);
        final SceneManager manager = new SceneManager();
        manager.switchTo(new MovingRectangle(backend.getTextureStore(), commands, WIDTH, HEIGHT));
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, log, manager, (alpha, delta) ->
        {
            commands.clear();
            manager.render(alpha, delta);
            backend.present(commands);
        });
        scenes = manager;
        platform.start(loop, loop.getInbox());
    }

    /**
     * Exits the scene once the activity finishes, which releases its texture; the platform stopped the loop before.
     */
    @Override
    protected void onDestroy()
    {
        super.onDestroy();
        if (isFinishing())
        {
            scenes.clear();
        }
    }
}
