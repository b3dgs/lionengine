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
import com.b3dgs.lionengine.examples.input.TouchTargets;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.android.AndroidInput;
import com.b3dgs.lionengine.launcher.android.GameActivity;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Shows {@link TouchTargets} on an Android device, played by touch, with a keyboard or with a gamepad (REQ-IN-002,
 * REQ-IN-004, REQ-IN-005, REQ-DOC-001, ADR-0122).
 *
 * <p>
 * The scene is the one of the desktop example {@code TouchTargetsDesktop}, unchanged; only the input adapter differs:
 * the {@link AndroidInput} of {@link GameActivity}, its keys and touches and its
 * first gamepad slot attached to the input state of the scene. A tap hits at the finger, where the cursor jumps; each
 * finger on the screen shows as a marker; a keyboard or a gamepad moves the cursor and hits at it. The back key is not
 * bound by the scene, so it closes the game. The rest is the launch of {@code MovingRectangleAndroid}.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchTargetsAndroid extends GameActivity
{
    /**
     * Creates the activity.
     */
    public TouchTargetsAndroid()
    {
        super();
    }

    @Override
    protected LaunchOptions createOptions()
    {
        return LaunchOptions.of("LionEngine - touch targets", TouchTargets.WIDTH, TouchTargets.HEIGHT)
                            .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
                            .withLog(new Log(new AndroidLogSink()));
    }

    @Override
    public Scene create(GameContext context)
    {
        final InputState input = new InputState(TouchTargets.bindings());
        // The scene advances its input state itself, so the wiring does not get it (GameContext.addInput would).
        context.getDevice().attach(input);
        context.getGamepads().getGamepad(0).attach(input);
        return new TouchTargets(input, context.getRenderer().getTextureStore(), context.getWiring().getCommands());
    }
}
