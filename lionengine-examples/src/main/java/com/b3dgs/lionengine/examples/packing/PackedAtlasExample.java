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
package com.b3dgs.lionengine.examples.packing;

import com.b3dgs.lionengine.graphics.AtlasLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws a scene from an atlas packed when the game is built, its sprite sheet trimmed (REQ-ATLAS-005, REQ-ATLAS-006,
 * ADR-0568).
 *
 * <p>
 * The packing file {@code stage.json} lists the images and the sheets of the scene. The build of the game runs the
 * editor command {@code pack <resources> <output> stage.json}, which writes {@code atlas.json} and its page
 * {@code atlas-0.png}. The scene loads the atlas first, then its sheets and images as it does without one: the only
 * line that changes is the one of the {@link AtlasLoader}. The four cells of 32 by 32 pixels of the spark are cut to
 * their visible part, and drawn at the same place.
 * </p>
 *
 * <p>
 * The pixels of the page leave the Java memory once the graphics card has them, and would be read again from the page
 * if the card lost them ({@link ImageCache#setPixelsDropped(boolean)}, REQ-SPRITE-024, ADR-0641): a page of 2048 by
 * 2048 pixels takes 16 MB otherwise.
 * </p>
 *
 * @since 11.0.0
 */
public final class PackedAtlasExample
{
    /** Key of the atlas file, written by the command {@code pack}. */
    public static final ResourceKey ATLAS = new ResourceKey("packing/atlas.json");
    /** Key of the sheet file of the spark. */
    public static final ResourceKey SPARK = new ResourceKey("packing/spark.json");
    /** Key of the image of the ground. */
    public static final ResourceKey GROUND = new ResourceKey("packing/ground.png");
    /** Frame of the spark drawn, the largest. */
    public static final int FRAME = 2;
    /** Horizontal position of the pivot of the spark, in pixels. */
    public static final double SPARK_X = 32.0;
    /** Vertical position of the pivot of the spark, in pixels. */
    public static final double SPARK_Y = 40.0;

    /** Root of the resources of the examples. */
    private static final String ROOT = "com/b3dgs/lionengine/examples";

    /**
     * Private constructor.
     */
    private PackedAtlasExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the resources of the example: the files packaged in the folder {@code packing} of the examples.
     *
     * @return The resources.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(PackedAtlasExample.class.getClassLoader(), ROOT));
    }

    /**
     * Loads the atlas, runs the scene as {@link #run(Resources, ImageCache, CommandBuffer)} does without it, then
     * releases the atlas.
     *
     * @param resources The resources.
     * @param cache The image cache of the game, over the same resources.
     * @param commands The command buffer of the frame.
     * @return The memory of the images while the scene is loaded, in bytes.
     */
    public static long runPacked(Resources resources, ImageCache cache, CommandBuffer commands)
    {
        cache.setPixelsDropped(true);
        final ImageAtlas atlas = new AtlasLoader(resources).load(cache, ATLAS);
        final long bytes = run(resources, cache, commands);
        atlas.release();
        return bytes;
    }

    /**
     * Loads the scene, draws it once and releases it.
     *
     * @param resources The resources.
     * @param cache The image cache of the game, over the same resources.
     * @param commands The command buffer of the frame.
     * @return The memory of the images while the scene is loaded, in bytes.
     */
    public static long run(Resources resources, ImageCache cache, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final Image ground = cache.load(GROUND);
        final Sprite spark = new Sprite(new SheetLoader(resources).load(sheets, SPARK));
        final long bytes = cache.getUsedBytes();

        ground.draw(commands).position(0.0F, (float) SPARK_Y);
        spark.setFrame(FRAME);
        spark.render(commands, SPARK_X, SPARK_Y);

        ground.release();
        sheets.release();
        return bytes;
    }
}
