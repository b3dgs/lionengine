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

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.Image;

/**
 * Tests that a figure allocates nothing in steady state: its updates, the animations it changes with a blend, the bones
 * the game turns and hides, the gear and the images it changes, what is asked of it, and its rendering (REQ-SKEL-006,
 * REQ-RT-006, REQ-PERF-001).
 */
final class SkeletonAllocationTest
{
    /** Steps of a round, each followed by a frame. */
    private static final int STEPS = 10_000;
    /** Steps between two changes of animation. */
    private static final int CHANGE = 12;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long TOLERANCE = 1024L;
    /** The names of the animations of the base. */
    private static final String[] ANIMATIONS =
    {
        "walk", "strike"
    };
    /** The names of the gear. */
    private static final String[] GEAR =
    {
        "leather", "plate", null
    };

    /**
     * Updates and renders a figure during many steps.
     *
     * @param fixture What it is drawn with.
     * @param figure The figure.
     * @param white A variant of the image of its parts.
     * @return The sum of what was read.
     */
    private static double run(SkeletonFixture fixture, Skeleton figure, Image white)
    {
        double sum = 0.0;
        for (int i = 0; i < STEPS; i++)
        {
            if (i % CHANGE == 0)
            {
                final int change = i / CHANGE;
                figure.getBase().play(ANIMATIONS[change % 2], 0.1);
                figure.getOverlay().setSpeed(change % 2);
                if (change % 2 == 0)
                {
                    figure.getOverlay().play("strike", 0.05);
                }
                else
                {
                    figure.getOverlay().stop(0.05);
                }
                figure.setAttachment("gear", GEAR[change % GEAR.length]);
                figure.setBoneVisible("c", change % 2 == 0);
                figure.setSlotVisible("front", change % 3 == 0);
            }
            figure.setBoneOffset("b", i % 45);
            figure.setBoneAim("c", i % 90);
            figure.setMirrored(i % 2 == 0);
            figure.setPosition(i % 100, 50.0);
            figure.setRotation(i % 360);
            figure.update(1.0 / 60.0);
            figure.setVariant(SkeletonFixture.PARTS, i % 3 == 0 ? white : null);
            sum += figure.getBoneX("c") + figure.getBoneY("c");
            sum += figure.getBoneRotation("c") + figure.getBoneScaleX("c");
            fixture.commands.clear();
            figure.render(fixture.commands, i % 100, 60.0, 1.0 + i % 7);
            sum += fixture.commands.size();
        }
        return sum;
    }

    /**
     * 10,000 steps and frames allocate nothing.
     */
    @Test
    void testSteadyState()
    {
        final SkeletonFixture fixture = new SkeletonFixture();
        final SkeletonAnimation walk = new SkeletonAnimationBuilder(0.5, AnimationLoop.LOOP).bone("a")
                                                                                            .key(0.0)
                                                                                            .easing(Easing.SINE_IN_OUT)
                                                                                            .key(0.25)
                                                                                            .rotation(30.0)
                                                                                            .key(0.5)
                                                                                            .build();
        final SkeletonAnimation strike = new SkeletonAnimationBuilder(0.2, AnimationLoop.ONCE).bone("b")
                                                                                              .key(0.0)
                                                                                              .easing(Easing.BACK_OUT)
                                                                                              .key(0.2)
                                                                                              .rotation(120.0)
                                                                                              .move(4.0, 1.0)
                                                                                              .scale(1.2, 0.9)
                                                                                              .build();
        final Skeleton figure = fixture.create(SkeletonFixture.figure()
                                                              .slot(SkeletonFixture.gear("a", true))
                                                              .animation("walk", walk)
                                                              .animation("strike", strike));
        final Image white = fixture.cache.bake(fixture.sheets.get(SkeletonFixture.PARTS).getImage(),
                                               ColorTransform.NONE.withMask(0xFFFFFF, 1.0));
        final double[] sum = new double[1];

        final long allocated = AllocationMeasure.steadyState(() -> sum[0] += run(fixture, figure, white),
                                                             TOLERANCE);

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sum[0] > 0.0);
    }
}
