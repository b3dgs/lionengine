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
package com.b3dgs.lionengine.input.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
import java.lang.management.ManagementFactory;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.sun.management.ThreadMXBean;

/**
 * Test the mouse position of {@link AwtInput} headless: inverse scaling for each policy, the conversion at delivery,
 * enter, drag and exit, and allocation (REQ-IN-004, ADR-0006, ADR-0046, ADR-0098).
 */
final class AwtInputPointerTest
{
    /** Tolerance of the converted positions. */
    private static final double EPSILON = 1E-9;
    /** Surface width of the tests, in device pixels. */
    private static final int SURFACE_WIDTH = 800;
    /** Surface height of the tests, in device pixels. */
    private static final int SURFACE_HEIGHT = 500;
    /** Mouse moves of the allocation test. */
    private static final int EVENTS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Largest number of warm-up rounds before the measure, as in the other allocation tests. */
    private static final int WARM_UP_ROUNDS = 20;
    /** Largest number of measured rounds, the smallest kept. */
    private static final int MEASURES = 3;

    /** Canvas of the platform. */
    private final Canvas canvas = new Canvas();
    /** Inbox of the platform events. */
    private final InboxSpy platformInbox = new InboxSpy();
    /** Inbox of the input events. */
    private final InboxSpy inbox = new InboxSpy();
    /** State of the tests. */
    private final InputState state = new InputState(new BindingsBuilder().bind(new Action(0,
                                                                                          "fire",
                                                                                          ActionKind.DIGITAL),
                                                                               PointerButton.LEFT)
                                                                         .build());

    /**
     * Creates a started headless platform with a policy, whose surface is resized at once.
     *
     * @param policy The scaling policy.
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     * @return The platform.
     */
    private HeadlessPlatform platform(ScalingPolicy policy, int width, int height)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(AwtInputFixtures.WIDTH,
                                                               AwtInputFixtures.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  policy,
                                                                                  Collections.emptyList()),
                                                               AwtInputFixtures.SINK);
        platform.setCapability(AwtSurface.class, () -> canvas);
        platform.start(new ManualLoopDriver(), platformInbox);
        resize(platform, width, height);
        return platform;
    }

    /**
     * Resizes the surface of a platform and applies it.
     *
     * @param platform The platform.
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     */
    private void resize(HeadlessPlatform platform, int width, int height)
    {
        platform.resize(width, height);
        platformInbox.deliverAll();
    }

    /**
     * Sends a mouse event at a position.
     *
     * @param id The event id.
     * @param x The horizontal position in AWT units, device pixels when the canvas is not displayed.
     * @param y The vertical position in AWT units, device pixels when the canvas is not displayed.
     */
    private void send(int id, int x, int y)
    {
        AwtInputFixtures.send(AwtInputFixtures.motion(canvas, id, x, y));
    }

    /**
     * Delivers the input events and runs one step.
     */
    private void step()
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * The mouse position is converted to logical-frame pixels with the inverse of the presentation geometry of each
     * policy on an 800 by 500 surface, and flagged outside beyond the presented frame: {@code FIT} at the scale 500/240
     * from x 66, {@code INTEGER} at the scale 2 from (80, 10), {@code STRETCH} at the scales 2.5 and 500/240.
     *
     * @param policy The scaling policy.
     * @param deviceX The horizontal position in device pixels.
     * @param deviceY The vertical position in device pixels.
     * @param logicalX The expected horizontal position in logical-frame pixels.
     * @param logicalY The expected vertical position in logical-frame pixels.
     * @param inside The expected inside flag.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "FIT, 66, 0, 0.0, 0.0, true", "FIT, 732, 250, 319.68, 120.0, true", "FIT, 733, 250, 320.16, 120.0, false",
        "FIT, 65, 499, -0.48, 239.52, false", "INTEGER, 280, 110, 100.0, 50.0, true",
        "INTEGER, 79, 10, -0.5, 0.0, false", "INTEGER, 720, 489, 320.0, 239.5, false",
        "INTEGER, 719, 9, 319.5, -0.5, false", "STRETCH, 0, 0, 0.0, 0.0, true",
        "STRETCH, 799, 499, 319.6, 239.52, true", "STRETCH, 800, 250, 320.0, 120.0, false"
    })
    void testInverseScaling(ScalingPolicy policy,
                            int deviceX,
                            int deviceY,
                            double logicalX,
                            double logicalY,
                            boolean inside)
    {
        final AwtInput input = new AwtInput(platform(policy, SURFACE_WIDTH, SURFACE_HEIGHT), inbox);
        input.attach(state);

        send(MouseEvent.MOUSE_MOVED, deviceX, deviceY);
        step();

        assertEquals(logicalX, state.getPointerX(0), EPSILON);
        assertEquals(logicalY, state.getPointerY(0), EPSILON);
        assertEquals(inside, state.isPointerInside(0));
    }

    /**
     * A position is converted with the geometry current at its delivery: a resize applied between the move and its
     * delivery is taken into account.
     */
    @Test
    void testConvertedAtDelivery()
    {
        final HeadlessPlatform platform = platform(ScalingPolicy.INTEGER,
                                                   AwtInputFixtures.WIDTH,
                                                   AwtInputFixtures.HEIGHT);
        final AwtInput input = new AwtInput(platform, inbox);
        input.attach(state);

        send(MouseEvent.MOUSE_MOVED, 100, 100);
        resize(platform, SURFACE_WIDTH, SURFACE_HEIGHT);
        step();

        assertEquals(10.0, state.getPointerX(0), EPSILON);
        assertEquals(45.0, state.getPointerY(0), EPSILON);
        assertTrue(state.isPointerInside(0));
    }

    /**
     * Entering and dragging post the position; exiting flags the pointer outside at its last position.
     */
    @Test
    void testEnterDragExit()
    {
        final AwtInput input = new AwtInput(platform(ScalingPolicy.STRETCH, 640, 480), inbox);
        input.attach(state);

        send(MouseEvent.MOUSE_ENTERED, 2, 4);
        step();
        assertEquals(1.0, state.getPointerX(0), EPSILON);
        assertEquals(2.0, state.getPointerY(0), EPSILON);
        assertTrue(state.isPointerInside(0));

        send(MouseEvent.MOUSE_DRAGGED, 660, 20);
        step();
        assertEquals(330.0, state.getPointerX(0), EPSILON);
        assertFalse(state.isPointerInside(0));

        send(MouseEvent.MOUSE_DRAGGED, 40, 60);
        send(MouseEvent.MOUSE_EXITED, 700, 700);
        step();
        assertEquals(20.0, state.getPointerX(0), EPSILON);
        assertEquals(30.0, state.getPointerY(0), EPSILON);
        assertFalse(state.isPointerInside(0));
        assertEquals(0L, input.getDroppedCount());
    }

    /**
     * Posting and delivering mouse moves through the inbox of a game loop allocates nothing beyond the AWT events,
     * which AWT creates. Warm-up rounds run until one allocates nothing, then the smallest of up to
     * {@value #MEASURES} measured rounds is kept, as in the other allocation tests: a compilation or deoptimization by
     * the JIT during a single measured round can allocate a few kilobytes once, while an allocation per event would
     * show in every round.
     */
    @Test
    void testNoAllocation()
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final Inbox loopInbox = new GameLoop(LoopConfig.DEFAULT, new ControllableClock(), new Log(), step ->
        {
            // No step in this test.
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        }).getInbox();
        final AwtInput input = new AwtInput(AwtInputFixtures.platform(canvas), loopInbox);
        input.attach(state);
        final MouseMotionListener motion = canvas.getMouseMotionListeners()[0];
        final MouseEvent first = AwtInputFixtures.motion(canvas, MouseEvent.MOUSE_MOVED, 10, 20);
        final MouseEvent second = AwtInputFixtures.motion(canvas, MouseEvent.MOUSE_DRAGGED, 30, 40);
        assertEquals(EVENTS * 20.0, play(motion, first, second, loopInbox), EPSILON);
        int round = 1;
        while (measure(bean, motion, first, second, loopInbox) > 0L && round < WARM_UP_ROUNDS)
        {
            round++;
        }

        long allocated = measure(bean, motion, first, second, loopInbox);
        for (int i = 1; i < MEASURES && allocated >= ALLOCATION_TOLERANCE; i++)
        {
            allocated = Math.min(allocated, measure(bean, motion, first, second, loopInbox));
        }

        final long smallest = allocated;
        assertTrue(smallest < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + smallest);
        assertEquals(EVENTS * 20.0, play(motion, first, second, loopInbox), EPSILON);
    }

    /**
     * Plays one round of mouse moves and measures the bytes allocated by the thread meanwhile.
     *
     * @param bean The thread bean.
     * @param motion The mouse motion listener.
     * @param first The first event.
     * @param second The second event, which the step sees.
     * @param loopInbox The inbox.
     * @return The allocated bytes.
     */
    private long measure(ThreadMXBean bean,
                         MouseMotionListener motion,
                         MouseEvent first,
                         MouseEvent second,
                         Inbox loopInbox)
    {
        final long before = bean.getCurrentThreadAllocatedBytes();
        play(motion, first, second, loopInbox);
        return bean.getCurrentThreadAllocatedBytes() - before;
    }

    /**
     * Sends two mouse moves, each pair followed by a delivery and a step.
     *
     * @param motion The mouse motion listener.
     * @param first The first event.
     * @param second The second event, which the step sees.
     * @param loopInbox The inbox.
     * @return The sum of the difference between the vertical and horizontal positions seen by the steps.
     */
    private double play(MouseMotionListener motion, MouseEvent first, MouseEvent second, Inbox loopInbox)
    {
        double sum = 0.0;
        for (int i = 0; i < EVENTS; i++)
        {
            motion.mouseMoved(first);
            motion.mouseDragged(second);
            loopInbox.deliverAll();
            state.advance();
            sum += state.getPointerX(0) - state.getPointerY(0) + 30.0;
        }
        return sum;
    }
}
