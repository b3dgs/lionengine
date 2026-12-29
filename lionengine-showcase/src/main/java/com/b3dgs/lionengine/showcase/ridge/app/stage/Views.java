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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;

/**
 * What draws each part of the stage, loaded together.
 *
 * @param pictures The pictures of what plays.
 * @param scenery What stands behind the battle.
 * @param ground The ground.
 * @param carts The carts.
 * @param flight What crosses the air.
 * @param water The water.
 * @param marks The marks.
 */
record Views(Pictures pictures, Scenery scenery, GroundView ground, CartsView carts, FlightView flight, WaterView water,
             MarksView marks)
{
    /**
     * Loads the pictures and prepares the ground of every landscape.
     *
     * @param resources The resources of the game.
     * @param cache The cache of the images.
     * @param textures The texture store of the render backend.
     * @param data The data of the rules, which own the maps.
     * @return The views.
     */
    static Views create(Resources resources, ImageCache cache, TextureStore textures, RidgeData data)
    {
        final Pictures pictures = new Pictures(resources, cache);
        return new Views(pictures,
                         new Scenery(resources, cache),
                         new GroundView(data, textures),
                         new CartsView(pictures),
                         new FlightView(pictures),
                         new WaterView(resources, textures, pictures.getWater()),
                         new MarksView(pictures));
    }

    /**
     * Releases the pictures.
     */
    void release()
    {
        water.close();
        scenery.close();
        pictures.close();
    }
}
