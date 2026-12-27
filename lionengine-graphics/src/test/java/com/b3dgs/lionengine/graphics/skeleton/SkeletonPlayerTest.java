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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.AnimationLoop;

/**
 * Tests of {@link SkeletonPlayer} on the two players of a {@link Skeleton}: the time, its speed and its end, the time
 * given by the game, the blends, and the overlay over the base (REQ-SKEL-003, REQ-ANIM-003).
 *
 * <p>
 * The skeleton has two bones beside each other, at rest at {@code 0} degrees, so that the rotation of a bone is the one
 * of its animation.
 * </p>
 */
final class SkeletonPlayerTest
{
    /** The bone of the legs. */
    private static final String LEGS = "legs";
    /** The bone of the arm. */
    private static final String ARM = "arm";
    /** A loop of a second that turns both bones from 0 to 100 degrees and back. */
    private static final String WALK = "walk";
    /** Half a second that turns the arm from 10 to 60 degrees. */
    private static final String STRIKE = "strike";
    /** One pass of both bones held at 40 degrees. */
    private static final String HOLD = "hold";
    /** A second there and back that turns the legs from 0 to 90 degrees. */
    private static final String SWAY = "sway";
    /** One pass of both bones held at -70 degrees. */
    private static final String BACK = "back";
    /** Two tenths of a second that turn the arm from 0 to 130 degrees, past the opposite of -70 degrees. */
    private static final String SWING = "swing";
    /** A second that turns the arm from 100 to 260 degrees, on each side of the opposite of 0. */
    private static final String TURN = "turn";

    /** The figure. */
    private Skeleton figure;

    /**
     * Creates the figure.
     */
    @BeforeEach
    void prepare()
    {
        final SkeletonAnimation walk = new SkeletonAnimationBuilder(1.0, AnimationLoop.LOOP).bone(LEGS)
                                                                                            .key(0.0)
                                                                                            .key(0.5)
                                                                                            .rotation(100.0)
                                                                                            .key(1.0)
                                                                                            .bone(ARM)
                                                                                            .key(0.0)
                                                                                            .key(0.5)
                                                                                            .rotation(100.0)
                                                                                            .key(1.0)
                                                                                            .build();
        final SkeletonAnimation strike = new SkeletonAnimationBuilder(0.5, AnimationLoop.ONCE).bone(ARM)
                                                                                              .key(0.0)
                                                                                              .rotation(10.0)
                                                                                              .key(0.5)
                                                                                              .rotation(60.0)
                                                                                              .build();
        final SkeletonAnimation hold = new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE).bone(LEGS)
                                                                                            .key(0.0)
                                                                                            .rotation(40.0)
                                                                                            .bone(ARM)
                                                                                            .key(0.0)
                                                                                            .rotation(40.0)
                                                                                            .build();
        final SkeletonAnimation sway = new SkeletonAnimationBuilder(1.0, AnimationLoop.PING_PONG).bone(LEGS)
                                                                                                 .key(0.0)
                                                                                                 .key(1.0)
                                                                                                 .rotation(90.0)
                                                                                                 .build();
        final SkeletonAnimation back = new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE).bone(LEGS)
                                                                                            .key(0.0)
                                                                                            .rotation(-70.0)
                                                                                            .bone(ARM)
                                                                                            .key(0.0)
                                                                                            .rotation(-70.0)
                                                                                            .build();
        final SkeletonAnimation swing = new SkeletonAnimationBuilder(0.2, AnimationLoop.ONCE).bone(ARM)
                                                                                             .key(0.0)
                                                                                             .key(0.2)
                                                                                             .rotation(130.0)
                                                                                             .build();
        final SkeletonAnimation turn = new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE).bone(ARM)
                                                                                            .key(0.0)
                                                                                            .rotation(100.0)
                                                                                            .key(1.0)
                                                                                            .rotation(260.0)
                                                                                            .build();
        figure = new SkeletonFixture().create(new SkeletonDefinitionBuilder().bone(new SkeletonBone(LEGS,
                                                                                                    null,
                                                                                                    0.0,
                                                                                                    0.0,
                                                                                                    0.0))
                                                                             .bone(new SkeletonBone(ARM,
                                                                                                    null,
                                                                                                    0.0,
                                                                                                    0.0,
                                                                                                    0.0))
                                                                             .animation(WALK, walk)
                                                                             .animation(STRIKE, strike)
                                                                             .animation(HOLD, hold)
                                                                             .animation(SWAY, sway)
                                                                             .animation(BACK, back)
                                                                             .animation(SWING, swing)
                                                                             .animation(TURN, turn));
    }

    /**
     * Checks the rotation of the two bones.
     *
     * @param legs The rotation of the legs, in degrees.
     * @param arm The rotation of the arm, in degrees.
     */
    private void assertPose(double legs, double arm)
    {
        assertEquals(legs, figure.getBoneRotation(LEGS), SkeletonFixture.EPSILON);
        assertEquals(arm, figure.getBoneRotation(ARM), SkeletonFixture.EPSILON);
    }

    /**
     * A new figure is at rest, plays nothing, and an update changes nothing.
     */
    @Test
    void testNew()
    {
        figure.update(1.0);

        assertPose(0.0, 0.0);
        assertNull(figure.getBase().getAnimation());
        assertNull(figure.getOverlay().getAnimation());
        assertEquals(0.0, figure.getBase().getTime());
        assertEquals(1.0, figure.getBase().getSpeed());
        assertFalse(figure.getBase().isFinished());
        assertFalse(figure.getBase().isBlending());
    }

    /**
     * An animation is at its start when it is played, then advances by the step, wraps, and starts again when it is
     * played again.
     */
    @Test
    void testPlay()
    {
        figure.getBase().play(WALK);
        assertPose(0.0, 0.0);
        assertEquals(WALK, figure.getBase().getAnimation());

        figure.update(0.25);
        assertPose(50.0, 50.0);
        assertEquals(0.25, figure.getBase().getTime());

        figure.update(1.5);
        assertPose(50.0, 50.0);
        assertEquals(0.75, figure.getBase().getTime());

        figure.getBase().play(WALK);
        assertPose(0.0, 0.0);
        assertEquals(0.0, figure.getBase().getTime());
    }

    /**
     * A bone the base has no track for is at rest, a ping-pong comes back, and a stop puts the figure at rest.
     */
    @Test
    void testPingPongAndStop()
    {
        figure.getBase().play(HOLD);
        figure.getBase().play(SWAY);
        figure.update(0.5);
        assertPose(45.0, 0.0);
        figure.update(0.5);
        assertPose(90.0, 0.0);
        figure.update(0.5);
        assertPose(45.0, 0.0);
        assertEquals(0.5, figure.getBase().getTime());
        assertFalse(figure.getBase().isFinished());

        figure.getBase().stop();
        assertPose(0.0, 0.0);
        assertNull(figure.getBase().getAnimation());
    }

    /**
     * After half a second of steps an animation of half a second is at its end, exactly on its last key, at 30, 60, 120
     * and 144 steps per second, and stays there; it was not one step before.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120, 144
    })
    void testEnd(int rate)
    {
        figure.getBase().play(STRIKE);
        for (int i = 0; i < rate / 2 - 1; i++)
        {
            figure.update(1.0 / rate);
        }
        assertFalse(figure.getBase().isFinished());

        figure.update(1.0 / rate);
        assertTrue(figure.getBase().isFinished());
        assertEquals(0.5, figure.getBase().getTime());
        assertEquals(60.0, figure.getBoneRotation(ARM));

        figure.update(1.0 / rate);
        assertTrue(figure.getBase().isFinished());
        assertEquals(60.0, figure.getBoneRotation(ARM));
    }

    /**
     * The speed multiplies the step and stays for the next animation.
     */
    @Test
    void testSpeed()
    {
        final SkeletonPlayer base = figure.getBase();
        base.setSpeed(0.5);
        base.play(WALK);
        figure.update(0.5);
        assertEquals(0.25, base.getTime());

        base.play(STRIKE);
        figure.update(0.5);
        assertEquals(0.25, base.getTime());
        assertEquals(0.5, base.getSpeed());
        assertThrows(IllegalArgumentException.class, () -> base.setSpeed(-1.0));
        assertThrows(IllegalArgumentException.class, () -> base.setSpeed(Double.NaN));
        assertEquals(0.5, base.getSpeed());
    }

    /**
     * At a speed of zero the game gives the time: past the end it is the end, and a time before goes back; a loop takes
     * its place in the pass.
     */
    @Test
    void testSetTime()
    {
        final SkeletonPlayer base = figure.getBase();
        base.setSpeed(0.0);
        base.play(STRIKE);
        base.setTime(0.25);
        figure.update(0.1);
        assertPose(0.0, 35.0);

        base.setTime(3.0);
        assertPose(0.0, 60.0);
        assertTrue(base.isFinished());

        base.setTime(0.0);
        assertPose(0.0, 10.0);
        assertFalse(base.isFinished());

        base.play(WALK);
        base.setTime(4.25);
        assertPose(50.0, 50.0);
        assertThrows(IllegalArgumentException.class, () -> base.setTime(-0.1));
        assertEquals(0.25, base.getTime());
        base.stop();
        assertEquals("No animation played, cannot set its time",
                     assertThrows(IllegalStateException.class, () -> base.setTime(0.0)).getMessage());
    }

    /**
     * A blend leaves the pose shown linearly for the animation that plays meanwhile: at its start, at its half and at
     * its end, which a step reaches at 30, 60 and 120 steps per second.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testBlend(int rate)
    {
        final SkeletonPlayer base = figure.getBase();
        base.play(HOLD);
        base.play(WALK, 0.2);
        assertTrue(base.isBlending());
        assertPose(40.0, 40.0);

        for (int i = 0; i < rate / 10; i++)
        {
            figure.update(1.0 / rate);
        }
        assertTrue(base.isBlending());
        assertPose(30.0, 30.0);

        for (int i = 0; i < rate / 10; i++)
        {
            figure.update(1.0 / rate);
        }
        assertFalse(base.isBlending());
        assertPose(40.0, 40.0);
    }

    /**
     * The blend advances with the step at a speed of zero, and turns by the shortest way.
     */
    @Test
    void testBlendHeld()
    {
        final SkeletonPlayer base = figure.getBase();
        base.setSpeed(0.0);
        base.play(HOLD);
        base.play(STRIKE, 1.0);
        base.setTime(0.5);
        figure.update(0.25);
        assertPose(30.0, 45.0);
        figure.update(0.75);
        assertPose(0.0, 60.0);
        assertThrows(IllegalArgumentException.class, () -> base.play(HOLD, -1.0));
        assertThrows(IllegalArgumentException.class, () -> base.stop(Double.NaN));
        assertThrows(IllegalStateException.class, () -> base.play("run", 1.0));
        assertEquals(STRIKE, base.getAnimation());
        assertPose(0.0, 60.0);
    }

    /**
     * A blend started during another one leaves the pose shown, not the one of an animation; a play without blend cuts
     * it.
     */
    @Test
    void testBlendInterrupted()
    {
        final SkeletonPlayer base = figure.getBase();
        base.play(HOLD, 1.0);
        figure.update(0.5);
        assertPose(20.0, 20.0);

        base.stop(1.0);
        assertPose(20.0, 20.0);
        figure.update(0.5);
        assertPose(10.0, 10.0);

        base.play(HOLD);
        assertFalse(base.isBlending());
        assertPose(40.0, 40.0);
    }

    /**
     * The overlay takes the bones its animation moves and leaves the others to the base, which goes on under it.
     */
    @Test
    void testOverlay()
    {
        figure.getBase().play(WALK);
        figure.getOverlay().play(STRIKE);
        figure.update(0.25);
        assertPose(50.0, 35.0);

        figure.update(0.5);
        assertPose(50.0, 60.0);
        assertTrue(figure.getOverlay().isFinished());

        figure.getOverlay().stop();
        assertPose(50.0, 50.0);
    }

    /**
     * An overlay blended in and out moves the bones of its animation only: the legs of the base never slow down.
     */
    @Test
    void testOverlayBlend()
    {
        figure.getBase().play(WALK);
        figure.update(0.1);
        figure.getOverlay().setSpeed(0.0);
        figure.getOverlay().play(STRIKE, 0.2);
        assertPose(20.0, 20.0);
        figure.update(0.1);
        assertPose(40.0, 15.0);
        figure.update(0.1);
        assertPose(60.0, 10.0);

        figure.getOverlay().stop(0.2);
        figure.update(0.1);
        assertPose(80.0, 45.0);
        figure.update(0.1);
        assertPose(100.0, 100.0);
        assertFalse(figure.getOverlay().isBlending());
    }

    /**
     * A bone an overlay just left goes on with its blend when another overlay that does not move it starts.
     */
    @Test
    void testOverlayChange()
    {
        final SkeletonPlayer overlay = figure.getOverlay();
        overlay.setSpeed(0.0);
        overlay.play(HOLD);
        overlay.stop(1.0);
        figure.update(0.5);
        assertPose(20.0, 20.0);

        overlay.play(SWAY, 1.0);
        overlay.setTime(1.0);
        assertPose(20.0, 20.0);
        figure.update(0.5);
        assertPose(55.0, 10.0);
        figure.update(0.5);
        assertPose(90.0, 0.0);
    }

    /**
     * Runs a blend of 0.4 seconds from -70 degrees to the swing, and checks that the arm never jumps, that it turns by
     * the side it took at the start, and that it ends on the swing.
     *
     * @param player The player that blends.
     */
    private void assertNoJump(SkeletonPlayer player)
    {
        final int rate = 120;
        double last = figure.getBoneRotation(ARM);
        assertEquals(-70.0, last, SkeletonFixture.EPSILON);
        for (int i = 1; i < rate * 4 / 10; i++)
        {
            figure.update(1.0 / rate);
            final double rotation = figure.getBoneRotation(ARM);
            assertTrue(Math.abs(rotation - last) < 10.0, "From " + last + " to " + rotation + " at step " + i);
            last = rotation;
        }
        figure.update(1.0 / rate);
        assertFalse(player.isBlending());
        assertEquals(130.0, figure.getBoneRotation(ARM), SkeletonFixture.EPSILON);
    }

    /**
     * An animation that passes the opposite of the pose left during the blend does not make the bone jump to the other
     * side.
     */
    @Test
    void testBlendPastOpposite()
    {
        figure.getBase().play(BACK);
        figure.getBase().play(SWING, 0.4);

        assertNoJump(figure.getBase());
    }

    /**
     * An overlay that gives the arm back to a base that passes the opposite of the pose left does not make it jump.
     */
    @Test
    void testOverlayStopPastOpposite()
    {
        figure.getOverlay().play(BACK);
        figure.getBase().play(SWING);
        figure.getOverlay().stop(0.4);

        assertNoJump(figure.getOverlay());
    }

    /**
     * The side a bone turns by does not depend on when the pose is read, also with a time given by the game.
     */
    @Test
    void testBlendPastOppositeUnread()
    {
        final SkeletonPlayer base = figure.getBase();
        base.play(BACK);
        base.play(SWING, 0.4);
        for (int i = 0; i < 36; i++)
        {
            figure.update(1.0 / 120.0);
        }
        assertEquals(80.0, figure.getBoneRotation(ARM), SkeletonFixture.EPSILON);

        base.setSpeed(0.0);
        base.play(BACK);
        base.play(SWING, 0.4);
        base.setTime(0.1);
        figure.update(0.1);
        base.setTime(0.2);
        figure.update(0.1);
        assertEquals(30.0, figure.getBoneRotation(ARM), SkeletonFixture.EPSILON);
    }

    /**
     * Updates a figure whose arm leaves 0 degrees for 260 degrees with a blend of 0.4 seconds, and checks that it goes
     * by the shortest way, 100 degrees back.
     */
    private void assertShortest()
    {
        assertEquals(0.0, figure.getBoneRotation(ARM), SkeletonFixture.EPSILON);
        for (int i = 1; i < 4; i++)
        {
            figure.update(0.1);
            assertEquals(-25.0 * i, figure.getBoneRotation(ARM), SkeletonFixture.EPSILON);
        }
    }

    /**
     * A blend starts at the pose of the last time set before its first step: the poses before it, never shown, do not
     * choose the side the bone turns by. The same for the overlay.
     *
     * @param over {@code true} for the overlay, {@code false} for the base.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testBlendTimeSetAtStart(boolean over)
    {
        final SkeletonPlayer player = over ? figure.getOverlay() : figure.getBase();
        player.setSpeed(0.0);
        player.play(TURN, 0.4);
        player.setTime(0.2);
        figure.update(0.0);
        player.setTime(1.0);

        assertShortest();
    }

    /**
     * An overlay that gives the arm back starts its blend at the pose the base has at the first step, also when the
     * base is changed after the stop.
     */
    @Test
    void testOverlayStopThenBaseChanged()
    {
        final SkeletonPlayer base = figure.getBase();
        base.setSpeed(0.0);
        base.play(TURN);
        figure.getOverlay().play(WALK);
        figure.getOverlay().stop(0.4);
        base.setTime(1.0);

        assertShortest();
    }
}
