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
import com.b3dgs.lionengine.examples.render.MovingRectangle;
import com.b3dgs.lionengine.launcher.android.GameActivity;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Shows {@link MovingRectangle} on an Android device, with the Android platform and the OpenGL ES 2.0 renderer
 * (REQ-FE-002, REQ-DOC-001, ADR-0114, ADR-0487).
 *
 * <p>
 * The scene is the one of the desktop example {@code MovingRectangleDesktop}, unchanged; only the launch differs: the
 * activity is a {@link GameActivity}, which creates the {@link AndroidPlatform} and its renderer, and runs the loop on
 * the GL thread. The logical frame of 320 by 240 pixels is scaled to the screen with {@code FIT}, black bars around it.
 * The back key stops the game and closes the activity; the scene is left in {@code onDestroy}, once the loop no longer
 * runs. The manifest declares the configuration changes, so that a rotation resizes the surface instead of recreating
 * the activity.
 * </p>
 *
 * @since 11.0.0
 */
public final class MovingRectangleAndroid extends GameActivity
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;

    /**
     * Creates the activity.
     */
    public MovingRectangleAndroid()
    {
        super();
    }

    @Override
    protected LaunchOptions createOptions()
    {
        return LaunchOptions.of("LionEngine - moving rectangle", WIDTH, HEIGHT)
                            .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
                            .withLog(new Log(new AndroidLogSink()));
    }

    @Override
    public Scene create(GameContext context)
    {
        return new MovingRectangle(context.getRenderer().getTextureStore(),
                                   context.getWiring().getCommands(),
                                   WIDTH,
                                   HEIGHT);
    }
}
