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

import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.graphics.AnimationLoop;

/**
 * The parameters of a skeleton file, declared once: names, types, units, ranges and defaults, read through them by
 * {@link SkeletonFile} (REQ-SKEL-007, REQ-EDIT-002, ADR-0331, ADR-0339, ADR-0501).
 *
 * <p>
 * What a parameter cannot state is checked by the reader: a name given twice, a bone that is not declared before, a
 * slot without attachment, an attachment without sheet, keys out of order or after the end of their animation.
 * </p>
 */
final class SkeletonSchema
{
    /** Member of what has a name. */
    private static final String MEMBER_NAME = "name";
    /** Member of a horizontal place. */
    private static final String MEMBER_X = "x";
    /** Member of a vertical place. */
    private static final String MEMBER_Y = "y";
    /** Member of a rotation. */
    private static final String MEMBER_ROTATION = "rotation";
    /** Member of a sheet. */
    private static final String MEMBER_SHEET = "sheet";
    /** Member of a list or a map by bone. */
    private static final String MEMBER_BONES = "bones";
    /** End of the description of a horizontal place. */
    private static final String OF_PARENT = ", in the axes of the parent.";
    /** End of the description of a vertical place. */
    private static final String OF_PARENT_DOWN = ", down, in the axes of the parent.";
    /** End of the description of a rotation. */
    private static final String COUNTER_CLOCKWISE = ", counter-clockwise.";

    /** The members of a bone. */
    static final Schema BONE = new Schema();
    /** The name of a bone. */
    static final Parameter<String> BONE_NAME = BONE.text(MEMBER_NAME)
                                                   .minLength(1)
                                                   .description("Name of the bone, unique in the file.")
                                                   .required();
    /** The parent of a bone. */
    static final Parameter<String> BONE_PARENT = BONE.text("parent")
                                                     .minLength(1)
                                                     .description("Name of the parent, a bone declared before; the bone"
                                                                  + " is placed from the origin of the figure when"
                                                                  + " absent.")
                                                     .optional();
    /** The horizontal place of a bone. */
    static final Parameter<Double> BONE_X = BONE.real(MEMBER_X)
                                                .unit(Unit.PIXELS)
                                                .description("Horizontal place of the joint at rest" + OF_PARENT)
                                                .basic()
                                                .defaultValue(0.0);
    /** The vertical place of a bone. */
    static final Parameter<Double> BONE_Y = BONE.real(MEMBER_Y)
                                                .unit(Unit.PIXELS)
                                                .description("Vertical place of the joint at rest" + OF_PARENT_DOWN)
                                                .basic()
                                                .defaultValue(0.0);
    /** The rotation of a bone. */
    static final Parameter<Double> BONE_ROTATION = BONE.real(MEMBER_ROTATION)
                                                       .unit(Unit.DEGREES)
                                                       .description("Rotation at rest relative to the parent"
                                                                    + COUNTER_CLOCKWISE)
                                                       .basic()
                                                       .defaultValue(0.0);

    /** The members of an attachment. */
    static final Schema ATTACHMENT = new Schema();
    /** The sheet of an attachment. */
    static final Parameter<String> ATTACHMENT_SHEET = ATTACHMENT.resourceKey(MEMBER_SHEET)
                                                                .description("Id of the sprite sheet, the one of the"
                                                                             + " file when absent.")
                                                                .optional();
    /** The frame of an attachment. */
    static final Parameter<Integer> ATTACHMENT_FRAME = ATTACHMENT.integer("frame")
                                                                 .min(0)
                                                                 .description("Frame of the sheet, a cell number.")
                                                                 .required();
    /** The horizontal pivot of an attachment. */
    static final Parameter<Double> PIVOT_X = ATTACHMENT.real("pivotX")
                                                       .unit(Unit.PIXELS)
                                                       .description("Point of the frame laid on the joint, from its"
                                                                    + " left edge; the pivot of the sheet when absent.")
                                                       .optional();
    /** The vertical pivot of an attachment. */
    static final Parameter<Double> PIVOT_Y = ATTACHMENT.real("pivotY")
                                                       .unit(Unit.PIXELS)
                                                       .description("Point of the frame laid on the joint, from its top"
                                                                    + " edge; the pivot of the sheet when absent.")
                                                       .optional();

    /** The members of a slot. */
    static final Schema SLOT = new Schema();
    /** The name of a slot. */
    static final Parameter<String> SLOT_NAME = SLOT.text(MEMBER_NAME)
                                                   .minLength(1)
                                                   .description("Name of the slot, unique in the file.")
                                                   .required();
    /** The bone of a slot. */
    static final Parameter<String> SLOT_BONE = SLOT.text("bone")
                                                   .minLength(1)
                                                   .description("Name of the bone the slot follows.")
                                                   .required();
    /** The attachments of a slot. */
    static final Parameter<Map<String, Configuration>> ATTACHMENTS = SLOT.object("attachments", ATTACHMENT)
                                                                         .map(Parameter.Type.TEXT)
                                                                         .skipComment()
                                                                         .description("Pictures by name, at least one,"
                                                                                      + " the first one shown first.")
                                                                         .required();
    /** The start of a slot. */
    static final Parameter<Boolean> SLOT_EMPTY = SLOT.bool("empty")
                                                     .description("Whether the slot shows nothing until the game gives"
                                                                  + " it an attachment.")
                                                     .defaultValue(Boolean.FALSE);

    /** The members of a key. */
    static final Schema KEY = new Schema();
    /** The time of a key. */
    static final Parameter<Double> TIME = KEY.real("time")
                                             .unit(Unit.SECONDS)
                                             .min(0.0)
                                             .description("Time in the animation, after the key before and not after"
                                                          + " the duration.")
                                             .required();
    /** The rotation of a key. */
    static final Parameter<Double> KEY_ROTATION = KEY.real(MEMBER_ROTATION)
                                                     .unit(Unit.DEGREES)
                                                     .description("Rotation added to the one at rest"
                                                                  + COUNTER_CLOCKWISE)
                                                     .basic()
                                                     .defaultValue(0.0);
    /** The horizontal move of a key. */
    static final Parameter<Double> KEY_X = KEY.real(MEMBER_X)
                                              .unit(Unit.PIXELS)
                                              .description("Horizontal move from the place at rest" + OF_PARENT)
                                              .basic()
                                              .defaultValue(0.0);
    /** The vertical move of a key. */
    static final Parameter<Double> KEY_Y = KEY.real(MEMBER_Y)
                                              .unit(Unit.PIXELS)
                                              .description("Vertical move from the place at rest" + OF_PARENT_DOWN)
                                              .basic()
                                              .defaultValue(0.0);
    /** The horizontal scale of a key. */
    static final Parameter<Double> KEY_SCALE_X = KEY.real("scaleX")
                                                    .min(0.0)
                                                    .description("Scale along the X axis of the bone.")
                                                    .defaultValue(1.0);
    /** The vertical scale of a key. */
    static final Parameter<Double> KEY_SCALE_Y = KEY.real("scaleY")
                                                    .min(0.0)
                                                    .description("Scale along the Y axis of the bone.")
                                                    .defaultValue(1.0);
    /** The easing of a key. */
    static final Parameter<String> EASING = KEY.choice("easing", names(Easing.values()))
                                               .description("Curve to the next key.")
                                               .defaultValue(Easing.LINEAR.name());
    /** The turn of a key. */
    static final Parameter<String> TURN = KEY.choice("turn", names(SkeletonTurn.values()))
                                             .description("Way of the rotation to the next key: the shortest, or from"
                                                          + " number to number.")
                                             .defaultValue(SkeletonTurn.SHORTEST.name());

    /** The members of an animation. */
    static final Schema ANIMATION = new Schema();
    /** The duration of an animation. */
    static final Parameter<Double> DURATION = ANIMATION.real("duration")
                                                       .unit(Unit.SECONDS)
                                                       .min(Double.MIN_VALUE)
                                                       .max(Double.MAX_VALUE)
                                                       .description("Duration of a pass, positive.")
                                                       .basic()
                                                       .required();
    /** The loop mode of an animation. */
    static final Parameter<String> LOOP = ANIMATION.choice("loop", loops())
                                                   .description("What follows the end of a pass.")
                                                   .required();
    /** The tracks of an animation. */
    static final Parameter<Map<String, List<Configuration>>> TRACKS = ANIMATION.object(MEMBER_BONES, KEY)
                                                                               .list()
                                                                               .minCount(1)
                                                                               .map(Parameter.Type.TEXT)
                                                                               .skipComment()
                                                                               .description("Keys by bone, in time"
                                                                                            + " order; a bone left out"
                                                                                            + " stays at rest.")
                                                                               .defaultValue(Map.of());

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The header of the file. */
    static final FormatHeader HEADER = SCHEMA.header(SkeletonLoader.FORMAT, SkeletonLoader.VERSION);
    /** The sheet of the attachments that name none. */
    static final Parameter<String> SHEET = SCHEMA.resourceKey(MEMBER_SHEET)
                                                 .description("Id of the sprite sheet of the attachments that name"
                                                              + " none, the key of its definition file.")
                                                 .optional();
    /** The bones. */
    static final Parameter<List<Configuration>> BONES = SCHEMA.object(MEMBER_BONES, BONE)
                                                              .list()
                                                              .minCount(1)
                                                              .description("Bones, a parent before its children.")
                                                              .required();
    /** The slots. */
    static final Parameter<List<Configuration>> SLOTS = SCHEMA.object("slots", SLOT)
                                                              .list()
                                                              .description("Slots in drawing order, the first behind.")
                                                              .defaultValue(List.of());
    /** The animations. */
    static final Parameter<Map<String, Configuration>> ANIMATIONS = SCHEMA.object("animations", ANIMATION)
                                                                          .map(Parameter.Type.TEXT)
                                                                          .skipComment()
                                                                          .description("Animations by name.")
                                                                          .defaultValue(Map.of());

    static
    {
        SCHEMA.close();
    }

    /**
     * Gives the names of the values of an enumeration, for a choice.
     *
     * @param values The values.
     * @return The names, in order.
     */
    private static String[] names(Enum<?>[] values)
    {
        final String[] names = new String[values.length];
        for (int i = 0; i < names.length; i++)
        {
            names[i] = values[i].name();
        }
        return names;
    }

    /**
     * Gives the names of the loop modes, as written in a definition file.
     *
     * @return The names, in the order of {@link AnimationLoop}.
     */
    private static String[] loops()
    {
        final AnimationLoop[] values = AnimationLoop.values();
        final String[] names = new String[values.length];
        for (int i = 0; i < names.length; i++)
        {
            names[i] = values[i].getName();
        }
        return names;
    }

    /**
     * Private constructor.
     */
    private SkeletonSchema()
    {
        throw new UnsupportedOperationException();
    }
}
