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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.graphics.AnimationLoop;

/**
 * Tests of {@link SkeletonAnimation} and of its {@link SkeletonAnimationBuilder}: the values between the keys, the way
 * of a rotation, the time of each loop mode, and the refusals (REQ-SKEL-002).
 */
final class SkeletonAnimationTest
{
    /** A bone. */
    private static final String ARM = "arm";

    /**
     * Returns the values of the arm.
     *
     * @param animation The animation.
     * @param time The time, in seconds.
     * @return The rotation, the move and the scale.
     */
    private static double[] read(SkeletonAnimation animation, double time)
    {
        return SkeletonFixture.read(animation.getTrack(ARM), time);
    }

    /**
     * Returns the rotation of the arm in the middle of two keys one second apart.
     *
     * @param from The rotation of the first key.
     * @param to The rotation of the second key.
     * @param turn The way.
     * @return The rotation, in degrees.
     */
    private static double getMiddle(double from, double to, SkeletonTurn turn)
    {
        final SkeletonAnimation animation = new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE).bone(ARM)
                                                                                                 .key(0.0)
                                                                                                 .rotation(from)
                                                                                                 .turn(turn)
                                                                                                 .key(1.0)
                                                                                                 .rotation(to)
                                                                                                 .build();
        return read(animation, 0.5)[0];
    }

    /**
     * An animation keeps its duration, its loop mode and its bones in order; the builder goes on without changing it.
     */
    @Test
    void testValues()
    {
        final SkeletonAnimationBuilder builder = new SkeletonAnimationBuilder(0.75, AnimationLoop.PING_PONG).bone("leg")
                                                                                                            .key(0.0)
                                                                                                            .bone(ARM)
                                                                                                            .key(0.5);
        final SkeletonAnimation animation = builder.build();
        final SkeletonAnimation longer = builder.bone("head").key(0.0).build();

        assertEquals(0.75, animation.getDuration());
        assertEquals(AnimationLoop.PING_PONG, animation.getLoop());
        assertEquals(List.of("leg", ARM), animation.getBones());
        assertEquals(List.of("leg", ARM, "head"), longer.getBones());
        assertEquals(List.of(), new SkeletonAnimationBuilder(1.0, AnimationLoop.LOOP).build().getBones());
    }

    /**
     * Every value goes from a key to the next one along the easing of the first; before the first key and after the
     * last one the bone keeps their values. The numbers are computed by hand: a quarter of the way of
     * {@link Easing#QUAD_IN} is a sixteenth.
     */
    @Test
    void testKeys()
    {
        final SkeletonAnimation animation = new SkeletonAnimationBuilder(4.0, AnimationLoop.ONCE).bone(ARM)
                                                                                                 .key(1.0)
                                                                                                 .rotation(16.0)
                                                                                                 .move(1.0, 2.0)
                                                                                                 .easing(Easing.QUAD_IN)
                                                                                                 .key(3.0)
                                                                                                 .rotation(32.0)
                                                                                                 .move(17.0, -14.0)
                                                                                                 .scale(2.0, 0.0)
                                                                                                 .build();

        assertArrayEquals(new double[]
        {
            16.0, 1.0, 2.0, 1.0, 1.0
        }, read(animation, 0.0));
        assertArrayEquals(new double[]
        {
            16.0, 1.0, 2.0, 1.0, 1.0
        }, read(animation, 1.0));
        assertArrayEquals(new double[]
        {
            17.0, 2.0, 1.0, 1.0625, 0.9375
        }, read(animation, 1.5));
        assertArrayEquals(new double[]
        {
            32.0, 17.0, -14.0, 2.0, 0.0
        }, read(animation, 3.0));
        assertArrayEquals(new double[]
        {
            32.0, 17.0, -14.0, 2.0, 0.0
        }, read(animation, 4.0));
    }

    /**
     * A scale brought under zero by an easing that overshoots is zero; a move and a rotation do overshoot.
     */
    @Test
    void testOvershoot()
    {
        final SkeletonAnimationBuilder builder = new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE);
        builder.bone(ARM).key(0.0).easing(Easing.BACK_OUT);
        builder.key(1.0).rotation(100.0).move(100.0, 0.0).scale(0.0, 0.0);
        final SkeletonAnimation animation = builder.build();
        final double part = Easing.BACK_OUT.apply(0.75);

        assertEquals(1.0641, part, 1.0e-4);
        assertArrayEquals(new double[]
        {
            100.0 * part, 100.0 * part, 0.0, 0.0, 0.0
        }, read(animation, 0.75), SkeletonFixture.EPSILON);
    }

    /**
     * The rotation goes by the shortest way whatever the numbers, a half turn counter-clockwise, or from number to
     * number when the key says so.
     *
     * @param from The rotation of the first key.
     * @param to The rotation of the second key.
     * @param shortest The rotation in the middle by the shortest way.
     * @param written The rotation in the middle from number to number.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 90, 45, 45", "0, -90, -45, -45", "350, 10, 360, 180", "10, 350, 0, 180", "0, 180, 90, 90",
        "0, -180, 90, -90", "0, 360, 0, 180", "0, 270, -45, 135", "0, -720, 0, -360", "-170, 170, -180, 0"
    })
    void testTurn(double from, double to, double shortest, double written)
    {
        assertEquals(shortest, getMiddle(from, to, SkeletonTurn.SHORTEST), SkeletonFixture.EPSILON);
        assertEquals(written, getMiddle(from, to, SkeletonTurn.AS_WRITTEN), SkeletonFixture.EPSILON);
    }

    /**
     * The end of each loop mode: one stays there, the two others go on; less than a nanosecond before the end is the
     * end.
     */
    @Test
    void testWrap()
    {
        final SkeletonAnimation once = new SkeletonAnimationBuilder(2.0, AnimationLoop.ONCE).build();
        final SkeletonAnimation loop = new SkeletonAnimationBuilder(2.0, AnimationLoop.LOOP).build();
        final SkeletonAnimation pingPong = new SkeletonAnimationBuilder(2.0, AnimationLoop.PING_PONG).build();
        final double almost = 2.0 - 1.0e-12;

        assertEquals(1.5, once.wrap(1.5));
        assertEquals(2.0, once.wrap(almost));
        assertEquals(2.0, once.wrap(9.0));
        assertEquals(0.0, loop.wrap(2.0));
        assertEquals(0.0, loop.wrap(almost));
        assertEquals(1.0, loop.wrap(9.0));
        assertEquals(2.0, pingPong.getPlace(pingPong.wrap(2.0)));
        assertEquals(1.5, pingPong.getPlace(pingPong.wrap(2.5)));
        assertEquals(0.0, pingPong.getPlace(pingPong.wrap(4.0)));
        assertEquals(1.0, pingPong.getPlace(pingPong.wrap(9.0)));
    }

    /**
     * An animation is refused without duration or loop mode, a bone given twice or without key, a key without bone.
     */
    @Test
    void testRefusedBones()
    {
        final SkeletonAnimationBuilder builder = new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE);

        assertThrows(IllegalArgumentException.class, () -> new SkeletonAnimationBuilder(0.0, AnimationLoop.ONCE));
        assertThrows(IllegalArgumentException.class,
                     () -> new SkeletonAnimationBuilder(Double.POSITIVE_INFINITY, AnimationLoop.ONCE));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonAnimationBuilder(1.0, null));
        assertEquals("Key without bone",
                     assertThrows(IllegalStateException.class, () -> builder.key(0.0)).getMessage());
        assertEquals("Value without key",
                     assertThrows(IllegalStateException.class, () -> builder.rotation(1.0)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.bone(""));
        builder.bone(ARM);
        assertEquals("Bone without key: arm",
                     assertThrows(IllegalStateException.class, () -> builder.bone("leg")).getMessage());
        assertThrows(IllegalStateException.class, builder::build);
        assertThrows(IllegalStateException.class, () -> builder.move(1.0, 1.0));
        builder.key(0.0);
        assertEquals("Bone already has its track: arm",
                     assertThrows(IllegalArgumentException.class, () -> builder.bone(ARM)).getMessage());
        assertEquals(List.of(ARM), builder.build().getBones());
    }

    /**
     * A key out of the animation or out of order, and a value that is not one, are refused and change nothing.
     */
    @Test
    void testRefusedKeys()
    {
        final SkeletonAnimationBuilder builder = new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE).bone(ARM)
                                                                                                      .key(0.5)
                                                                                                      .rotation(8.0);

        assertThrows(IllegalArgumentException.class, () -> builder.key(-0.5));
        assertThrows(IllegalArgumentException.class, () -> builder.key(Double.NaN));
        assertEquals("Key not after the key before: 0.5",
                     assertThrows(IllegalArgumentException.class, () -> builder.key(0.5)).getMessage());
        assertEquals("Key after the end of the animation: 1.5",
                     assertThrows(IllegalArgumentException.class, () -> builder.key(1.5)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.rotation(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> builder.move(Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> builder.scale(-1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> builder.scale(2.0, -1.0));
        assertThrows(IllegalArgumentException.class, () -> builder.easing(null));
        assertThrows(IllegalArgumentException.class, () -> builder.turn(null));
        assertArrayEquals(new double[]
        {
            8.0, 0.0, 0.0, 1.0, 1.0
        }, read(builder.build(), 1.0));
    }
}
