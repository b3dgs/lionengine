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
import com.b3dgs.lionengine.examples.graphics.DesertRun;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.android.BitmapFactoryDecoder;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.android.AssetProvider;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Shows {@link DesertRun} on an Android device: a JPEG backdrop and a PNG sprite sheet read from the assets of the
 * application, with the Android platform and the OpenGL ES 2.0 renderer (REQ-RES-002, REQ-SPRITE-009, REQ-DOC-001,
 * ADR-0116).
 *
 * <p>
 * The scene is the one of the desktop example {@code DesertRunDesktop}, unchanged, and so are its images: the task
 * {@code sharedAssets} of the build copies them into the assets of the application, under the folder
 * {@link DesertRun#FOLDER}. Only the wiring differs: an {@link AssetProvider} rooted at that folder serves the images
 * under the same keys as the desktop files, and the image cache decodes the JPEG with the {@link BitmapFactoryDecoder}
 * registered for {@code jpg}, with the pixel limit of the game, the PNG sheet with the built-in decoder. The rest is
 * the wiring of {@code MovingRectangleAndroid}: the platform created in {@code onCreate}, the renderer attached, the
 * loop started on the GL thread, the scene cleared in {@code onDestroy}, which releases the images.
 * </p>
 *
 * @since 11.0.0
 */
public final class DesertRunAndroid extends Activity
{
    /** Largest pixel count of an image decoded by the platform: 1024 by 1024. */
    public static final int MAX_PIXELS = 1024 * 1024;

    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    /** The scenes, the desert being active once the loop has started. */
    private SceneManager scenes;

    /**
     * Creates the activity.
     */
    public DesertRunAndroid()
    {
        super();
    }

    /**
     * Creates the platform, its renderer, the image cache over the assets, the scene and the loop, and starts the
     * game.
     *
     * @param state The saved state, unused: the game starts again.
     */
    @Override
    protected void onCreate(Bundle state)
    {
        super.onCreate(state);
        final Log log = new Log(new AndroidLogSink());
        final AndroidPlatform platform = new AndroidPlatform(this,
                                                             DesertRun.WIDTH,
                                                             DesertRun.HEIGHT,
                                                             new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                                                null,
                                                                                null,
                                                                                ScalingPolicy.FIT,
                                                                                Collections.emptyList()),
                                                             log.getSink());
        final Resources resources = new Resources(new AssetProvider(getAssets(), DesertRun.FOLDER));
        final GlRenderBackend backend = new GlRenderBackend(platform, resources);
        platform.attach(backend);
        final ImageCache cache = new ImageCache(resources, backend.getTextureStore());
        cache.setDecoder("jpg", new BitmapFactoryDecoder(MAX_PIXELS));
        final CommandBuffer commands = new CommandBuffer(DesertRun.WIDTH, DesertRun.HEIGHT, COMMANDS);
        final SceneManager manager = new SceneManager();
        manager.switchTo(new DesertRun(cache, commands));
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
     * Exits the scene once the activity finishes, which releases its images; the platform stopped the loop before.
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
