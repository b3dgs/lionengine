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
package com.b3dgs.lionengine.editor.swing.checkpoint;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import com.b3dgs.lionengine.editor.swing.GameToolContext;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * Shows the start of a level when its tab opens, whichever tool of the game is the first shown. Swing event thread
 * only.
 * 
 * @since 11.0.0
 */
public final class StartView
{
    /** The tabs already shown. */
    private static final Set<GameToolContext> SHOWN = Collections.newSetFromMap(new WeakHashMap<>());

    /**
     * Private constructor.
     */
    private StartView()
    {
        super();
    }

    /**
     * Show the start of the level, the first time for its tab.
     * 
     * @param context The tab.
     * @since 11.0.0
     */
    public static void show(GameToolContext context)
    {
        final Level level = context.getLevel();
        if (level != null && SHOWN.add(context))
        {
            for (final LevelLayer layer : level.layers())
            {
                if (layer instanceof final ObjectLayer objects && !objects.entries().isEmpty())
                {
                    context.center(objects.entries().get(0).x(), objects.entries().get(0).y());
                }
            }
        }
    }
}
