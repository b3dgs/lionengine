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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What the figures of a kind are made of, immutable: the bones, the slots that show the pictures on them, and the named
 * animations (REQ-SKEL-001, REQ-SKEL-002, ADR-0501).
 *
 * <p>
 * Built in code by {@link SkeletonDefinitionBuilder} or read from a file by {@link SkeletonLoader}. It holds no image:
 * its pictures name sprite sheets by their id ({@link #getSheets()}), which the game loads into a {@link SheetGroup},
 * with {@link SheetLoader} for the sheets that have a definition file, before it creates the figures, one
 * {@link Skeleton} each. Shared by any number of figures; thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class SkeletonDefinition
{
    /** Separator of a message and a name. */
    private static final String COLON = ": ";

    /**
     * Gives the index of a name.
     *
     * @param indexes The indexes by name.
     * @param name The name.
     * @param kind What it names, for the message.
     * @return The index.
     * @throws IllegalStateException If the name is not there.
     */
    private static int getIndex(Map<String, Integer> indexes, String name, String kind)
    {
        final Integer index = indexes.get(name);
        if (index == null)
        {
            throw new IllegalStateException(kind + " not in the skeleton" + COLON + name);
        }
        return index.intValue();
    }

    /** The bones, a parent before its children, unmodifiable. */
    private final List<SkeletonBone> bones;
    /** The slots in drawing order, unmodifiable. */
    private final List<SkeletonSlot> slots;
    /** The index of each bone. */
    private final Map<String, Integer> boneIndexes = new LinkedHashMap<>();
    /** The index of each slot. */
    private final Map<String, Integer> slotIndexes = new LinkedHashMap<>();
    /** The index of the parent of each bone, {@code -1} for none. */
    private final int[] parents;
    /** The index of the bone of each slot. */
    private final int[] slotBones;
    /** The animations by name, in order. */
    private final Map<String, SkeletonMotion> motions = new LinkedHashMap<>();
    /** The names of the animations, in order, unmodifiable. */
    private final List<String> animationNames;
    /** The ids of the sheets, in the order of the slots, unmodifiable. */
    private final List<ResourceKey> sheets;

    /**
     * Creates a definition, for {@link SkeletonDefinitionBuilder} only, which checks the values.
     *
     * @param bones The bones, a parent before its children; copied.
     * @param slots The slots, their bones in the skeleton; copied.
     * @param animations The animations by name, their bones in the skeleton; copied.
     */
    SkeletonDefinition(List<SkeletonBone> bones, List<SkeletonSlot> slots, Map<String, SkeletonAnimation> animations)
    {
        super();

        this.bones = List.copyOf(bones);
        this.slots = List.copyOf(slots);
        parents = new int[bones.size()];
        for (int i = 0; i < parents.length; i++)
        {
            final String parent = this.bones.get(i).parent();
            parents[i] = parent == null ? -1 : boneIndexes.get(parent).intValue();
            boneIndexes.put(this.bones.get(i).name(), Integer.valueOf(i));
        }
        slotBones = new int[slots.size()];
        final Set<ResourceKey> keys = new LinkedHashSet<>();
        for (int i = 0; i < slotBones.length; i++)
        {
            final SkeletonSlot slot = this.slots.get(i);
            slotBones[i] = boneIndexes.get(slot.bone()).intValue();
            slotIndexes.put(slot.name(), Integer.valueOf(i));
            for (final SkeletonPicture picture : slot.attachments().values())
            {
                keys.add(picture.sheet());
            }
        }
        sheets = List.copyOf(keys);
        for (final Map.Entry<String, SkeletonAnimation> entry : animations.entrySet())
        {
            motions.put(entry.getKey(), new SkeletonMotion(entry.getKey(), entry.getValue(), this.bones));
        }
        animationNames = Collections.unmodifiableList(new ArrayList<>(animations.keySet()));
    }

    /**
     * Returns the bones.
     *
     * @return The bones, a parent before its children, unmodifiable.
     */
    public List<SkeletonBone> getBones()
    {
        return bones;
    }

    /**
     * Tells whether the skeleton has a bone.
     *
     * @param name The name of the bone.
     * @return {@code true} if it has.
     */
    public boolean hasBone(String name)
    {
        return boneIndexes.containsKey(name);
    }

    /**
     * Returns the slots.
     *
     * @return The slots, in drawing order, unmodifiable.
     */
    public List<SkeletonSlot> getSlots()
    {
        return slots;
    }

    /**
     * Tells whether the skeleton has a slot.
     *
     * @param name The name of the slot.
     * @return {@code true} if it has.
     */
    public boolean hasSlot(String name)
    {
        return slotIndexes.containsKey(name);
    }

    /**
     * Returns the names of the animations.
     *
     * @return The names, in order, unmodifiable; empty for a skeleton without animation.
     */
    public List<String> getAnimationNames()
    {
        return animationNames;
    }

    /**
     * Tells whether the skeleton has an animation.
     *
     * @param name The name of the animation.
     * @return {@code true} if it has.
     */
    public boolean hasAnimation(String name)
    {
        return motions.containsKey(name);
    }

    /**
     * Returns an animation.
     *
     * @param name The name of the animation.
     * @return The animation.
     * @throws IllegalStateException If the skeleton has no animation of this name (see {@link #hasAnimation(String)}).
     */
    public SkeletonAnimation getAnimation(String name)
    {
        return getMotion(name).getAnimation();
    }

    /**
     * Returns the sheets the pictures are taken from.
     *
     * @return The ids of the sheets, each once, in the order of the slots, unmodifiable.
     */
    public List<ResourceKey> getSheets()
    {
        return sheets;
    }

    /**
     * Returns the number of bones.
     *
     * @return The number of bones, at least one.
     */
    int getBoneCount()
    {
        return parents.length;
    }

    /**
     * Returns a bone.
     *
     * @param index The index of the bone.
     * @return The bone.
     */
    SkeletonBone getBone(int index)
    {
        return bones.get(index);
    }

    /**
     * Returns the index of a bone.
     *
     * @param name The name of the bone.
     * @return The index.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    int getBoneIndex(String name)
    {
        return getIndex(boneIndexes, name, "Bone");
    }

    /**
     * Returns the index of the parent of a bone.
     *
     * @param index The index of the bone.
     * @return The index of its parent, under the one of the bone; {@code -1} for none.
     */
    int getParent(int index)
    {
        return parents[index];
    }

    /**
     * Returns the index of a slot.
     *
     * @param name The name of the slot.
     * @return The index, its rank in the drawing order.
     * @throws IllegalStateException If the skeleton has no slot of this name.
     */
    int getSlotIndex(String name)
    {
        return getIndex(slotIndexes, name, "Slot");
    }

    /**
     * Returns the index of the bone of a slot.
     *
     * @param index The index of the slot.
     * @return The index of the bone.
     */
    int getSlotBone(int index)
    {
        return slotBones[index];
    }

    /**
     * Returns an animation under its name.
     *
     * @param name The name of the animation.
     * @return The animation and its tracks.
     * @throws IllegalStateException If the skeleton has no animation of this name.
     */
    SkeletonMotion getMotion(String name)
    {
        final SkeletonMotion motion = motions.get(name);
        if (motion == null)
        {
            throw new IllegalStateException("Animation not in the skeleton" + COLON + name);
        }
        return motion;
    }
}
