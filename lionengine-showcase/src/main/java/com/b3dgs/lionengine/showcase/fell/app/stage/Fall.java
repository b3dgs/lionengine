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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.Precipitation;

/**
 * The rain, the snow or the dust at one depth of the stage: it fills what the camera shows at that depth, whatever its
 * place and its zoom, down to the ground.
 */
final class Fall
{
    /** Where the particle files are. */
    private static final String FOLDER = "stage/";
    /** End of their name. */
    private static final String FILE = ".json";

    /** The drops or the flakes. */
    private final ParticleEmitter emitter;
    /** What fills the view with them. */
    private final Precipitation precipitation;
    /** What it is. */
    private final Falling kind;
    /** Whether something falls. */
    private boolean falling;

    /**
     * Loads a fall.
     *
     * @param resources The resources of the game.
     * @param kind What it is.
     * @param sheet The pictures of its drops, flakes, grains or puffs.
     */
    Fall(Resources resources, Falling kind, SpriteSheet sheet)
    {
        super();

        this.kind = kind;
        final ResourceKey file = new ResourceKey(FOLDER + kind.getFile() + FILE);
        emitter = new ParticleEmitter(new ParticleLoader(resources).load(file),
                                      kind.getCapacity(),
                                      new RandomSource(kind.ordinal()),
                                      sheet);
        precipitation = new Precipitation(emitter);
    }

    /**
     * Clears the air.
     */
    void clear()
    {
        falling = false;
        emitter.clear();
        precipitation.clear();
    }

    /**
     * Advances the fall by a step, over what the projection shows at the end of the step.
     *
     * @param step The step, in seconds.
     * @param projection The projection.
     * @param strength The strength of the fall, in {@code [0, 1]}.
     * @param wind The wind, in meters per second, to the right.
     */
    void update(double step, Projection projection, double strength, double wind)
    {
        if (strength > 0.0 || emitter.getCount() > 0)
        {
            falling = true;
            final double depth = kind.getZ();
            final double left = projection.toWorldX(0.0, depth);
            final double low = getGround(projection, kind.getNearest());
            final double bottom = Math.min(low, projection.toWorldY(StageCamera.HEIGHT, depth));
            final double top = Math.min(kind.getCeiling(), projection.toWorldY(0.0, depth));
            emitter.setGround(low, getGround(projection, kind.getFarthest()));
            emitter.setWind(wind, 0.0);
            precipitation.setDensity(kind.getDensity() * strength);
            precipitation.update(step,
                                 left,
                                 bottom,
                                 projection.toWorldX(StageCamera.WIDTH, depth) - left,
                                 top - bottom);
        }
        else if (falling)
        {
            clear();
        }
    }

    /**
     * Returns the height of the ground of the moor in the plane of the fall: a drop falls in one plane, and lands where
     * the ground at another depth shows behind or before it.
     *
     * @param projection The projection.
     * @param z The depth of the ground, in meters.
     * @return The height, in meters.
     */
    private double getGround(Projection projection, double z)
    {
        final double depth = kind.getZ();
        return Double.compare(z, depth) == 0 ? 0.0 : projection.toWorldY(projection.toScreenY(0.0, z), depth);
    }

    /**
     * Returns the drops or the flakes.
     *
     * @return The emitter, for what landed and what is in flight.
     */
    ParticleEmitter getEmitter()
    {
        return emitter;
    }

    /**
     * Draws the fall.
     *
     * @param commands The render commands.
     * @param projection The projection of the frame.
     * @param layer Its layer.
     * @param tint The light on it.
     * @param alpha The position of the frame between the last two steps.
     */
    void render(CommandBuffer commands, Projection projection, int layer, int tint, double alpha)
    {
        if (falling)
        {
            emitter.setLayer(layer);
            emitter.setTint(tint);
            render(commands, projection, emitter, kind.getZ(), alpha);
        }
    }

    /**
     * Draws the particles of an emitter in a plane of the stage.
     *
     * @param commands The render commands.
     * @param projection The projection.
     * @param emitter The emitter, its layer and its tint set.
     * @param depth The depth of the plane, in meters.
     * @param alpha The position of the frame between the last two steps.
     */
    static void render(CommandBuffer commands,
                       Projection projection,
                       ParticleEmitter emitter,
                       double depth,
                       double alpha)
    {
        emitter.render(commands,
                       projection.getScale(depth) * projection.getPixelsPerUnit(),
                       projection.toScreenX(0.0, depth),
                       projection.toScreenY(0.0, depth),
                       alpha);
    }

    /**
     * Releases the emitter.
     */
    void release()
    {
        emitter.close();
    }
}
