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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.b3dgs.lionengine.Checks;

/**
 * A slot of a skeleton: a place in the drawing order that shows one picture on a bone, chosen among its named
 * attachments (REQ-SKEL-001, ADR-0501).
 *
 * <p>
 * The slots are drawn in the order they are declared, the first behind the others. A slot shows its first attachment
 * until the game chooses another, or nothing when it is declared empty: a piece of gear the game puts on. Immutable and
 * thread-safe; the map is copied, its order kept.
 * </p>
 *
 * @param name The name of the slot, unique in its skeleton (never {@code null} nor empty).
 * @param bone The name of the bone the slot follows, declared before (never {@code null} nor empty).
 * @param attachments The pictures by name, at least one, in order (never {@code null}); unmodifiable once read.
 * @param empty {@code true} for a slot that shows nothing at first, {@code false} for its first attachment.
 * @since 11.0.0
 */
public record SkeletonSlot(String name, String bone, Map<String, SkeletonPicture> attachments, boolean empty)
{
    /**
     * Copies the attachments.
     *
     * @param attachments The attachments.
     * @return The copy, in the same order, unmodifiable.
     * @throws IllegalArgumentException If there is none, or a name or a picture is missing.
     */
    private static Map<String, SkeletonPicture> copy(Map<String, SkeletonPicture> attachments)
    {
        Checks.notNull(attachments, "Attachments");
        if (attachments.isEmpty())
        {
            throw new IllegalArgumentException("Attachments must not be empty");
        }
        final Map<String, SkeletonPicture> copy = new LinkedHashMap<>();
        for (final Map.Entry<String, SkeletonPicture> entry : attachments.entrySet())
        {
            SkeletonNames.check(entry.getKey(), "Attachment name");
            copy.put(entry.getKey(), Checks.notNull(entry.getValue(), "Attachment"));
        }
        return Collections.unmodifiableMap(copy);
    }

    /**
     * Creates a slot.
     *
     * @param name The name of the slot, unique in its skeleton (never {@code null} nor empty).
     * @param bone The name of the bone the slot follows, declared before (never {@code null} nor empty).
     * @param attachments The pictures by name, at least one, in order; copied (never {@code null}).
     * @param empty {@code true} for a slot that shows nothing at first, {@code false} for its first attachment.
     * @throws IllegalArgumentException If a name is {@code null} or empty, there is no attachment, or one is
     *             {@code null}.
     */
    public SkeletonSlot
    {
        SkeletonNames.check(name, "Slot name");
        SkeletonNames.check(bone, "Bone name");
        attachments = copy(attachments);
    }

    /**
     * Creates a slot that shows one picture at all times, its only attachment, named as the slot.
     *
     * @param name The name of the slot and of its attachment (never {@code null} nor empty).
     * @param bone The name of the bone the slot follows (never {@code null} nor empty).
     * @param picture The picture (never {@code null}).
     * @throws IllegalArgumentException If a name is {@code null} or empty, or the picture is {@code null}.
     */
    public SkeletonSlot(String name, String bone, SkeletonPicture picture)
    {
        this(name, bone, Collections.singletonMap(name, picture), false);
    }
}
