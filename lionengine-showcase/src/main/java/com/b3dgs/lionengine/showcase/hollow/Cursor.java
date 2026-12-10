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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The cursor of the game (REQ-PLATFORM-004, ADR-0313): where the platform offers the system cursor (the desktop
 * platforms, {@link SystemCursor}), the game hides it while its window has the input focus and draws its own at the
 * pointer, over everything, in the menu, in the hunt and over the inventory screen: the steel arrow of a gauntlet, and
 * a red sight over a living monster. When the window loses the focus, the system cursor shows again and the game draws
 * none. Without the capability (Android, a headless platform), or played by touch, no cursor is drawn.
 */
final class Cursor implements FocusListener
{
    /** The steel arrow. */
    static final int ARROW = 0;
    /** The sight, over a living monster. */
    static final int AIM = 1;
    /** Layer of the cursor, over everything. */
    static final int LAYER = 20;
    /** Horizontal hot spot of each shape, in pixels from the left. */
    private static final int[] HOT_X =
    {
        1, 7
    };
    /** Vertical hot spot of each shape, in pixels from the top. */
    private static final int[] HOT_Y =
    {
        1, 7
    };

    /** The platform. */
    private final Platform platform;
    /** The system cursor, {@code null} where the platform has none. */
    private final SystemCursor system;
    /** {@code true} while the window has the input focus. */
    private boolean focused = true;

    /**
     * Creates the cursor of a platform: hides the system cursor where the platform offers the capability, and follows
     * the focus of the window, taken as focused until the platform tells otherwise. Called on the runtime thread.
     *
     * @param platform The platform.
     * @return The cursor, which {@link #close()} stops following the focus.
     */
    static Cursor create(Platform platform)
    {
        final Cursor cursor = new Cursor(platform);
        if (cursor.system != null)
        {
            cursor.system.setVisible(false);
            platform.addFocusListener(cursor);
        }
        return cursor;
    }

    /**
     * Creates the cursor.
     *
     * @param platform The platform.
     */
    private Cursor(Platform platform)
    {
        this.platform = platform;
        system = platform.getCapability(SystemCursor.class);
    }

    /**
     * Tells whether the game draws its own cursor.
     *
     * @return {@code true} where the platform has a system cursor and the window has the input focus.
     */
    boolean isDrawn()
    {
        return system != null && focused;
    }

    /**
     * Draws the cursor at the pointer, when the game draws its own and the pointer is inside the frame.
     *
     * @param commands The render commands of the frame.
     * @param sheet The sheet of the cursor.
     * @param shape The shape: {@link #ARROW} or {@link #AIM}.
     * @param x The horizontal pointer position, in pixels of the frame.
     * @param y The vertical pointer position, in pixels of the frame, Y down.
     * @param inside {@code true} if the pointer is inside the frame.
     */
    void render(CommandBuffer commands, SpriteSheet sheet, int shape, double x, double y, boolean inside)
    {
        if (inside && isDrawn())
        {
            commands.add(sheet.getImage().getTexture(),
                         sheet.getCellX(shape),
                         sheet.getCellY(shape),
                         sheet.getCellWidth(),
                         sheet.getCellHeight())
                    .position((float) (Math.floor(x) - HOT_X[shape]), (float) (Math.floor(y) - HOT_Y[shape]))
                    .layer(LAYER);
        }
    }

    /**
     * Stops following the focus of the window.
     */
    void close()
    {
        if (system != null)
        {
            platform.removeFocusListener(this);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The system cursor is hidden while the window has the focus, shown otherwise.
     * </p>
     */
    @Override
    public void onFocusChanged(boolean gained)
    {
        focused = gained;
        if (system != null)
        {
            system.setVisible(!gained);
        }
    }
}
