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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.showcase.ridge.app.hud.Hud;
import com.b3dgs.lionengine.showcase.ridge.app.stage.Stage;

/**
 * The layers of a frame, from the back to the front.
 */
final class Layers
{
    /** The display, over the layers of the stage. */
    static final int HUD = Stage.LAYERS;
    /** The veils under the menu and the pause. */
    static final int VEIL = HUD + Hud.LAYERS;
    /** The panel of the pause and the bars of the menu. */
    static final int PANEL = VEIL + 1;
    /** The texts, over everything. */
    static final int TEXT = PANEL + 1;

    /**
     * Private constructor.
     */
    private Layers()
    {
        throw new UnsupportedOperationException();
    }
}
