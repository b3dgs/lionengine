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
package com.b3dgs.lionengine.showcase.android;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.bog.app.Game;

/**
 * Bog and Bone on an Android device (ADR-0145, ADR-0272, ADR-0290): a tap selects an own unit and a tap elsewhere
 * gives the selection the order of a right click, a double tap selects a kind, a finger held then moved draws a box, a
 * finger moved drags the view, the minimap and the panel take taps, a press held on a command shows its tooltip; the
 * back key leaves a targeting, empties the selection, then opens the pause page; network play finds its games on the
 * local network. The source of the game is the one of the desktop launcher {@code BogAndBone}.
 *
 * @since 11.0.0
 */
public final class BogAndBoneAndroid extends ShowcaseActivity
{
    /** Asset folder of Bog and Bone. */
    public static final String BOG = "bog";

    /**
     * Creates the activity.
     */
    public BogAndBoneAndroid()
    {
        super(BOG, Game.WIDTH, Game.HEIGHT);
    }

    @Override
    protected Showcase create(Platform platform, RenderBackend renderer, Resources resources, Log log)
    {
        return Game.create(platform, renderer, resources, System::nanoTime, log);
    }
}
