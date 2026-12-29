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

import com.b3dgs.lionengine.Values;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.Water;
import com.b3dgs.lionengine.scenery.WaterDefinition;
import com.b3dgs.lionengine.scenery.WaterLoader;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The water at the foot of the map: what is under its level ripples and takes its color, with the crests over it. It
 * rises to a new level little by little.
 *
 * <p>
 * The water of the engine works on the lines of the frame, at no zoom: the line of the camera given to it at each
 * frame is the one that puts its surface on the line of the frame where the level of the rules is seen.
 * </p>
 */
final class WaterView implements AutoCloseable
{
    /** Frames of the crests of a landscape. */
    private static final int FRAMES = 4;
    /** Frames of the crests in a second. */
    private static final double RATE = 5.0;
    /** Line of the surface in the picture of the crests, in pixels. */
    private static final int CREST = 6;
    /** Meters the water rises in a second. */
    private static final double RISE = 0.5;

    /** What draws the fills. */
    private final Shapes shapes;
    /** The water of each landscape. */
    private final Water[] waters = new Water[Landscape.COUNT];
    /** The crests. */
    private final SpriteSheet crests;
    /** The landscape shown. */
    private int land;
    /** The level drawn, in meters. */
    private double level;
    /** Time of the stage, in seconds. */
    private double time;

    /**
     * Loads the water.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend.
     * @param crests The crests.
     */
    WaterView(Resources resources, TextureStore textures, SpriteSheet crests)
    {
        super();

        this.crests = crests;
        shapes = new Shapes(textures);
        final WaterLoader loader = new WaterLoader(resources);
        for (final Landscape landscape : Landscape.values())
        {
            final WaterDefinition definition = loader.load(Pictures.getKey("water/", landscape));
            waters[landscape.ordinal()] = new Water(definition, StageCamera.HEIGHT, shapes);
        }
    }

    /**
     * Shows the water of a landscape.
     *
     * @param landscape The landscape.
     */
    void start(Landscape landscape)
    {
        land = landscape.ordinal();
        level = Tuning.WATER_REST;
    }

    /**
     * Moves the water.
     *
     * @param target The level of the water, in meters.
     * @param stepSeconds The step, in seconds.
     */
    void update(double target, double stepSeconds)
    {
        time += stepSeconds;
        level = Values.approach(level, target, RISE * stepSeconds);
    }

    /**
     * Colors what is under the water and draws its crests.
     *
     * @param commands The render commands, on the whole frame, left so.
     * @param lens Where the world is seen.
     */
    void render(CommandBuffer commands, Lens lens)
    {
        final int line = (int) Math.round(lens.toFrameY(level));
        if (line < StageCamera.HEIGHT)
        {
            final Water water = waters[land];
            water.resolve(water.getDefinition().getLine() - line, time);
            water.render(commands, StageCamera.WIDTH);
            renderCrests(commands, lens, water.getWaterLine());
        }
    }

    /**
     * Draws the crests along the surface.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     * @param line The line of the surface in the frame.
     */
    private void renderCrests(CommandBuffer commands, Lens lens, int line)
    {
        lens.open(commands);
        final int cell = land * FRAMES + (int) (time * RATE) % FRAMES;
        final int width = crests.getCellWidth();
        final double y = line / lens.getZoom() - CREST;
        for (int x = -Math.floorMod(lens.getLeft(), width); x < lens.getWidth(); x += width)
        {
            crests.draw(commands, cell).position((float) x, (float) y).layer(StageLayers.CRESTS);
        }
        commands.resetViewport();
    }

    /**
     * Returns the level drawn, for the tests.
     *
     * @return The level, in meters.
     */
    double getLevel()
    {
        return level;
    }

    @Override
    public void close()
    {
        for (final Water water : waters)
        {
            water.close();
        }
        shapes.close();
    }
}
