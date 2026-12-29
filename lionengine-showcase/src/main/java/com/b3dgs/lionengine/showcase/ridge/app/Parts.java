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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.showcase.ridge.app.audio.Sounds;
import com.b3dgs.lionengine.showcase.ridge.app.hud.Hud;
import com.b3dgs.lionengine.showcase.ridge.app.stage.Stage;

/**
 * The parts of the game that hold files, loaded together on the thread that creates the game. One match at a time is
 * played over the data: the one behind the menu or the one of the players.
 *
 * @param assets The font and the fills.
 * @param group The sheets of the data.
 * @param data The maps and the catalog of the crops.
 * @param stage The stage.
 * @param hud The display.
 * @param sounds The sounds.
 */
record Parts(Assets assets, SheetGroup group, RidgeData data, Stage stage, Hud hud, Sounds sounds)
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
        final Assets assets = new Assets(resources, textures);
        final ImageCache cache = assets.getCache();
        final SheetGroup group = new SheetGroup(cache);
        final RidgeData data = new RidgeData(resources, group);
        return new Parts(assets,
                         group,
                         data,
                         new Stage(resources, cache, textures, data),
                         new Hud(resources, cache, Crop.COUNT),
                         new Sounds(resources));
    }

    /**
     * Releases the files of every part.
     */
    void release()
    {
        sounds.release();
        hud.release();
        stage.release();
        data.close();
        group.release();
        assets.release();
    }
}
