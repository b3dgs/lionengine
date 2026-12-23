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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.examples.graphics.DesertRun;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.android.BitmapFactoryDecoder;
import com.b3dgs.lionengine.launcher.android.GameActivity;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.android.AssetProvider;
import com.b3dgs.lionengine.runtime.Scene;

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
 * the launch of {@code MovingRectangleAndroid}, by {@link GameActivity}, which leaves the scene in {@code onDestroy}:
 * the scene then releases the images.
 * </p>
 *
 * @since 11.0.0
 */
public final class DesertRunAndroid extends GameActivity
{
    /** Largest pixel count of an image decoded by the platform: 1024 by 1024. */
    public static final int MAX_PIXELS = 1024 * 1024;

    /**
     * Creates the activity.
     */
    public DesertRunAndroid()
    {
        super();
    }

    @Override
    protected LaunchOptions createOptions()
    {
        return LaunchOptions.of("LionEngine - desert", DesertRun.WIDTH, DesertRun.HEIGHT)
                            .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
                            .withLog(new Log(new AndroidLogSink()));
    }

    @Override
    public Scene create(GameContext context)
    {
        final Resources resources = new Resources(new AssetProvider(getAssets(), DesertRun.FOLDER));
        final ImageCache cache = new ImageCache(resources, context.getRenderer().getTextureStore());
        cache.setDecoder("jpg", new BitmapFactoryDecoder(MAX_PIXELS));
        return new DesertRun(cache, context.getWiring().getCommands());
    }
}
