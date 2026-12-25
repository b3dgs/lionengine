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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonDefinition;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonSlot;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that the arms of a soldier stay on their side of its body in every animation: the shoulders turn with the
 * chest, the picture of the chest follows, and the arm of the far side is drawn behind the chest unless the chest is
 * open (REQ-SKEL-002, REQ-SKEL-005).
 */
final class TurnTest
{
    /** Instants checked in a second. */
    private static final double RATE = 120.0;
    /** Farthest a shoulder is from the middle of the chest, in pixels. */
    private static final double SHOULDER = 11.0;
    /** Farthest a joint strays from its pose between two keys, in pixels. */
    private static final double STRAY = 0.5;
    /** Length of an arm, in pixels. */
    private static final double ARM = 40.0;
    /** Half the depth of the chest seen from its side, in pixels. */
    private static final double CHEST = 13.0;
    /** Upper arm of the weapon side. */
    private static final String NEAR = "upper-arm-near";

    /**
     * Returns the skeleton of the soldiers.
     *
     * @return The definition.
     */
    private static SkeletonDefinition load()
    {
        return new SkeletonLoader(Troupe.createResources()).load(Art.key("soldier"));
    }

    /**
     * Returns every animation of a soldier.
     *
     * @return The names.
     */
    static List<String> animations()
    {
        return load().getAnimationNames();
    }

    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), new RecordingBackend());
    /** Soldier. */
    private final Figure figure = new Figure(art);

    /**
     * Creates the test.
     */
    TurnTest()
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
     * Returns the place of a joint along the chest, to the front, from its middle.
     *
     * @param bone The bone.
     * @return The place, in pixels.
     */
    private double across(String bone)
    {
        final Skeleton skeleton = figure.getSkeleton();
        final double angle = Math.toRadians(skeleton.getBoneRotation(Bones.TORSO));
        final double x = skeleton.getBoneX(bone) - skeleton.getBoneX(Bones.TORSO);
        final double y = skeleton.getBoneY(bone) - skeleton.getBoneY(Bones.TORSO);
        final double along = x * Math.cos(angle) - y * Math.sin(angle);
        return skeleton.isMirrored() ? -along : along;
    }

    /**
     * Returns the distance between two joints.
     *
     * @param first The first bone.
     * @param last The last bone.
     * @return The distance, in pixels.
     */
    private double distance(String first, String last)
    {
        final Skeleton skeleton = figure.getSkeleton();
        return Math.hypot(skeleton.getBoneX(last) - skeleton.getBoneX(first),
                          skeleton.getBoneY(last) - skeleton.getBoneY(first));
    }

    /**
     * Checks the pose shown.
     *
     * @param where The animation and its time, for the messages.
     * @param wound {@code true} for a soldier whose weapon arm is gone, which holds its stump.
     * @return The side of the chest.
     */
    private Turn check(String where, boolean wound)
    {
        final Skeleton skeleton = figure.getSkeleton();
        final double near = across(NEAR);
        final double far = across(Dress.FAR_ARM);
        // The two shoulders face each other over the spine.
        assertEquals(0.0, near + far, STRAY, where);
        assertTrue(Math.abs(near) <= SHOULDER + STRAY, where);
        // An arm is never longer than it is.
        assertTrue(distance(NEAR, Bones.WEAPON_HAND) <= ARM + STRAY, where);
        assertTrue(distance(Dress.FAR_ARM, Bones.SHIELD_HAND) <= ARM + STRAY, where);

        final Turn turn = Turn.of(skeleton);
        // The picture of the chest is the one of its shoulders.
        assertTrue(near < STRAY - 0.6 * SHOULDER || turn != Turn.OPEN, where + " " + near);
        assertTrue(near > 0.3 * SHOULDER - STRAY || turn != Turn.CLOSED, where + " " + near);
        assertTrue(Math.abs(near) < 0.6 * SHOULDER + STRAY || turn != Turn.SIDE, where + " " + near);
        // Only one torso and one far arm are seen, on the side the turn says.
        for (final Turn other : Turn.values())
        {
            assertEquals(other == turn, skeleton.isSlotVisible(other.getTorso()), where);
        }
        for (final String slot : List.of(Dress.FAR_ARM, Dress.FAR_FOREARM, Dress.SHIELD))
        {
            assertEquals(turn == Turn.OPEN, skeleton.isSlotVisible(slot + Dress.BEFORE), where);
            assertEquals(turn != Turn.OPEN, skeleton.isSlotVisible(slot + Dress.BEHIND), where);
        }
        // A far hand that the chest does not show before it is not drawn back behind the body: it is ahead of it.
        final double hand = across(Bones.SHIELD_HAND);
        assertTrue(wound || turn == Turn.OPEN || hand > -CHEST, where + " far hand at " + hand);
        return turn;
    }

    /**
     * Every instant of every animation keeps the arms on their side of the body, for both armies.
     *
     * @param name The animation.
     */
    @ParameterizedTest
    @MethodSource("animations")
    void testAnimation(String name)
    {
        for (final Side side : Side.values())
        {
            figure.enter(side, Loadout.of(Weapon.SWORD, true, ArmorGrade.PLATE));
            figure.getSkeleton().getBase().setSpeed(0.0);
            figure.getSkeleton().getBase().play(name);
            final int steps = (int) (art.getDuration(name) * RATE);
            for (int i = 0; i <= steps; i++)
            {
                figure.getSkeleton().getBase().setTime(i / RATE);
                figure.pose(0.0);
                check(name + " at " + i / RATE + " " + side, Cut.ARM.getFall().equals(name));
            }
        }
    }

    /**
     * An attack opens the chest while the weapon is behind, and closes it when the weapon goes through.
     *
     * @param stance The grip.
     */
    @ParameterizedTest
    @EnumSource(Stance.class)
    void testAttack(Stance stance)
    {
        final List<String> names = new ArrayList<>();
        for (final Zone zone : Zone.values())
        {
            names.add(stance.getAttack(zone, false));
            names.add(stance.getAttack(zone, true));
        }
        figure.enter(Side.LEFT, Loadout.DEFAULT);
        for (final String name : names)
        {
            assertEquals(Turn.SIDE, turn(name, 0.0), name);
            assertEquals(Turn.OPEN, turn(name, Posture.BACK), name);
            assertEquals(Turn.CLOSED, turn(name, Posture.CONTACT), name);
            assertEquals(Turn.CLOSED, turn(name, Posture.THROUGH), name);
            assertTrue(across(NEAR) > across(Dress.FAR_ARM), name);
        }
    }

    /**
     * Poses the soldier.
     *
     * @param name The animation.
     * @param seconds Its time.
     * @return The side of the chest.
     */
    private Turn turn(String name, double seconds)
    {
        figure.getSkeleton().getBase().setSpeed(0.0);
        figure.getSkeleton().getBase().play(name);
        figure.getSkeleton().getBase().setTime(seconds);
        figure.pose(0.0);
        return check(name + " at " + seconds, false);
    }

    /**
     * The slots of the far arm behind the chest are drawn before every torso, those before it after, and the arm of the
     * weapon after them all.
     */
    @Test
    void testOrder()
    {
        final List<String> slots = load().getSlots().stream().map(SkeletonSlot::name).toList();
        final Set<Integer> torsos = new HashSet<>();
        for (final Turn turn : Turn.values())
        {
            torsos.add(slots.indexOf(turn.getTorso()));
        }
        for (final int torso : torsos)
        {
            for (final String slot : List.of(Dress.FAR_ARM, Dress.FAR_FOREARM, Dress.SHIELD))
            {
                assertTrue(slots.indexOf(slot + Dress.BEHIND) >= 0 && slots.indexOf(slot + Dress.BEHIND) < torso, slot);
                assertTrue(slots.indexOf(slot + Dress.BEFORE) > torso, slot);
            }
            assertTrue(slots.indexOf(NEAR) > torso);
        }
        assertEquals(3, torsos.size());
        assertTrue(Turn.OPEN.isBefore());
    }
}
