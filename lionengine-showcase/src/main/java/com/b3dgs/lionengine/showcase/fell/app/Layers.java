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
package com.b3dgs.lionengine.showcase.fell.app;

import com.b3dgs.lionengine.showcase.fell.app.figure.Figures;
import com.b3dgs.lionengine.showcase.fell.app.hud.Hud;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * The layers of a frame, from the back to the front: each part of the game draws on the layers it asks for.
 */
final class Layers
{
    /** What is behind the soldiers. */
    static final int BACK = 0;
    /** The soldiers. */
    static final int FIGURES = BACK + Stage.BACK_LAYERS;
    /** What is nearer than the soldiers. */
    static final int FRONT = FIGURES + Figures.LAYERS;
    /** The display. */
    static final int HUD = FRONT + Stage.FRONT_LAYERS;
    /** The veils under the menu and the pause. */
    static final int VEIL = HUD + Hud.LAYERS;
    /** The virtual buttons, the fills of the menu, its bars and the soldier it arms. */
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
