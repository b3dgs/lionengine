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
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that the elbows of a soldier bend as elbows do, at every instant of every animation and for both armies
 * (REQ-SKEL-002, REQ-SKEL-005).
 *
 * <p>
 * Angles are in degrees, counter-clockwise for a soldier that faces right: 0 is an arm that hangs, 90 an arm held
 * forward, 180 an arm held up, about the chest for the upper arm and about the upper arm for the forearm.
 * </p>
 * <ul>
 * <li>An elbow folds the forearm forward, from 0 to {@link #FOLDED}, over an upper arm from {@link #BACK} to 180. The
 * weapon arm is the one before the face: folded, it is not held higher than {@link #FACE}.</li>
 * <li>Only on a chest open to the viewer, the arm is seen from the front and may fold the other way, as far: the weapon
 * arm with its elbow out behind the shoulder, or the far arm that goes across the chest.</li>
 * <li>The weapon of a pose that is held, the end of a windup, the contact, a block, a victory, leaves the fist on the
 * side of the thumb or in line with the forearm: from {@link #WRIST_LOW} to {@link #WRIST_HIGH} from it. Between two of
 * them the forearm rolls, which the picture does not show.</li>
 * </ul>
 */
final class ElbowTest
{
    /** Instants checked in a second. */
    private static final double RATE = 120.0;
    /** Most an elbow folds. */
    private static final double FOLDED = 150.0;
    /** Fold under which an arm reads as straight: it may pass from a side to the other. */
    private static final double STRAIGHT = 47.0;
    /** Farthest behind the back an upper arm goes. */
    private static final double BACK = -80.0;
    /** Highest upper arm of a folded weapon arm that does not go over the face. */
    private static final double FACE = 110.0;
    /** Farthest forward the upper arm of a far arm that goes across the chest. */
    private static final double FRONT = 65.0;
    /** Lowest upper arm held up beside the head, its elbow out. */
    private static final double RAISED = 150.0;
    /** Lowest turn of the weapon about the forearm. */
    private static final double WRIST_LOW = -75.0;
    /** Highest turn of the weapon about the forearm. */
    private static final double WRIST_HIGH = 145.0;
    /** Slack of an angle between two keys. */
    private static final double SLACK = 2.0;
    /** Half a turn. */
    private static final double HALF = 180.0;

    /**
     * Returns every animation of a soldier.
     *
     * @return The names.
     */
    static List<String> animations()
    {
        return new SkeletonLoader(Troupe.createResources()).load(Art.key("soldier")).getAnimationNames();
    }

    /**
     * Brings an angle into a turn.
     *
     * @param angle The angle.
     * @return The same angle, from -180 to 180.
     */
    private static double wrap(double angle)
    {
        return Math.IEEEremainder(angle, 2.0 * HALF);
    }

    /**
     * Tells whether a weapon arm bends as an arm does.
     *
     * @param upper The upper arm about the chest.
     * @param fold The forearm about the upper arm.
     * @param open {@code true} for a chest open to the viewer.
     * @return {@code false} for an elbow on the wrong side.
     */
    private static boolean isNear(double upper, double fold, boolean open)
    {
        final boolean result;
        if (Math.abs(fold) <= STRAIGHT)
        {
            result = true;
        }
        else if (fold > 0.0)
        {
            result = fold <= FOLDED && upper >= BACK && upper <= FACE;
        }
        else
        {
            result = open && fold >= -FOLDED && (upper <= 0.0 || upper >= RAISED);
        }
        return result;
    }

    /**
     * Tells whether a far arm bends as an arm does.
     *
     * @param upper The upper arm about the chest.
     * @param fold The forearm about the upper arm.
     * @param open {@code true} for a chest open to the viewer.
     * @return {@code false} for an elbow on the wrong side.
     */
    private static boolean isFar(double upper, double fold, boolean open)
    {
        final boolean forward = fold >= -SLACK && fold <= FOLDED && upper >= BACK;
        final boolean across = open && fold >= -FOLDED && upper >= BACK && upper <= FRONT;
        return forward || across || open && Math.abs(fold) <= STRAIGHT;
    }

    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), new RecordingBackend());
    /** Soldier. */
    private final Figure figure = new Figure(art);

    /**
     * Creates the test.
     */
    ElbowTest()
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
     * Returns the angle of a bone about another.
     *
     * @param bone The bone.
     * @param about The other bone.
     * @return The angle, from -180 to 180, the same for both armies.
     */
    private double angle(String bone, String about)
    {
        final Skeleton skeleton = figure.getSkeleton();
        final double angle = skeleton.getBoneRotation(bone) - skeleton.getBoneRotation(about);
        return wrap(skeleton.isMirrored() ? -angle : angle);
    }

    /**
     * Notes what is wrong with the arms of the pose shown.
     *
     * @param where The time and the army, for the messages.
     * @param cut {@code true} for a soldier whose weapon arm is gone.
     * @param wrong The defects, completed.
     */
    private void check(String where, boolean cut, List<String> wrong)
    {
        final boolean open = Turn.of(figure.getSkeleton()) == Turn.OPEN;
        final double near = angle("upper-arm-near", Bones.TORSO);
        final double nearFold = angle(Bones.FOREARM, "upper-arm-near");
        final double far = angle(Dress.FAR_ARM, Bones.TORSO);
        final double farFold = angle(Dress.FAR_FOREARM, Dress.FAR_ARM);
        if (!cut && !isNear(near, nearFold, open))
        {
            wrong.add(String.format(Locale.ROOT, "%s: weapon arm at %.0f folded %.0f", where, near, nearFold));
        }
        if (!isFar(far, farFold, open))
        {
            wrong.add(String.format(Locale.ROOT, "%s: far arm at %.0f folded %.0f", where, far, farFold));
        }
    }

    /**
     * Every instant of every animation bends the elbows as elbows do.
     *
     * @param name The animation.
     */
    @ParameterizedTest
    @MethodSource("animations")
    void testAnimation(String name)
    {
        final List<String> wrong = new ArrayList<>();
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
                check(String.format(Locale.ROOT, "%.3f %s", i / RATE, side), Cut.ARM.getFall().equals(name), wrong);
            }
        }
        assertEquals(List.of(), wrong, name);
    }

    /**
     * Checks the weapon in the fist of a pose that is held.
     *
     * @param name The animation.
     * @param seconds Its time.
     */
    private void hold(String name, double seconds)
    {
        figure.getSkeleton().getBase().setSpeed(0.0);
        figure.getSkeleton().getBase().play(name);
        figure.getSkeleton().getBase().setTime(seconds);
        figure.pose(0.0);
        final double wrist = wrap(angle(Bones.WEAPON_HAND, Bones.FOREARM) + HALF);
        assertTrue(wrist >= WRIST_LOW && wrist <= WRIST_HIGH, name + " at " + seconds + ": " + wrist);
    }

    /**
     * The weapon follows the forearm in the poses that are held.
     *
     * @param stance The grip.
     */
    @ParameterizedTest
    @EnumSource(Stance.class)
    void testWrist(Stance stance)
    {
        figure.enter(Side.LEFT, Loadout.DEFAULT);
        hold(stance.getStand(), 0.0);
        hold(stance.getExhausted(), 0.0);
        for (final double seconds : new double[]
        {
            0.0, 0.18, 0.9
        })
        {
            hold(stance.getVictory(), seconds);
        }
        for (final Zone zone : Zone.values())
        {
            for (final double seconds : new double[]
            {
                Posture.BACK, Posture.CONTACT, Posture.THROUGH
            })
            {
                hold(stance.getAttack(zone, false), seconds);
                hold(stance.getAttack(zone, true), seconds);
            }
            hold(stance.getGuard(zone, false), 0.14);
            hold(stance.getGuard(zone, true), 0.14);
        }
    }
}
