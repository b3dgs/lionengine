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

import java.util.List;

import android.app.Activity;
import android.os.Bundle;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.examples.render.MovingRectangle;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Shows {@link MovingRectangle} on an Android device in full screen at the fastest refresh rate of the screen, through
 * the {@code HQ2X} scaling filter and the CRT post filter on the GPU (REQ-DISPLAY-001 to REQ-DISPLAY-008,
 * REQ-FILTER-001, REQ-DOC-001, ADR-0144).
 *
 * <p>
 * The scene and the wiring are those of {@code MovingRectangleAndroid}; the activity then picks, among the display
 * modes of the device ({@code getDisplayModes()}), the fastest one of the current screen size, and requests it in
 * {@code FULL_SCREEN} with the filters {@code HQ2X} (drawn by its stand-in {@code Scale2x}) then CRT. The request is
 * applied at the first frame; the device may keep another mode (battery saver, heat): each effective result is logged
 * by a display listener, with the mode in effect and the reason when it differs from the request.
 * </p>
 *
 * @since 11.0.0
 */
public final class DisplayModesAndroid extends Activity
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;

    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    /**
     * Returns the fastest listed mode of the size of a mode.
     *
     * @param modes The listed modes.
     * @param current The mode in effect.
     * @return The listed mode of the same size with the highest refresh rate, the mode in effect if none is faster.
     */
    static DisplayMode fastest(List<DisplayMode> modes, DisplayMode current)
    {
        DisplayMode fastest = current;
        for (int i = 0; i < modes.size(); i++)
        {
            final DisplayMode mode = modes.get(i);
            final boolean sameSize = mode.width() == current.width() && mode.height() == current.height();
            if (sameSize && mode.refreshRate() > fastest.refreshRate())
            {
                fastest = mode;
            }
        }
        return fastest;
    }

    /** The scenes, the square being active once the loop has started. */
    private SceneManager scenes;

    /**
     * Creates the activity.
     */
    public DisplayModesAndroid()
    {
        super();
    }

    /**
     * Creates the platform, its renderer, the scene and the loop, requests the fastest mode in full screen with the
     * filters, and starts the game.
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
                                                                                List.of()),
                                                             log.getSink());
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources());
        platform.attach(backend);
        final DisplayMode current = platform.getEffectiveResult().effective().displayMode();
        platform.apply(new DisplayRequest(ScreenMode.FULL_SCREEN,
                                          fastest(platform.getDisplayModes(), current),
                                          null,
                                          ScalingPolicy.FIT,
                                          List.of(OutputFilter.HQ2X, OutputFilter.CRT)));
        platform.addDisplayListener(result -> report(log, result));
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
     * Logs an effective result, on the runtime thread.
     *
     * @param log The log.
     * @param result The effective result.
     */
    private static void report(Log log, EffectiveResult result)
    {
        final DisplayRequest effective = result.effective();
        log.log(LogLevel.INFO, "Display: " + effective.screenMode() + ' ' + effective.displayMode() + ' '
                               + effective.filters() + (result.degraded() ? " (" + result.reason() + ')' : ""));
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
