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

import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.fell.app.audio.Sounds;
import com.b3dgs.lionengine.showcase.fell.app.figure.Figures;
import com.b3dgs.lionengine.showcase.fell.app.hud.Hud;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * The parts of the game that hold files, loaded together on the thread that creates the game and released together.
 *
 * @param assets The font and the fills.
 * @param stage The stage.
 * @param figures The soldiers.
 * @param hud The display.
 * @param sounds The sounds.
 */
record Parts(Assets assets, Stage stage, Figures figures, Hud hud, Sounds sounds)
{
    /**
     * Loads the files of every part.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend.
     * @return The parts.
     */
    static Parts create(Resources resources, TextureStore textures)
    {
        return new Parts(new Assets(resources, textures),
                         new Stage(resources, textures),
                         new Figures(resources, textures),
                         new Hud(resources, textures),
                         new Sounds(resources));
    }

    /**
     * Releases the files of every part.
     */
    void release()
    {
        sounds.release();
        hud.release();
        figures.release();
        stage.release();
        assets.release();
    }
}
