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
import com.b3dgs.lionengine.examples.input.TouchTargets;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.android.AndroidInput;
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
 * Shows {@link TouchTargets} on an Android device, played by touch, with a keyboard or with a gamepad (REQ-IN-002,
 * REQ-IN-004, REQ-IN-005, REQ-DOC-001, ADR-0121).
 *
 * <p>
 * The scene is the one of the desktop example {@code TouchTargetsDesktop}, unchanged; only the input adapter differs:
 * an {@link AndroidInput} created with the platform in {@code onCreate}, before the start, its keys and touches and its
 * first gamepad slot attached to the input state of the scene. A tap hits at the finger, where the cursor jumps; each
 * finger on the screen shows as a marker; a keyboard or a gamepad moves the cursor and hits at it. The back key is not
 * bound by the scene, so it closes the game. The rest is the wiring of {@code MovingRectangleAndroid}: the platform
 * created in {@code onCreate}, the renderer attached, the loop started on the GL thread, the scene cleared in
 * {@code onDestroy}, which releases its textures.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchTargetsAndroid extends Activity
{
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 64;

    /** The scenes, the targets being active once the loop has started. */
    private SceneManager scenes;

    /**
     * Creates the activity.
     */
    public TouchTargetsAndroid()
    {
        super();
    }

    /**
     * Creates the platform, its renderer, the input, the scene and the loop, and starts the game.
     *
     * @param state The saved state, unused: the game starts again.
     */
    @Override
    protected void onCreate(Bundle state)
    {
        super.onCreate(state);
        final Log log = new Log(new AndroidLogSink());
        final AndroidPlatform platform = new AndroidPlatform(this,
                                                             TouchTargets.WIDTH,
                                                             TouchTargets.HEIGHT,
                                                             new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                                                null,
                                                                                null,
                                                                                ScalingPolicy.FIT,
                                                                                Collections.emptyList()),
                                                             log.getSink());
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources());
        platform.attach(backend);
        final InputState input = new InputState(TouchTargets.bindings());
        final CommandBuffer commands = new CommandBuffer(TouchTargets.WIDTH, TouchTargets.HEIGHT, COMMANDS);
        final SceneManager manager = new SceneManager();
        manager.switchTo(new TouchTargets(input, backend.getTextureStore(), commands));
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, log, manager, (alpha, delta) ->
        {
            commands.clear();
            manager.render(alpha, delta);
            backend.present(commands);
        });
        final AndroidInput devices = new AndroidInput(platform, loop.getInbox());
        devices.attach(input);
        devices.getGamepad(0).attach(input);
        scenes = manager;
        platform.start(loop, loop.getInbox());
    }

    /**
     * Exits the scene once the activity finishes, which releases its textures; the platform stopped the loop before.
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
