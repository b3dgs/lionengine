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
package com.b3dgs.lionengine.graphics.skeleton;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetFrame;
import com.b3dgs.lionengine.graphics.SheetFrames;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * What the tests of the skeletons draw with: a grid sheet of eight cells, a sheet of trimmed frames, a cache and a
 * recording backend; and small skeletons whose places are easy to compute by hand.
 */
final class SkeletonFixture
{
    /** Id of the parts, a grid of 4 by 2 cells of 16 by 16 pixels whose pivot is {@code (3, 5)}. */
    static final ResourceKey PARTS = new ResourceKey("sheets/parts.json");
    /** Id of the gear, three trimmed frames of 20 by 20 pixels, the last one without pixel. */
    static final ResourceKey GEAR = new ResourceKey("sheets/gear.json");
    /** Key of the image of the parts. */
    static final ResourceKey PARTS_IMAGE = new ResourceKey("images/parts.png");
    /** Key of the image of the gear. */
    static final ResourceKey GEAR_IMAGE = new ResourceKey("images/gear.png");
    /** Precision of a place computed by hand, in pixels or degrees. */
    static final double EPSILON = 1.0e-9;

    /**
     * Returns the chain of three bones, without slot nor animation: {@code a} at {@code (10, 0)} turned by 90 degrees,
     * {@code b} 20 pixels along it turned back, {@code c} 30 pixels under {@code b} turned by 45 degrees. At rest their
     * joints are at {@code (10, 0)}, {@code (10, -20)} and {@code (10, 10)}.
     *
     * @return The builder, its bones added.
     */
    static SkeletonDefinitionBuilder chain()
    {
        return new SkeletonDefinitionBuilder().bone(new SkeletonBone("a", null, 10.0, 0.0, 90.0))
                                              .bone(new SkeletonBone("b", "a", 20.0, 0.0, -90.0))
                                              .bone(new SkeletonBone("c", "b", 0.0, 30.0, 45.0));
    }

    /**
     * Returns the chain with a slot on each bone, {@code back} on {@code c}, {@code middle} on {@code a} and
     * {@code front} on {@code b}, each showing the cell of its rank with the pivot of the sheet.
     *
     * @return The builder.
     */
    static SkeletonDefinitionBuilder figure()
    {
        return chain().slot(new SkeletonSlot("back", "c", new SkeletonPicture(PARTS, 0)))
                      .slot(new SkeletonSlot("middle", "a", new SkeletonPicture(PARTS, 1)))
                      .slot(new SkeletonSlot("front", "b", new SkeletonPicture(PARTS, 6, 8.0, 0.0)));
    }

    /**
     * Returns a slot on a bone with the attachments {@code leather} and {@code plate} of the gear, and {@code nothing},
     * the frame without pixel.
     *
     * @param bone The bone.
     * @param empty Whether it shows nothing at first.
     * @return The slot, named {@code gear}.
     */
    static SkeletonSlot gear(String bone, boolean empty)
    {
        final Map<String, SkeletonPicture> attachments = new LinkedHashMap<>();
        attachments.put("leather", new SkeletonPicture(GEAR, 0));
        attachments.put("plate", new SkeletonPicture(GEAR, 1, 4.0, 6.0));
        attachments.put("nothing", new SkeletonPicture(GEAR, 2));
        return new SkeletonSlot("gear", bone, attachments, empty);
    }

    /**
     * Returns the values of a bone at a time.
     *
     * @param track The track of the bone.
     * @param time The time, in seconds.
     * @return The rotation, the horizontal and vertical moves, the horizontal and vertical scales.
     */
    static double[] read(SkeletonTrack track, double time)
    {
        // The bone is the second one: the first one stays at rest.
        final SkeletonPose pose = new SkeletonPose(2);
        track.read(time, pose, 1);
        assertEquals(0.0, pose.getRotation(0));
        assertEquals(1.0, pose.getScaleY(0));
        return new double[]
        {
            pose.getRotation(1), pose.getX(1), pose.getY(1), pose.getScaleX(1), pose.getScaleY(1)
        };
    }

    /** The backend. */
    final RecordingBackend backend = new RecordingBackend();
    /** The cache. */
    final ImageCache cache;
    /** The sheets. */
    final SheetGroup sheets;
    /** The commands. */
    final CommandBuffer commands = new CommandBuffer(320, 240, 16);

    /**
     * Loads the sheets.
     */
    SkeletonFixture()
    {
        super();

        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(PARTS_IMAGE, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        provider.put(GEAR_IMAGE, PngWriter.rgba(32, 16, new int[32 * 16]).write());
        cache = new ImageCache(new Resources(provider), backend);
        sheets = new SheetGroup(cache);
        sheets.add(PARTS, PARTS_IMAGE, new SheetGrid(16, 16), 3.0, 5.0);
        sheets.add(GEAR,
                   GEAR_IMAGE,
                   new SheetFrames(20,
                                   20,
                                   List.of(new SheetFrame(0, 0, 12, 10, 2, 7),
                                           new SheetFrame(12, 0, 8, 8, 1, 3),
                                           new SheetFrame(0, 0, 0, 0, 0, 0))));
    }

    /**
     * Creates a figure.
     *
     * @param builder The definition.
     * @return The figure.
     */
    Skeleton create(SkeletonDefinitionBuilder builder)
    {
        return new Skeleton(builder.build(), sheets);
    }

    /**
     * Presents the commands and clears them.
     *
     * @return The entries, in the order they are drawn.
     */
    List<RecordedCommand> present()
    {
        backend.present(commands);
        commands.clear();
        return backend.getLastFrame();
    }
}
