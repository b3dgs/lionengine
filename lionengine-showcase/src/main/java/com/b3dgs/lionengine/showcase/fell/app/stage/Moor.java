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

import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.DepthLayer;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * What stands on the moor, in the colors of the hour: the standing stones, the dead tree, the camp of each army with
 * its banner in the wind, and, nearer than the soldiers, the rocks, the grass and the great tree; with the shadows,
 * long and away from the light when it is low.
 *
 * <p>
 * The near things fade while the camera comes close to a blow: they would hide it.
 * </p>
 */
final class Moor
{
    /** The things behind the soldiers, and their places. */
    private static final Place[] BACK =
    {
        new Place(Prop.STONE_LOW, -5.4, 15.0),
        new Place(Prop.STONE_TALL, -3.7, 14.0),
        new Place(Prop.STONE_BENT, 3.1, 14.0),
        new Place(Prop.STONE_TALL, 4.8, 14.6),
        new Place(Prop.STONE_LOW, 6.5, 15.4),
        new Place(Prop.DEAD_TREE, 5.6, 8.0),
        new Place(Prop.STONE_RING, -4.8, 7.4),
        new Place(Prop.PALISADE, -11.2, 7.0),
        new Place(Prop.PALISADE, 11.2, 7.0),
        new Place(Prop.TENT_CRIMSON, -8.3, 6.0),
        new Place(Prop.TENT_AZURE, 8.3, 6.0),
        new Place(Prop.ROCKS, -7.7, 4.4),
        new Place(Prop.ROCKS, 9.6, 4.0),
        new Place(Prop.TUFT_LOW, -2.2, 9.5),
        new Place(Prop.TUFT, -3.1, 8.6),
        new Place(Prop.TUFT_LOW, 0.4, 11.0),
        new Place(Prop.TUFT_LOW, 2.1, 8.4),
        new Place(Prop.TUFT, 3.7, 6.8),
        new Place(Prop.TUFT_LOW, 3.2, 6.4),
        new Place(Prop.TUFT, -2.9, 4.6),
        new Place(Prop.TUFT_LOW, -3.4, 4.2),
        new Place(Prop.TUFT, 4.7, 3.4),
        new Place(Prop.TUFT, -5.8, 5.2),
        new Place(Prop.TUFT_LOW, 6.9, 4.8),
        new Place(Prop.TUFT, 7.4, 5.4),
        new Place(Prop.TUFT_LOW, 0.9, 5.2),
        new Place(Prop.SPEARS_CRIMSON, -6.6, 3.2),
        new Place(Prop.SPEARS_AZURE, 6.6, 3.2),
        new Place(Prop.TORCH, -Torches.PLACE, Torches.DEPTH),
        new Place(Prop.TORCH, Torches.PLACE, Torches.DEPTH)
    };
    /** The things nearer than the soldiers, and their places: the last ones come into the frame when it opens. */
    private static final Place[] FRONT =
    {
        new Place(Prop.NEAR_ROCK, 6.9, -3.4),
        new Place(Prop.NEAR_GRASS, 3.75, -2.5),
        new Place(Prop.NEAR_TUFT, 2.75, -2.5),
        new Place(Prop.NEAR_WHEEL, -7.3, -3.6),
        new Place(Prop.NEAR_TUFT, -3.3, -2.5),
        new Place(Prop.NEAR_SHIELD, -2.9, -3.6),
        new Place(Prop.NEAR_ROCK, -6.1, -2.5),
        new Place(Prop.NEAR_GRASS, 6.4, -2.5),
        new Place(Prop.NEAR_TREE, -6.55, -3.0),
        new Place(Prop.NEAR_ROCKS, -6.3, -5.2),
        new Place(Prop.NEAR_ROCK, -3.2, -5.0),
        new Place(Prop.NEAR_TUFT, -1.3, -4.9),
        new Place(Prop.NEAR_GRASS, 2.4, -4.8),
        new Place(Prop.NEAR_ROCK, 3.7, -5.0),
        new Place(Prop.NEAR_GRASS, -3.6, -7.6),
        new Place(Prop.NEAR_ROCK, 2.7, -8.2),
        new Place(Prop.NEAR_TUFT, 0.2, -8.4),
        new Place(Prop.NEAR_TUFT, 5.6, -7.3),
        new Place(Prop.NEAR_GRASS, 6.6, -8.6),
        new Place(Prop.NEAR_ROCK, -7.0, -8.3)
    };
    /** The banners. */
    private static final String[] BANNERS =
    {
        "banner-crimson", "banner-azure"
    };
    /** Place of the banner of the right, in meters; the other one is on the other side. */
    private static final double BANNER_X = 5.25;
    /** Depth of the banners, in meters. */
    private static final double BANNER_Z = 2.5;
    /** Distance the banners are drawn for, in meters. */
    private static final double BANNER_DISTANCE = 12.5;
    /** Frames of a banner in a second. */
    private static final double BANNER_RATE = 9.0;
    /** Frames between the two banners, which do not wave together. */
    private static final int BANNER_SHIFT = 3;
    /** Width of the picture of a shadow, in pixels. */
    private static final double SHADOW_WIDTH = 96.0;
    /** Largest width of a thing that counts for its shadow, in pixels. */
    private static final double SHADOW_LIMIT = 110.0;
    /** Width of a shadow for that of its thing. */
    private static final double SHADOW_PART = 0.8;
    /** Thickness of a shadow, for that of its picture. */
    private static final double SHADOW_FLAT = 0.9;
    /** Length of the shadows of the hours: above {@code 0} to the right, for a light on the left. */
    private static final double[] SHADOWS =
    {
        2.6, 1.1, -2.6, -1.5
    };
    /** Part of the shadows a whole cover takes. */
    private static final double SHADE = 0.65;
    /** Depth behind the fight things start to fade from in a haze, in meters. */
    private static final double HAZE_FROM = 2.6;
    /** Depth they are the faintest at, in meters. */
    private static final double HAZE_TO = 15.0;
    /** Part of the farthest things a fog hides. */
    private static final double FOG_HIDES = 0.82;
    /** Part of them a dust hides. */
    private static final double DUST_HIDES = 0.5;
    /** Zoom the near things start to fade at. */
    private static final double FADE_ZOOM = 1.04;
    /** Zoom added until they are gone. */
    private static final double FADE_RANGE = 0.2;

    /** The camera. */
    private final StageCamera camera;
    /** The weather. */
    private final Weather weather;
    /** The things behind the soldiers. */
    private final DepthLayer standing;
    /** Their shadows, in the same order. */
    private final DepthLayer cast;
    /** Width of each shadow, in meters. */
    private final double[] widths = new double[BACK.length];
    /** Scale of each shadow. */
    private final double[] scales = new double[BACK.length];
    /** The things nearer than the soldiers. */
    private final DepthLayer nearest;
    /** The banners. */
    private final Sprite[] flags = new Sprite[BANNERS.length];

    /**
     * Loads the things and places them.
     *
     * @param pictures The pictures.
     * @param camera The camera.
     * @param weather The weather.
     */
    Moor(Pictures pictures, StageCamera camera, Weather weather)
    {
        super();

        this.camera = camera;
        this.weather = weather;
        standing = new DepthLayer(camera.getProjection(), BACK.length + BANNERS.length + Crows.COUNT);
        cast = new DepthLayer(camera.getProjection(), BACK.length);
        nearest = new DepthLayer(camera.getProjection(), FRONT.length);
        final Sprite[] sprites = new Sprite[Prop.count()];
        for (int i = 0; i < sprites.length; i++)
        {
            sprites[i] = pictures.scenery(Prop.get(i).getPicture());
        }
        final Sprite shadow = pictures.light("shadow");
        for (int i = 0; i < BACK.length; i++)
        {
            final Place place = BACK[i];
            add(standing, sprites, place);
            final double distance = place.prop.getDistance();
            final double width = Math.min(sprites[place.prop.ordinal()].getWidth(), SHADOW_LIMIT) * SHADOW_PART;
            scales[i] = distance / StageCamera.DISTANCE * width / SHADOW_WIDTH;
            widths[i] = distance * width / StageCamera.WIDTH;
            final int handle = cast.add(shadow, place.x, 0.0, place.z);
            cast.setAnchor(handle, DepthLayer.DEFAULT_ANCHOR_X, DepthLayer.DEFAULT_ANCHOR_X);
        }
        for (final Place place : FRONT)
        {
            add(nearest, sprites, place);
        }
        for (int i = 0; i < BANNERS.length; i++)
        {
            flags[i] = pictures.scenery(BANNERS[i], 1)[0];
            final int handle = standing.add(flags[i], i == 0 ? -BANNER_X : BANNER_X, 0.0, BANNER_Z);
            standing.setScale(handle, BANNER_DISTANCE / StageCamera.DISTANCE, BANNER_DISTANCE / StageCamera.DISTANCE);
        }
    }

    /**
     * Adds a thing to a layer.
     *
     * @param layer The layer.
     * @param sprites The sprite of each thing.
     * @param place The thing and its place.
     */
    private static void add(DepthLayer layer, Sprite[] sprites, Place place)
    {
        final double scale = place.prop.getDistance() / StageCamera.DISTANCE;
        final int handle = layer.add(sprites[place.prop.ordinal()], place.x, 0.0, place.z);
        layer.setScale(handle, scale, scale);
    }

    /**
     * Returns the layer of the things behind the soldiers, where the crows are drawn among them.
     *
     * @return The layer.
     */
    DepthLayer getBack()
    {
        return standing;
    }

    /**
     * Draws the things behind the soldiers and their shadows.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     * @param cycle The cycle of the hours.
     * @param time The time of what the wind moves, in seconds.
     */
    void renderBack(CommandBuffer commands, int layer, ThemeCycle cycle, double time)
    {
        double length = 0.0;
        for (int i = 0; i < SHADOWS.length; i++)
        {
            length += SHADOWS[i] * cycle.getPresence(i);
        }
        // A light that goes from one side to the other passes overhead: a shadow is never shorter than its thing.
        final double stretch = Math.max(1.0, Math.abs(length));
        final double shift = Math.copySign((stretch - 1.0) / 2.0, length);
        for (int i = 0; i < BACK.length; i++)
        {
            cast.setPosition(i, BACK[i].x + shift * widths[i], 0.0, BACK[i].z);
            cast.setScale(i, scales[i] * stretch, SHADOW_FLAT);
            cast.setAlpha(i, 1.0 - SHADE * Math.max(weather.getCover(), weather.getFog()));
        }
        for (int i = 0; i < flags.length; i++)
        {
            flags[i].setFrame((int) (time * BANNER_RATE + i * BANNER_SHIFT) % flags[i].getFrameCount());
        }
        dim(standing);
        dim(cast);
        cast.setLayer(layer + Layers.SHADOWS);
        cast.render(commands);
        standing.setLayer(layer + Layers.PROPS);
        standing.render(commands);
    }

    /**
     * Makes the far things fade in a fog or in a dust: they take the color of the haze behind them.
     *
     * @param layer The things.
     */
    private void dim(DepthLayer layer)
    {
        final double haze = Math.max(weather.getFog() * FOG_HIDES, weather.getDust() * DUST_HIDES);
        final double fight = -camera.getProjection().getCameraZ();
        layer.setDepthCue(fight + HAZE_FROM, fight + HAZE_TO, CommandBuffer.NO_TINT, 1.0 - haze);
    }

    /**
     * Draws the things nearer than the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer over the soldiers.
     */
    void renderFront(CommandBuffer commands, int layer)
    {
        final double alpha = 1.0 - Math.clamp((camera.getZoom() - FADE_ZOOM) / FADE_RANGE, 0.0, 1.0);
        if (alpha > 0.0)
        {
            for (int i = 0; i < FRONT.length; i++)
            {
                nearest.setAlpha(i, alpha);
            }
            nearest.setLayer(layer + Layers.NEAR_PROPS);
            nearest.render(commands);
        }
    }

    /**
     * A thing at its place.
     *
     * @param prop The thing.
     * @param x Its place along the arena, in meters.
     * @param z Its depth, in meters.
     */
    private record Place(Prop prop, double x, double z)
    {
        // Only values.
    }
}
