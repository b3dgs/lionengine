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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Animator;
import com.b3dgs.lionengine.graphics.AnimatorState;
import com.b3dgs.lionengine.graphics.AsepriteLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads a sprite sheet exported by Aseprite and plays one of its tags (REQ-ATLAS-004, ADR-0228 decision 5, ADR-0241).
 *
 * <p>
 * The data file {@code aseprite/slime.json} and its image {@code aseprite/slime.png} are packaged with the classes,
 * under the folder {@link #ROOT} ({@link #createResources()}): the JSON data Aseprite writes beside a packed sheet
 * (Export Sprite Sheet, trimmed cels, tags and slices; here written by a script in the same layout). An
 * {@link AsepriteLoader} reads it into a frame sheet of the group, under the key of the data file: four frames of
 * 16 by 16 pixels, each trimmed to its visible part in an image of 26 by 20 pixels, the pivot at the feet given by the
 * slice {@code feet}, and the tags as animations. The tag {@code idle} plays back and forth endlessly; the tag
 * {@code hop}, a ping-pong of frames 1 to 3 repeated twice, plays the frames Aseprite plays, 1, 2, 3, 2, 1, each for
 * its duration in the file, then stops; an {@link com.b3dgs.lionengine.graphics.AnimatedSprite} of the sheet plays and
 * draws it the same way. The group releases the image.
 * </p>
 *
 * @since 11.0.0
 */
public final class AsepriteExample
{
    /** Folder of the packaged files in the class path. */
    public static final String ROOT = "com/b3dgs/lionengine/examples/graphics";
    /** Key of the data file, also the id of the sheet. */
    public static final ResourceKey SLIME = new ResourceKey("aseprite/slime.json");
    /** Tag played back and forth endlessly. */
    public static final String IDLE = "idle";
    /** Tag played a number of times, then stopped. */
    public static final String HOP = "hop";
    /** Update step, in seconds. */
    public static final double STEP = 0.05;

    /**
     * Private constructor.
     */
    private AsepriteExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the resources of the example: the files of {@link #ROOT}, packaged with the classes.
     *
     * @return The resources holding {@link #SLIME} and its image.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(AsepriteExample.class.getClassLoader(), ROOT));
    }

    /**
     * Loads {@link #SLIME}, plays its tag {@link #HOP} to its end by steps of {@link #STEP}, and releases the group.
     *
     * @param resources The resources holding the data file.
     * @param cache The image cache of the game, over the same resources.
     * @return What was read from the sheet, and the frames the tag played.
     */
    public static Result run(Resources resources, ImageCache cache)
    {
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = new AsepriteLoader(resources).load(group, SLIME);

        final Animator hop = new Animator();
        hop.play(sheet.getAnimation(HOP));
        final List<Integer> played = new ArrayList<>();
        played.add(Integer.valueOf(hop.getFrame()));
        int index = hop.getFrameIndex();
        while (hop.getState() == AnimatorState.PLAYING)
        {
            hop.update(STEP);
            if (hop.getFrameIndex() != index)
            {
                index = hop.getFrameIndex();
                played.add(Integer.valueOf(hop.getFrame()));
            }
        }
        final Result result = new Result(sheet.getCellCount(),
                                         sheet.getPivotX(),
                                         sheet.getPivotY(),
                                         sheet.getAnimationNames(),
                                         sheet.getAnimation(IDLE).getLoop(),
                                         List.copyOf(played),
                                         sheet.getImage().getWidth() * sheet.getImage().getHeight());
        group.release();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param frames The frames of the sheet.
     * @param pivotX The horizontal pivot of the frames, from the slice, in pixels from the left edge of a full frame.
     * @param pivotY The vertical pivot of the frames, from the slice, in pixels from the top edge of a full frame.
     * @param animations The names of the tags, in the order of the file.
     * @param idleLoop The loop of the tag {@link #IDLE}, without a repeat count.
     * @param hop The frames the tag {@link #HOP} played, in order, before it stopped.
     * @param imagePixels The pixels of the packed image, against 1024 for the four full frames.
     * @since 11.0.0
     */
    public record Result(int frames,
                         double pivotX,
                         double pivotY,
                         List<String> animations,
                         AnimationLoop idleLoop,
                         List<Integer> hop,
                         int imagePixels)
    {
        // Value type of the example.
    }
}
