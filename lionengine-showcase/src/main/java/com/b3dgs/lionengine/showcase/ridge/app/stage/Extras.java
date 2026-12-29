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

import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;

/**
 * What the stage shows for a moment over the match, loaded together.
 *
 * @param particles The particles.
 * @param glows The lights.
 * @param numbers The numbers over the carts.
 * @param preview The dots of the aim.
 * @param minimap The whole ridge in a corner.
 * @param reactions What each event shows.
 */
record Extras(Particles particles, Glows glows, Numbers numbers, Preview preview, Minimap minimap, Reactions reactions)
{
    /**
     * Loads what shows for a moment.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend.
     * @param data The data of the rules.
     * @param pictures The pictures of what plays.
     * @param camera The camera, shaken by the blasts.
     * @return The extras.
     */
    static Extras create(Resources resources,
                         TextureStore textures,
                         RidgeData data,
                         Pictures pictures,
                         StageCamera camera)
    {
        final Particles particles = new Particles(resources, pictures.getSheets(), pictures.getBits(), textures);
        final Glows glows = new Glows(pictures.getGlow(), data.getCrops().get(Crop.CHESTNUT));
        final Numbers numbers = new Numbers();
        return new Extras(particles,
                          glows,
                          numbers,
                          new Preview(pictures.getMarks()),
                          new Minimap(data, textures, pictures.getFrame(), pictures.getWhite()),
                          new Reactions(particles, glows, numbers, camera));
    }

    /**
     * Shows a match that starts.
     *
     * @param match The match.
     */
    void start(Match match)
    {
        particles.start(match);
        glows.start();
        numbers.start();
        preview.start();
        minimap.start(match.getLandscape());
    }

    /**
     * Moves everything after a step of the match.
     *
     * @param match The match.
     * @param stepSeconds The step, in seconds.
     */
    void update(Match match, double stepSeconds)
    {
        particles.update(stepSeconds);
        glows.update(stepSeconds);
        numbers.update(stepSeconds);
        preview.update(match, stepSeconds);
        minimap.update(stepSeconds);
    }

    /**
     * Releases the particles and the small maps.
     */
    void release()
    {
        minimap.close();
        particles.close();
    }
}
