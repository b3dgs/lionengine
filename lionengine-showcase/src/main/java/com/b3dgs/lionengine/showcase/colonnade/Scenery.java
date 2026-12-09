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
package com.b3dgs.lionengine.showcase.colonnade;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * What lies behind the walk: the sky and the ground, which are infinitely far and never move, and two lines of
 * mountains drawn at their distance by parallax layers (REQ-DEPTH-003, ADR-0304).
 *
 * <p>
 * The horizon of a projection is the row of its vanishing point, whatever the height of the camera: the backdrop is
 * drawn once with its horizon there. A line of mountains stands on the ground at its distance, so its foot is on the
 * horizon for a camera on the floor and goes down by the height of the camera at the scale of that distance; it moves
 * sideways the same way when the walker does, the near line more than the far one.
 * </p>
 */
final class Scenery
{
    /** Distance of the far line of mountains, in meters. */
    static final double RIDGE_DEPTH = 600.0;
    /** Distance of the near line of mountains, in meters. */
    static final double HILLS_DEPTH = 250.0;
    /** Render layer of the sky and of the ground. */
    static final int BACKDROP_LAYER = 0;
    /** Render layer of the far line of mountains. */
    static final int RIDGE_LAYER = 1;
    /** Render layer of the near line of mountains. */
    static final int HILLS_LAYER = 2;

    /** The sky and the ground. */
    private final Sprite backdrop;
    /** The far line of mountains. */
    private final ParallaxLayer ridge;
    /** The near line of mountains. */
    private final ParallaxLayer hills;

    /**
     * Creates the scenery.
     *
     * @param art The images of the demo.
     * @param projection The projection of the demo, for the row of its horizon.
     */
    Scenery(Art art, Projection projection)
    {
        super();

        backdrop = new Sprite(art.get(Art.BACKDROP));
        backdrop.setPivot(0.0, 0.0);
        backdrop.setLayer(BACKDROP_LAYER);
        ridge = mountains(art.get(Art.RIDGE), projection, RIDGE_DEPTH, RIDGE_LAYER);
        hills = mountains(art.get(Art.HILLS), projection, HILLS_DEPTH, HILLS_LAYER);
    }

    /**
     * Creates a line of mountains standing on the ground at its distance.
     *
     * @param image The image, repeated side by side.
     * @param projection The projection.
     * @param depth The distance, in meters.
     * @param layer The render layer.
     * @return The parallax layer.
     */
    private static ParallaxLayer mountains(Image image, Projection projection, double depth, int layer)
    {
        final ParallaxLayer mountains = new ParallaxLayer(image);
        mountains.setOffset(0.0, projection.getVanishingY() - image.getHeight());
        mountains.setDepth(depth);
        mountains.setLayer(layer);
        return mountains;
    }

    /**
     * Draws the scenery for the camera of a projection.
     *
     * @param commands The render commands of the frame.
     * @param projection The projection, its camera set for the frame.
     */
    void render(CommandBuffer commands, Projection projection)
    {
        backdrop.render(commands);
        ridge.render(commands, projection);
        hills.render(commands, projection);
    }
}
