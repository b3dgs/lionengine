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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of {@link SkeletonSlot}: the copy and the order of its attachments, the short form and the refusals
 * (REQ-SKEL-001).
 */
final class SkeletonSlotTest
{
    /** A picture. */
    private static final SkeletonPicture PICTURE = new SkeletonPicture(new ResourceKey("sheets/parts.json"), 0);
    /** A name. */
    private static final String ARM = "arm";

    /**
     * The attachments are copied in their order, and cannot be changed after.
     */
    @Test
    void testAttachments()
    {
        final Map<String, SkeletonPicture> given = new LinkedHashMap<>();
        given.put("plate", PICTURE);
        given.put("leather", PICTURE);
        given.put("chain", PICTURE);
        final SkeletonSlot slot = new SkeletonSlot("sleeve", ARM, given, true);
        given.clear();
        final Map<String, SkeletonPicture> attachments = slot.attachments();

        assertEquals(List.of("plate", "leather", "chain"), List.copyOf(attachments.keySet()));
        assertThrows(UnsupportedOperationException.class, attachments::clear);
    }

    /**
     * The short form is a slot with one attachment of its name, shown at first.
     */
    @Test
    void testShort()
    {
        final SkeletonSlot slot = new SkeletonSlot("hand", ARM, PICTURE);

        assertEquals("hand", slot.name());
        assertEquals(ARM, slot.bone());
        assertEquals(Map.of("hand", PICTURE), slot.attachments());
        assertFalse(slot.empty());
    }

    /**
     * A name or a picture that is missing, and a slot without attachment, are refused.
     */
    @Test
    void testRefused()
    {
        final Map<String, SkeletonPicture> one = Map.of(ARM, PICTURE);
        final Map<String, SkeletonPicture> none = Map.of();
        final Map<String, SkeletonPicture> unnamed = Map.of("", PICTURE);
        final Map<String, SkeletonPicture> missing = new HashMap<>();
        missing.put(ARM, null);

        assertThrows(IllegalArgumentException.class, () -> new SkeletonSlot(null, ARM, one, false));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonSlot(ARM, "", one, false));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonSlot(ARM, ARM, null, false));
        assertEquals("Attachments must not be empty",
                     assertThrows(IllegalArgumentException.class, () -> new SkeletonSlot(ARM, ARM, none, false))
                             .getMessage());
        assertThrows(IllegalArgumentException.class, () -> new SkeletonSlot(ARM, ARM, unnamed, false));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonSlot(ARM, ARM, missing, false));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonSlot(null, ARM, PICTURE));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonSlot(ARM, ARM, null));
    }
}
