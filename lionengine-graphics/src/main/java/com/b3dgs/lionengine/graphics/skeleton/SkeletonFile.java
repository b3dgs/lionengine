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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Reading of a skeleton file through the parameters of {@link SkeletonSchema}, and the checks they cannot state, each
 * located at the value refused (REQ-SKEL-007, REQ-DEF-002, ADR-0501).
 */
final class SkeletonFile
{
    /**
     * Reads the definition of a document, then checks that every member was read.
     *
     * @param file The configuration of the root object of the document (never {@code null}).
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of the
     *             wrong kind, or refused.
     */
    static SkeletonDefinition read(Configuration file)
    {
        SkeletonSchema.HEADER.read(file);
        final SkeletonDefinitionBuilder builder = new SkeletonDefinitionBuilder();
        final ResourceKey sheet = ResourceKey.read(file, SkeletonSchema.SHEET);
        for (final Configuration bone : SkeletonSchema.BONES.read(file))
        {
            addBone(builder, bone);
        }
        for (final Configuration slot : SkeletonSchema.SLOTS.read(file))
        {
            addSlot(builder, slot, sheet);
        }
        for (final Map.Entry<String, Configuration> entry : SkeletonSchema.ANIMATIONS.read(file).entrySet())
        {
            addAnimation(builder, file, entry.getKey(), entry.getValue());
        }
        file.checkAllRead();
        return builder.build();
    }

    /**
     * Reads a bone.
     *
     * @param bone The configuration of the bone.
     * @return The bone, its parent not checked.
     * @throws DefinitionException If a member is wrong.
     */
    static SkeletonBone readBone(Configuration bone)
    {
        return new SkeletonBone(SkeletonSchema.BONE_NAME.read(bone),
                                SkeletonSchema.BONE_PARENT.read(bone),
                                SkeletonSchema.BONE_X.readDouble(bone),
                                SkeletonSchema.BONE_Y.readDouble(bone),
                                SkeletonSchema.BONE_ROTATION.readDouble(bone));
    }

    /**
     * Reads a slot.
     *
     * @param slot The configuration of the slot.
     * @param sheet The sheet of the attachments that name none, {@code null} for none.
     * @return The slot, its bone not checked.
     * @throws DefinitionException If a member is wrong.
     */
    static SkeletonSlot readSlot(Configuration slot, ResourceKey sheet)
    {
        return new SkeletonSlot(SkeletonSchema.SLOT_NAME.read(slot),
                                SkeletonSchema.SLOT_BONE.read(slot),
                                readAttachments(slot, sheet),
                                SkeletonSchema.SLOT_EMPTY.readBoolean(slot));
    }

    /**
     * Reads the attachments of a slot.
     *
     * @param slot The configuration of the slot.
     * @param sheet The sheet of the attachments that name none, {@code null} for none.
     * @return The pictures by name, in the order of the file.
     * @throws DefinitionException If an attachment is wrong, or there is none.
     */
    private static Map<String, SkeletonPicture> readAttachments(Configuration slot, ResourceKey sheet)
    {
        final Map<String, SkeletonPicture> attachments = new LinkedHashMap<>();
        for (final Map.Entry<String, Configuration> entry : SkeletonSchema.ATTACHMENTS.read(slot).entrySet())
        {
            checkName(slot, SkeletonSchema.ATTACHMENTS, entry.getKey());
            attachments.put(entry.getKey(), readPicture(entry.getValue(), sheet));
        }
        if (attachments.isEmpty())
        {
            throw slot.createError(SkeletonSchema.ATTACHMENTS.getName(), "Slot without attachment");
        }
        return attachments;
    }

    /**
     * Reads an attachment.
     *
     * @param attachment The configuration of the attachment.
     * @param sheet The sheet of an attachment that names none, {@code null} for none.
     * @return The picture.
     * @throws DefinitionException If a member is wrong, or there is no sheet.
     */
    static SkeletonPicture readPicture(Configuration attachment, ResourceKey sheet)
    {
        final ResourceKey own = ResourceKey.read(attachment, SkeletonSchema.ATTACHMENT_SHEET);
        final ResourceKey key = own == null ? sheet : own;
        if (key == null)
        {
            throw attachment.createError(SkeletonSchema.ATTACHMENT_SHEET.getName(),
                                         "Missing value, and the file names no sheet");
        }
        return new SkeletonPicture(key,
                                   SkeletonSchema.ATTACHMENT_FRAME.readInt(attachment),
                                   readPivot(attachment, SkeletonSchema.PIVOT_X),
                                   readPivot(attachment, SkeletonSchema.PIVOT_Y));
    }

    /**
     * Reads an animation.
     *
     * @param animation The configuration of the animation.
     * @return The animation, its bones not checked.
     * @throws DefinitionException If a member is wrong, or the keys of a bone are not in order.
     */
    static SkeletonAnimation readAnimation(Configuration animation)
    {
        final double duration = SkeletonSchema.DURATION.readDouble(animation);
        final int loop = SkeletonSchema.LOOP.getChoices().indexOf(SkeletonSchema.LOOP.read(animation));
        final SkeletonAnimationBuilder builder = new SkeletonAnimationBuilder(duration, AnimationLoop.values()[loop]);
        for (final Map.Entry<String, List<Configuration>> entry : SkeletonSchema.TRACKS.read(animation).entrySet())
        {
            checkName(animation, SkeletonSchema.TRACKS, entry.getKey());
            builder.bone(entry.getKey());
            for (final Configuration key : entry.getValue())
            {
                addKey(builder, key);
            }
        }
        return builder.build();
    }

    /**
     * Adds a bone.
     *
     * @param builder The builder.
     * @param member The configuration of the bone.
     */
    private static void addBone(SkeletonDefinitionBuilder builder, Configuration member)
    {
        final SkeletonBone bone = readBone(member);
        if (builder.hasBone(bone.name()))
        {
            throw member.createError(SkeletonSchema.BONE_NAME.getName(), "Bone declared twice: " + bone.name());
        }
        if (bone.parent() != null && !builder.hasBone(bone.parent()))
        {
            throw member.createError(SkeletonSchema.BONE_PARENT.getName(),
                                     SkeletonDefinitionBuilder.ERROR_BONE + bone.parent());
        }
        builder.bone(bone);
    }

    /**
     * Adds a slot.
     *
     * @param builder The builder.
     * @param member The configuration of the slot.
     * @param sheet The sheet of the attachments that name none, {@code null} for none.
     */
    private static void addSlot(SkeletonDefinitionBuilder builder, Configuration member, ResourceKey sheet)
    {
        final SkeletonSlot slot = readSlot(member, sheet);
        if (builder.hasSlot(slot.name()))
        {
            throw member.createError(SkeletonSchema.SLOT_NAME.getName(), "Slot declared twice: " + slot.name());
        }
        if (!builder.hasBone(slot.bone()))
        {
            throw member.createError(SkeletonSchema.SLOT_BONE.getName(),
                                     SkeletonDefinitionBuilder.ERROR_BONE + slot.bone());
        }
        builder.slot(slot);
    }

    /**
     * Adds an animation.
     *
     * @param builder The builder.
     * @param file The configuration of the file.
     * @param name The name of the animation.
     * @param member The configuration of the animation.
     */
    private static void addAnimation(SkeletonDefinitionBuilder builder,
                                     Configuration file,
                                     String name,
                                     Configuration member)
    {
        checkName(file, SkeletonSchema.ANIMATIONS, name);
        final SkeletonAnimation animation = readAnimation(member);
        for (final String bone : animation.getBones())
        {
            if (!builder.hasBone(bone))
            {
                throw member.getObject(SkeletonSchema.TRACKS.getName())
                            .createError(bone, SkeletonDefinitionBuilder.ERROR_BONE + bone);
            }
        }
        builder.animation(name, animation);
    }

    /**
     * Adds a key.
     *
     * @param builder The builder, the bone of the key given.
     * @param key The configuration of the key.
     */
    private static void addKey(SkeletonAnimationBuilder builder, Configuration key)
    {
        final double time = SkeletonSchema.TIME.readDouble(key);
        if (!builder.isInside(time))
        {
            throw key.createError(SkeletonSchema.TIME.getName(), "Key after the end of the animation: " + time);
        }
        if (!builder.isAfter(time))
        {
            throw key.createError(SkeletonSchema.TIME.getName(), "Key not after the key before: " + time);
        }
        builder.key(time)
               .rotation(SkeletonSchema.KEY_ROTATION.readDouble(key))
               .move(SkeletonSchema.KEY_X.readDouble(key), SkeletonSchema.KEY_Y.readDouble(key))
               .scale(SkeletonSchema.KEY_SCALE_X.readDouble(key), SkeletonSchema.KEY_SCALE_Y.readDouble(key))
               .easing(Easing.valueOf(SkeletonSchema.EASING.read(key)))
               .turn(SkeletonTurn.valueOf(SkeletonSchema.TURN.read(key)));
    }

    /**
     * Reads a pivot.
     *
     * @param attachment The configuration of the attachment.
     * @param pivot The parameter of the pivot.
     * @return The pivot, the one of the sheet when absent.
     */
    private static double readPivot(Configuration attachment, Parameter<Double> pivot)
    {
        return pivot.isPresent(attachment) ? pivot.readDouble(attachment) : SkeletonPicture.SHEET_PIVOT;
    }

    /**
     * Checks that a key of a map is written.
     *
     * @param holder The configuration of the object that holds the map.
     * @param map The parameter of the map.
     * @param name The key.
     * @throws DefinitionException If the key is empty.
     */
    private static void checkName(Configuration holder, Parameter<?> map, String name)
    {
        if (name.isEmpty())
        {
            throw holder.createError(map.getName(), "Empty name");
        }
    }

    /**
     * Private constructor.
     */
    private SkeletonFile()
    {
        throw new UnsupportedOperationException();
    }
}
