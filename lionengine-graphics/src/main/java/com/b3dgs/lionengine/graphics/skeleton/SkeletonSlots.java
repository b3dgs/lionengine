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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What the slots of a figure show: the attachment of each, and the slots the game hides (REQ-SKEL-005, ADR-0501).
 */
final class SkeletonSlots
{
    /** Separator of a message and its value. */
    private static final String COLON = ": ";

    /** The slots of the skeleton, for the messages. */
    private final List<SkeletonSlot> slots;
    /** The attachments of each slot by name. */
    private final List<Map<String, SlotPicture>> pictures = new ArrayList<>();
    /** Every attachment. */
    private final SlotPicture[] all;
    /** The attachment each slot shows, {@code null} for none. */
    private final SlotPicture[] current;
    /** The slots the game hides. */
    private final boolean[] hidden;

    /**
     * Finds the pictures of a skeleton.
     *
     * @param slots The slots.
     * @param sheets The sheets.
     * @throws IllegalArgumentException If a frame is not a cell of its sheet.
     * @throws IllegalStateException If a sheet is not in the group.
     */
    SkeletonSlots(List<SkeletonSlot> slots, SheetGroup sheets)
    {
        super();

        this.slots = slots;
        current = new SlotPicture[slots.size()];
        hidden = new boolean[current.length];
        final List<SlotPicture> list = new ArrayList<>();
        for (int i = 0; i < current.length; i++)
        {
            final SkeletonSlot slot = slots.get(i);
            final Map<String, SlotPicture> found = new LinkedHashMap<>();
            for (final Map.Entry<String, SkeletonPicture> entry : slot.attachments().entrySet())
            {
                found.put(entry.getKey(), new SlotPicture(entry.getKey(), entry.getValue(), sheets));
            }
            pictures.add(found);
            list.addAll(found.values());
            if (!slot.empty())
            {
                current[i] = found.values().iterator().next();
            }
        }
        all = list.toArray(new SlotPicture[0]);
    }

    /**
     * Returns the number of slots.
     *
     * @return The number of slots.
     */
    int size()
    {
        return current.length;
    }

    /**
     * Returns the attachment a slot shows.
     *
     * @param slot The index of the slot.
     * @return The attachment, {@code null} for none.
     */
    SlotPicture get(int slot)
    {
        return current[slot];
    }

    /**
     * Sets the attachment a slot shows.
     *
     * @param slot The index of the slot.
     * @param name The name of the attachment, {@code null} for none.
     * @throws IllegalStateException If the slot has no attachment of this name; nothing is changed.
     */
    void set(int slot, String name)
    {
        SlotPicture picture = null;
        if (name != null)
        {
            picture = pictures.get(slot).get(name);
            if (picture == null)
            {
                throw new IllegalStateException("Attachment not in the slot " + slots.get(slot).name() + COLON + name);
            }
        }
        current[slot] = picture;
    }

    /**
     * Hides a slot or shows it again.
     *
     * @param slot The index of the slot.
     * @param visible {@code false} to hide it.
     */
    void setVisible(int slot, boolean visible)
    {
        hidden[slot] = !visible;
    }

    /**
     * Tells whether a slot has something to show.
     *
     * @param slot The index of the slot.
     * @return {@code true} if it is not hidden and has an attachment.
     */
    boolean isShown(int slot)
    {
        return !hidden[slot] && current[slot] != null;
    }

    /**
     * Draws the pictures of a sheet from another image.
     *
     * @param sheet The id of the sheet.
     * @param variant The image, {@code null} for the one of the sheet.
     * @throws IllegalArgumentException If the image is not of the size of the one of the sheet; nothing is changed.
     * @throws IllegalStateException If no attachment is of this sheet, or an image is released; nothing is changed.
     */
    void setVariant(ResourceKey sheet, Image variant)
    {
        final SlotPicture first = find(sheet);
        if (variant != null)
        {
            checkSize(first.getSheet().getImage(), variant);
        }
        for (int i = 0; i < all.length; i++)
        {
            if (all[i].getSheet() == first.getSheet())
            {
                all[i].setVariant(variant);
            }
        }
    }

    /**
     * Returns an attachment of a sheet.
     *
     * @param sheet The id of the sheet.
     * @return The first attachment of this sheet.
     * @throws IllegalStateException If there is none.
     */
    private SlotPicture find(ResourceKey sheet)
    {
        int index = 0;
        while (index < all.length && !all[index].getSheet().getId().equals(sheet))
        {
            index++;
        }
        if (index == all.length)
        {
            throw new IllegalStateException("Sheet not in the skeleton: " + sheet);
        }
        return all[index];
    }

    /**
     * Checks that a variant is laid out as the image of its sheet.
     *
     * @param image The image of the sheet.
     * @param variant The variant.
     * @throws IllegalArgumentException If the sizes differ.
     */
    private static void checkSize(Image image, Image variant)
    {
        if (variant.getWidth() != image.getWidth() || variant.getHeight() != image.getHeight())
        {
            throw new IllegalArgumentException("Variant not of the size of the image "
                                               + image.getKey()
                                               + COLON
                                               + variant.getWidth()
                                               + "x"
                                               + variant.getHeight());
        }
    }
}
