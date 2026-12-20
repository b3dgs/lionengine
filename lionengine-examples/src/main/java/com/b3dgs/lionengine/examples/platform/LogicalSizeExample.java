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
package com.b3dgs.lionengine.examples.platform;

import java.util.Collections;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Switches the logical frame size between two scenes, without recreating the platform: a high resolution frame for a
 * menu drawn with its pictures one to one, a low resolution frame for the play, in the same window (REQ-DISPLAY-012,
 * ADR-0451).
 *
 * <p>
 * The platform is created with the frame of the play, in a window twice its size. When the menu starts, the game asks
 * for the frame of the menu and sizes its command buffer to the size the platform applied; when the play starts, it
 * goes back to the frame of the play. The window does not change, only the logical resolution under it, so the
 * scaling, the output filters, the captures and the pointer follow. A window too small for the menu frame refuses it:
 * the game keeps the frame of the play and draws the menu halved.
 * </p>
 *
 * @since 11.0.0
 */
public final class LogicalSizeExample
{
    /** Logical frame of the play and of the creation: low resolution. */
    public static final LogicalSize PLAY = new LogicalSize(320, 240);
    /** Logical frame of the menu: high resolution, twice the frame of the play. */
    public static final LogicalSize MENU = new LogicalSize(640, 480);

    /**
     * Private constructor.
     */
    private LogicalSizeExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the initial request of the game: a window of the menu frame size, so twice the frame of the play,
     * scaled by an integer factor.
     *
     * @return The request, given to the platform at its creation with the frame of the play.
     */
    public static DisplayRequest initialRequest()
    {
        return new DisplayRequest(ScreenMode.WINDOWED,
                                  null,
                                  new WindowSize(MENU.width(), MENU.height()),
                                  ScalingPolicy.INTEGER,
                                  Collections.emptyList());
    }

    /**
     * Switches to the frame of the menu, when the menu scene starts, between two frames.
     *
     * @param platform The started platform.
     * @param commands The command buffer of the scenes, sized to the frame applied.
     * @return The frame applied: {@link #MENU}, or the current frame when the window is too small for it.
     */
    public static LogicalSize enterMenu(Platform platform, CommandBuffer commands)
    {
        return switchTo(platform, commands, MENU);
    }

    /**
     * Switches to the frame of the play, when the play scene starts, between two frames.
     *
     * @param platform The started platform.
     * @param commands The command buffer of the scenes, sized to the frame applied.
     * @return The frame applied, {@link #PLAY}: never larger than the frame given at creation, so never refused.
     */
    public static LogicalSize enterPlay(Platform platform, CommandBuffer commands)
    {
        return switchTo(platform, commands, PLAY);
    }

    /**
     * Returns the scale the menu draws its high resolution pictures at in a frame.
     *
     * @param applied The frame applied when the menu started.
     * @return {@code 1.0} in the menu frame, {@code 0.5} in the frame of the play, when the menu frame was refused.
     */
    public static double getMenuScale(LogicalSize applied)
    {
        return applied.width() / (double) MENU.width();
    }

    /**
     * Asks for a logical frame and sizes the command buffer to the one applied.
     *
     * @param platform The started platform.
     * @param commands The command buffer of the scenes.
     * @param size The requested frame.
     * @return The frame applied.
     */
    private static LogicalSize switchTo(Platform platform, CommandBuffer commands, LogicalSize size)
    {
        final LogicalSize applied = platform.setLogicalSize(size);
        commands.resize(applied.width(), applied.height());
        return applied;
    }
}
