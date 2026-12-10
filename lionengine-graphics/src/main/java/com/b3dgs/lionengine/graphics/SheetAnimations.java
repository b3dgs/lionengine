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
package com.b3dgs.lionengine.graphics;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * Reading of the {@code animations} of a sprite sheet definition: named animations, each with its frames, frame
 * duration, optional frame durations and loop mode, read as {@link Animation} values (ADR-0026, ADR-0033,
 * REQ-SHEET-003, REQ-ANIM-001).
 *
 * <p>
 * An animation declares its parameters in {@link #ANIMATION}, the schema of the value of each entry of the map
 * {@link SheetDefinition#ANIMATIONS}; each is read through its declaration, its range being the check made before
 * (REQ-EDIT-002, ADR-0331, ADR-0338).
 * </p>
 */
final class SheetAnimations
{
    /** The parameters of an animation. */
    static final Schema ANIMATION = new Schema();
    /** The frames, the cell numbers in play order. */
    static final Parameter<List<Integer>> FRAMES = ANIMATION.integer("frames")
                                                             .min(0)
                                                             .list()
                                                             .description("Cell numbers of the frames, in play order,"
                                                                          + " at least one.")
                                                             .required();
    /** The duration of every frame. */
    static final Parameter<Double> FRAME_DURATION = ANIMATION.real("frameDuration")
                                                             .unit(Unit.SECONDS)
                                                             .description("Duration of every frame, positive.")
                                                             .min(Double.MIN_VALUE)
                                                             .max(Double.MAX_VALUE)
                                                             .required();
    /** The duration of each frame. */
    static final Parameter<List<Double>> FRAME_DURATIONS = ANIMATION.real("frameDurations")
                                                                    .unit(Unit.SECONDS)
                                                                    .min(Double.MIN_VALUE)
                                                                    .max(Double.MAX_VALUE)
                                                                    .list()
                                                                    .description("Duration of each frame, one per"
                                                                                 + " frame, positive.")
                                                                    .defaultValue(null);
    /** The loop mode. */
    static final Parameter<String> LOOP = ANIMATION.choice("loop", loops())
                                                   .description("What follows the last frame.")
                                                   .required();

    /** Error message of an empty frame list. */
    private static final String ERROR_EMPTY = "No frame";
    /** Error message of frame durations of another length than the frames. */
    private static final String ERROR_DURATIONS = "One duration per frame expected, frames: ";

    /**
     * Gives the names of the loop modes, as written in a definition file.
     *
     * @return The names, in the order of {@link AnimationLoop}.
     */
    private static String[] loops()
    {
        final AnimationLoop[] values = AnimationLoop.values();
        final String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++)
        {
            names[i] = values[i].getName();
        }
        return names;
    }

    /**
     * Reads and checks the animations of a definition, if any.
     *
     * <p>
     * The entries are read from the object of the file, not through the map {@link SheetDefinition#ANIMATIONS}, as a
     * map reads every member as an entry and a {@code comment} is allowed here (REQ-DEF-002).
     * </p>
     *
     * @param sheet The configuration of the definition.
     * @param root The root object of the definition, for the names of the animations.
     * @param frames The list receiving the frames of every animation, for the check against the cells.
     * @return The animations by name, in the order of the file, unmodifiable; empty if none.
     * @throws DefinitionException If an animation is not valid.
     */
    static Map<String, Animation> read(Configuration sheet, JsonObject root, List<JsonArray> frames)
    {
        final String field = SheetDefinition.ANIMATIONS.getName();
        final JsonValue member = root.get(field);
        final Map<String, Animation> result = new LinkedHashMap<>();
        if (member != null)
        {
            final Configuration animations = sheet.getObject(field);
            final JsonObject names = member.asObject();
            final int count = names.size();
            for (int i = 0; i < count; i++)
            {
                final String name = names.getKey(i);
                if (!Configuration.COMMENT.equals(name))
                {
                    final Configuration animation = animations.getObject(name);
                    result.put(name, readAnimation(animation));
                    frames.add(animation.getArray(FRAMES.getName()));
                }
            }
        }
        return Collections.unmodifiableMap(result);
    }

    /**
     * Reads and checks one animation.
     *
     * @param animation The configuration of the animation.
     * @return The animation, its frames not yet checked against the cells of the sheet.
     * @throws DefinitionException If the animation is not valid.
     */
    static Animation readAnimation(Configuration animation)
    {
        final List<Integer> list = FRAMES.read(animation);
        if (list.isEmpty())
        {
            throw animation.createError(FRAMES.getName(), ERROR_EMPTY);
        }
        final int[] frames = new int[list.size()];
        for (int i = 0; i < frames.length; i++)
        {
            frames[i] = list.get(i).intValue();
        }
        return readAnimation(animation, frames);
    }

    /**
     * Reads and checks the rest of an animation, once its frames are read.
     *
     * @param animation The configuration of the animation.
     * @param frames The frames of the animation, checked.
     * @return The animation, its frames not yet checked against the cells of the sheet.
     * @throws DefinitionException If the animation is not valid.
     */
    private static Animation readAnimation(Configuration animation, int[] frames)
    {
        final double duration = FRAME_DURATION.readDouble(animation);
        final double[] durations = readDurations(animation, frames.length);
        final AnimationLoop loop = AnimationLoop.fromName(LOOP.read(animation));
        final Animation result;
        if (durations == null)
        {
            result = new Animation(frames, duration, loop);
        }
        else
        {
            result = new Animation(frames, durations, loop);
        }
        return result;
    }

    /**
     * Reads and checks the frame durations, if any: one per frame.
     *
     * @param animation The configuration of the animation.
     * @param frames The number of frames.
     * @return The durations in seconds, {@code null} if none.
     * @throws DefinitionException If the durations are not valid.
     */
    private static double[] readDurations(Configuration animation, int frames)
    {
        final List<Double> list = FRAME_DURATIONS.read(animation);
        double[] result = null;
        if (list != null)
        {
            final int count = list.size();
            if (count != frames)
            {
                throw animation.createError(FRAME_DURATIONS.getName(),
                                            ERROR_DURATIONS + frames + ", durations: " + count);
            }
            result = new double[count];
            for (int i = 0; i < count; i++)
            {
                result[i] = list.get(i).doubleValue();
            }
        }
        return result;
    }

    /**
     * Private constructor.
     */
    private SheetAnimations()
    {
        throw new UnsupportedOperationException();
    }
}
