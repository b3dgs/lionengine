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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Checks;

/**
 * Builds a {@link SkeletonDefinition} in code: the bones, a parent before its children, the slots from the back to the
 * front, then the animations (REQ-SKEL-001, REQ-SKEL-002, ADR-0501).
 *
 * <p>
 * Each call checks what it adds against what is there, and changes nothing when it is refused. {@link #build()} returns
 * an immutable definition; the builder can go on for another one. One thread at a time; not meant for a per-frame path.
 * </p>
 *
 * @since 11.0.0
 */
public final class SkeletonDefinitionBuilder
{
    /** Message of a bone that is not in the skeleton. */
    static final String ERROR_BONE = "Bone not declared before: ";

    /** The bones. */
    private final List<SkeletonBone> bones = new ArrayList<>();
    /** The names of the bones. */
    private final Set<String> boneNames = new HashSet<>();
    /** The slots. */
    private final List<SkeletonSlot> slots = new ArrayList<>();
    /** The names of the slots. */
    private final Set<String> slotNames = new HashSet<>();
    /** The animations by name. */
    private final Map<String, SkeletonAnimation> animations = new LinkedHashMap<>();

    /**
     * Starts a definition without bone.
     */
    public SkeletonDefinitionBuilder()
    {
        super();
    }

    /**
     * Adds a bone.
     *
     * @param bone The bone, its parent added before (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the bone is {@code null}, its name is already the one of a bone, or its
     *             parent was not added.
     */
    public SkeletonDefinitionBuilder bone(SkeletonBone bone)
    {
        Checks.notNull(bone, "Bone");
        if (hasBone(bone.name()))
        {
            throw new IllegalArgumentException("Bone already declared: " + bone.name());
        }
        if (bone.parent() != null)
        {
            checkBone(bone.parent());
        }
        bones.add(bone);
        boneNames.add(bone.name());
        return this;
    }

    /**
     * Adds a slot, drawn over those added before.
     *
     * @param slot The slot, its bone added before (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the slot is {@code null}, its name is already the one of a slot, or its bone
     *             was not added.
     */
    public SkeletonDefinitionBuilder slot(SkeletonSlot slot)
    {
        Checks.notNull(slot, "Slot");
        if (hasSlot(slot.name()))
        {
            throw new IllegalArgumentException("Slot already declared: " + slot.name());
        }
        checkBone(slot.bone());
        slots.add(slot);
        slotNames.add(slot.name());
        return this;
    }

    /**
     * Adds an animation.
     *
     * @param name The name of the animation (never {@code null} nor empty).
     * @param animation The animation, the bones it moves added before (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the name is {@code null}, empty or already the one of an animation, the
     *             animation is {@code null}, or a bone it moves was not added.
     */
    public SkeletonDefinitionBuilder animation(String name, SkeletonAnimation animation)
    {
        SkeletonNames.check(name, "Animation name");
        Checks.notNull(animation, "Animation");
        if (animations.containsKey(name))
        {
            throw new IllegalArgumentException("Animation already declared: " + name);
        }
        for (final String bone : animation.getBones())
        {
            checkBone(bone);
        }
        animations.put(name, animation);
        return this;
    }

    /**
     * Builds the definition.
     *
     * @return The definition.
     * @throws IllegalStateException If no bone was added.
     */
    public SkeletonDefinition build()
    {
        if (bones.isEmpty())
        {
            throw new IllegalStateException("Skeleton without bone");
        }
        return new SkeletonDefinition(bones, slots, animations);
    }

    /**
     * Tells whether a bone was added.
     *
     * @param name The name of the bone.
     * @return {@code true} if added.
     */
    boolean hasBone(String name)
    {
        return boneNames.contains(name);
    }

    /**
     * Tells whether a slot was added.
     *
     * @param name The name of the slot.
     * @return {@code true} if added.
     */
    boolean hasSlot(String name)
    {
        return slotNames.contains(name);
    }

    /**
     * Checks that a bone was added.
     *
     * @param name The name of the bone.
     * @throws IllegalArgumentException If it was not.
     */
    private void checkBone(String name)
    {
        if (!hasBone(name))
        {
            throw new IllegalArgumentException(ERROR_BONE + name);
        }
    }
}
