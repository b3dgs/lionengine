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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.AsepriteLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of {@link AsepriteExample}, and of the array form of its data file against the hash form it packages.
 */
final class AsepriteExampleTest
{
    /** Key of the array form of the data file, in the test resources. */
    private static final ResourceKey ARRAY = new ResourceKey("aseprite/slime-array.json");

    /**
     * The example reads four trimmed frames, the pivot of the slice and the two tags, and the tag hop plays the
     * frames Aseprite plays, then stops.
     */
    @Test
    void testRun()
    {
        final Resources resources = AsepriteExample.createResources();
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());

        final AsepriteExample.Result result = AsepriteExample.run(resources, cache);


        assertEquals(4, result.frames());
        assertEquals(8.0, result.pivotX());
        assertEquals(16.0, result.pivotY());
        assertEquals(List.of(AsepriteExample.IDLE, AsepriteExample.HOP), result.animations());
        assertEquals(AnimationLoop.PING_PONG, result.idleLoop());
        assertEquals(List.of(1, 2, 3, 2, 1), result.hop());
        assertEquals(26 * 20, result.imagePixels());
    }

    /**
     * The array form of the same export gives the same frames, pivot and animations as the hash form.
     */
    @Test
    void testArrayForm()
    {
        final Resources resources = AsepriteExample.createResources();
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
        final AsepriteLoader loader = new AsepriteLoader(resources);

        final SpriteSheet hash = loader.load(group, AsepriteExample.SLIME);
        final SpriteSheet array = loader.load(group, ARRAY);

        assertEquals(hash.getImage().getKey(), array.getImage().getKey());
        assertEquals(hash.getCellCount(), array.getCellCount());
        for (int i = 0; i < hash.getCellCount(); i++)
        {
            assertEquals(hash.getCellX(i), array.getCellX(i));
            assertEquals(hash.getCellY(i), array.getCellY(i));
            assertEquals(hash.getCellWidth(i), array.getCellWidth(i));
            assertEquals(hash.getCellHeight(i), array.getCellHeight(i));
            assertEquals(hash.getCellOffsetX(i), array.getCellOffsetX(i));
            assertEquals(hash.getCellOffsetY(i), array.getCellOffsetY(i));
        }
        assertEquals(hash.getPivotX(), array.getPivotX());
        assertEquals(hash.getPivotY(), array.getPivotY());
        assertEquals(hash.getAnimationNames(), array.getAnimationNames());
        for (final String name : hash.getAnimationNames())
        {
            assertEquals(hash.getAnimation(name), array.getAnimation(name));
        }
        group.release();
    }
}
