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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that a soldier wears its loadout, slot by slot (REQ-SKEL-005).
 */
final class DressTest
{
    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), new RecordingBackend());
    /** Soldier. */
    private final Skeleton skeleton = art.createSkeleton();

    /**
     * Creates the test.
     */
    DressTest()
    {
        super();
    }

    /**
     * Releases the files.
     */
    @AfterEach
    void release()
    {
        art.release();
    }

    /**
     * Checks what slots show.
     *
     * @param expected What they show.
     * @param slots The slots.
     */
    private void check(String expected, List<String> slots)
    {
        for (final String slot : slots)
        {
            assertEquals(expected, skeleton.getAttachment(slot), slot);
        }
    }

    /**
     * Each piece of armor covers its own slots, in its own grade.
     */
    @Test
    void testArmor()
    {
        Dress.dress(skeleton,
                    new Loadout(Weapon.AXE,
                                true,
                                ArmorGrade.PLATE,
                                ArmorGrade.LEATHER,
                                ArmorGrade.NONE,
                                ArmorGrade.PLATE));

        check("plate", List.of("head", "forearm-near", "fist-near", "forearm-far-behind", "forearm-far-before", "fist-far"));
        check("leather", List.of("torso-open", "torso-side", "torso-closed", "hips", "panel-front", "panel-back", "upper-arm-near"));
        check("leather", List.of("upper-arm-far-behind", "upper-arm-far-before"));
        check("none", List.of("thigh-near", "shin-near", "foot-near", "thigh-far", "shin-far", "foot-far"));
        check("axe", List.of("weapon"));
        check("held", List.of("shield-behind", "shield-before"));
        assertFalse(skeleton.isSlotVisible(Dress.FIST));
    }

    /**
     * Each weapon has its picture, and a soldier without a shield shows its fist.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource(Weapon.class)
    void testWeapon(Weapon weapon)
    {
        Dress.dress(skeleton, Loadout.of(weapon, false, ArmorGrade.NONE));

        assertEquals(weapon.name().toLowerCase(Locale.ROOT), skeleton.getAttachment(Dress.WEAPON));
        assertNull(Dress.getShield(skeleton));
        assertTrue(skeleton.isSlotVisible(Dress.FIST));
    }

    /**
     * A body dressed again is whole.
     *
     * @param cut What was cut.
     */
    @ParameterizedTest
    @EnumSource(Cut.class)
    void testHeal(Cut cut)
    {
        Dress.dress(skeleton, Loadout.DEFAULT);
        cut.open(skeleton);
        for (final String slot : cut.getSlots())
        {
            assertFalse(skeleton.isSlotVisible(slot), slot);
        }

        Dress.dress(skeleton, Loadout.DEFAULT);

        for (final String slot : cut.getSlots())
        {
            assertTrue(skeleton.isSlotVisible(slot), slot);
        }
        check(null, List.of("wound-neck", "wound-elbow", "wound-knee"));
    }
}
