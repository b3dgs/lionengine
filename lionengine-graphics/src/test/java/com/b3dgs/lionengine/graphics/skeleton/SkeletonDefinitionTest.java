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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.AnimationLoop;

/**
 * Tests of {@link SkeletonDefinition} and of its {@link SkeletonDefinitionBuilder}: what it gives back, and each
 * refusal (REQ-SKEL-001, REQ-SKEL-002).
 */
final class SkeletonDefinitionTest
{
    /** An animation of the bone {@code b}. */
    private static final SkeletonAnimation WAVE = new SkeletonAnimationBuilder(1.0, AnimationLoop.LOOP).bone("b")
                                                                                                       .key(0.0)
                                                                                                       .build();

    /**
     * A definition gives its bones, its slots, its animations and its sheets in order, each sheet once.
     */
    @Test
    void testValues()
    {
        final SkeletonDefinition definition = SkeletonFixture.figure()
                                                             .slot(SkeletonFixture.gear("c", true))
                                                             .animation("wave", WAVE)
                                                             .animation("again", WAVE)
                                                             .build();

        assertEquals(List.of("a", "b", "c"), definition.getBones().stream().map(SkeletonBone::name).toList());
        assertEquals(List.of("back", "middle", "front", "gear"),
                     definition.getSlots().stream().map(SkeletonSlot::name).toList());
        assertEquals(List.of("wave", "again"), definition.getAnimationNames());
        assertEquals(List.of(SkeletonFixture.PARTS, SkeletonFixture.GEAR), definition.getSheets());
        assertSame(WAVE, definition.getAnimation("wave"));
        assertTrue(definition.hasBone("a"));
        assertFalse(definition.hasBone("d"));
        assertTrue(definition.hasSlot("gear"));
        assertFalse(definition.hasSlot("a"));
        assertTrue(definition.hasAnimation("again"));
        assertFalse(definition.hasAnimation("run"));
        assertEquals("Animation not in the skeleton: run",
                     assertThrows(IllegalStateException.class, () -> definition.getAnimation("run")).getMessage());
    }

    /**
     * What a builder adds after a definition does not change it.
     */
    @Test
    void testBuildTwice()
    {
        final SkeletonDefinitionBuilder builder = SkeletonFixture.chain();
        final SkeletonDefinition definition = builder.build();
        final SkeletonDefinition larger = builder.bone(new SkeletonBone("d", null, 0.0, 0.0, 0.0)).build();

        assertEquals(3, definition.getBones().size());
        assertEquals(4, larger.getBones().size());
        assertEquals(List.of(), definition.getSlots());
        assertEquals(List.of(), definition.getAnimationNames());
    }

    /**
     * A bone given twice or before its parent, a slot given twice or on a bone that is not there, an animation given
     * twice or that moves a bone that is not there, and a skeleton without bone, are refused and change nothing.
     */
    @Test
    void testRefused()
    {
        final SkeletonDefinitionBuilder builder = SkeletonFixture.figure().animation("wave", WAVE);
        final SkeletonBone twice = new SkeletonBone("a", null, 0.0, 0.0, 0.0);
        final SkeletonBone orphan = new SkeletonBone("e", "d", 0.0, 0.0, 0.0);
        final SkeletonBone itself = new SkeletonBone("e", "e", 0.0, 0.0, 0.0);
        final SkeletonPicture picture = new SkeletonPicture(SkeletonFixture.PARTS, 0);
        final SkeletonSlot slotTwice = new SkeletonSlot("back", "a", picture);
        final SkeletonSlot lost = new SkeletonSlot("lost", "d", picture);
        final SkeletonAnimationBuilder keys = new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE);
        final SkeletonAnimation other = keys.bone("d").key(0.0).build();
        final SkeletonDefinitionBuilder none = new SkeletonDefinitionBuilder();

        assertEquals("Bone already declared: a",
                     assertThrows(IllegalArgumentException.class, () -> builder.bone(twice)).getMessage());
        assertEquals("Bone not declared before: d",
                     assertThrows(IllegalArgumentException.class, () -> builder.bone(orphan)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.bone(itself));
        assertThrows(IllegalArgumentException.class, () -> builder.bone(null));
        assertEquals("Slot already declared: back",
                     assertThrows(IllegalArgumentException.class, () -> builder.slot(slotTwice)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.slot(lost));
        assertThrows(IllegalArgumentException.class, () -> builder.slot(null));
        assertEquals("Animation already declared: wave",
                     assertThrows(IllegalArgumentException.class, () -> builder.animation("wave", WAVE)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.animation("", WAVE));
        assertThrows(IllegalArgumentException.class, () -> builder.animation("other", null));
        assertThrows(IllegalArgumentException.class, () -> builder.animation("other", other));
        assertThrows(IllegalStateException.class, none::build);
        assertEquals(3, builder.build().getBones().size());
        assertEquals(3, builder.build().getSlots().size());
        assertEquals(List.of("wave"), builder.build().getAnimationNames());
    }
}
