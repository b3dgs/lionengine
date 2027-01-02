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
package com.b3dgs.lionengine.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LoopDriver;

/**
 * Test the inbox of {@link GameLoop} and the runtime-thread rules (REQ-RT-001, REQ-RT-002, REQ-RT-009), and the
 * allocation of an iteration.
 */
final class GameLoopInboxTest
{
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per iteration. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Fails as a log sink that cannot write, or that throws the {@link IllegalArgumentException} it is given.
     *
     * @param level The level.
     * @param message The message.
     * @param error The error.
     */
    private static void failWrite(LogLevel level, CharSequence message, Throwable error)
    {
        if (error instanceof final IllegalArgumentException given)
        {
            throw given;
        }
        throw new IllegalStateException("sink");
    }

    /**
     * Creates a started loop with an inbox capacity.
     *
     * @param capacity The inbox capacity.
     * @param clock The clock.
     * @param recorder The recorder.
     * @return The loop.
     */
    private static GameLoop start(int capacity, ControllableClock clock, GameLoopTest.Recorder recorder)
    {
        return GameLoopTest.start(new LoopConfig(100, 0.25, 1.0, 0.000_25, capacity, LoopDriver.UNCAPPED), clock, recorder);
    }

    /**
     * Events are delivered in arrival order, at the start of the iteration, before the updates.
     */
    @Test
    void testDeliveryOrder()
    {
        final ControllableClock clock = new ControllableClock();
        final GameLoopTest.Recorder recorder = new GameLoopTest.Recorder();
        final GameLoop loop = start(16, clock, recorder);
        final Inbox inbox = loop.getInbox();
        inbox.post(() -> recorder.calls.append('a'));
        inbox.post(() -> recorder.calls.append('b'));

        GameLoopTest.frame(loop, clock, 20_000_000L);

        assertEquals("RabUUR", recorder.calls.toString());
    }

    /**
     * An event posted during a delivery is delivered at the next iteration.
     */
    @Test
    void testPostDuringDelivery()
    {
        final ControllableClock clock = new ControllableClock();
        final GameLoopTest.Recorder recorder = new GameLoopTest.Recorder();
        final GameLoop loop = start(16, clock, recorder);
        final Inbox inbox = loop.getInbox();
        inbox.post(() -> inbox.post(() -> recorder.calls.append('n')));

        loop.iterate();
        assertEquals("RR", recorder.calls.toString());
        loop.iterate();
        assertEquals("RRnR", recorder.calls.toString());
    }

    /**
     * When full, the inbox rejects and counts events and reports the drop once at the next delivery; control requests
     * still work.
     */
    @Test
    void testOverflow()
    {
        final ControllableClock clock = new ControllableClock();
        final GameLoopTest.Recorder recorder = new GameLoopTest.Recorder();
        final GameLoop loop = start(2, clock, recorder);
        final Inbox inbox = loop.getInbox();
        final InboxEvent event = () -> recorder.calls.append('e');

        assertTrue(inbox.post(event));
        assertTrue(inbox.post(event));
        assertFalse(inbox.post(event));
        assertFalse(inbox.post(event));
        assertEquals(2L, inbox.getDroppedCount());
        loop.pause();

        GameLoopTest.frame(loop, clock, 50_000_000L);
        assertEquals("ReeR", recorder.calls.toString());
        assertSame(LoopState.PAUSED, loop.getState());
        assertEquals(List.of("WARNING " + BoundedInbox.WARNING_DROPPED + " 2"), recorder.logged);

        loop.iterate();
        assertEquals(1, recorder.logged.size());
        assertEquals(2L, inbox.getDroppedCount());
    }

    /**
     * The ring buffer keeps the arrival order across many fill and delivery cycles.
     */
    @Test
    void testWrapAround()
    {
        final StringBuilder delivered = new StringBuilder();
        final BoundedInbox inbox = new BoundedInbox(3, new Log());
        for (int cycle = 0; cycle < 5; cycle++)
        {
            final char first = (char) ('a' + cycle);
            inbox.post(() -> delivered.append(first));
            inbox.post(() -> delivered.append('-'));
            inbox.deliverAll();
        }

        assertEquals("a-b-c-d-e-", delivered.toString());
    }

    /**
     * An event that throws fails the loop; the other events of that delivery are discarded.
     */
    @Test
    void testEventFailure()
    {
        final ControllableClock clock = new ControllableClock();
        final GameLoopTest.Recorder recorder = new GameLoopTest.Recorder();
        final GameLoop loop = start(16, clock, recorder);
        final Inbox inbox = loop.getInbox();
        inbox.post(() ->
        {
            throw new IllegalStateException("event");
        });
        inbox.post(() -> recorder.calls.append('x'));

        assertThrows(IllegalStateException.class, loop::iterate);
        assertSame(LoopState.FAILED, loop.getState());
        assertEquals("R", recorder.calls.toString());
    }

    /**
     * Event that writes a letter when it is delivered and the same letter in upper case when it is discarded.
     *
     * @param calls The letters written.
     * @param letter The letter, in lower case.
     */
    private record Letter(StringBuilder calls, char letter) implements InboxEvent
    {
        @Override
        public void deliver()
        {
            calls.append(letter);
        }

        @Override
        public void discard()
        {
            calls.append(Character.toUpperCase(letter));
        }
    }

    /**
     * A loop that stops closes its inbox: the events that wait are discarded once, in arrival order, those posted after
     * are refused and not counted as dropped.
     */
    @Test
    void testCloseAtStop()
    {
        final StringBuilder calls = new StringBuilder();
        final GameLoopTest.Recorder recorder = new GameLoopTest.Recorder();
        final GameLoop[] loops = new GameLoop[1];
        final RenderCallback render = (alpha, delta) ->
        {
            loops[0].getInbox().post(new Letter(calls, 'a'));
            loops[0].getInbox().post(new Letter(calls, 'b'));
        };
        loops[0] = new GameLoop(GameLoopTest.CONFIG, new ControllableClock(), new Log(recorder), recorder, render);
        final Inbox inbox = loops[0].getInbox();
        loops[0].iterate();
        assertFalse(inbox.isClosed());
        assertEquals("", calls.toString());

        loops[0].stop();
        loops[0].iterate();

        assertSame(LoopState.STOPPED, loops[0].getState());
        assertTrue(inbox.isClosed());
        assertEquals("abAB", calls.toString());
        assertFalse(inbox.post(new Letter(calls, 'c')));
        inbox.close();
        inbox.deliverAll();
        assertEquals("abAB", calls.toString());
        assertEquals(0L, inbox.getDroppedCount());
    }

    /**
     * A loop that fails closes its inbox: the events the failed delivery did not reach are discarded, and so are those
     * posted during it; the failure is the one of the event.
     */
    @Test
    void testCloseAtFailure()
    {
        final StringBuilder calls = new StringBuilder();
        final GameLoop loop = start(16, new ControllableClock(), new GameLoopTest.Recorder());
        final Inbox inbox = loop.getInbox();
        inbox.post(new Letter(calls, 'a'));
        inbox.post(() ->
        {
            inbox.post(new Letter(calls, 'c'));
            throw new IllegalStateException("event");
        });
        inbox.post(new Letter(calls, 'b'));

        assertEquals("event", assertThrows(IllegalStateException.class, loop::iterate).getMessage());

        assertSame(LoopState.FAILED, loop.getState());
        assertTrue(inbox.isClosed());
        assertEquals("aBC", calls.toString());
    }

    /**
     * An inbox closed during a delivery delivers no other event: those left are discarded, once.
     */
    @Test
    void testCloseDuringDelivery()
    {
        final StringBuilder calls = new StringBuilder();
        final BoundedInbox inbox = new BoundedInbox(4, new Log());
        inbox.post(new Letter(calls, 'a'));
        inbox.post(inbox::close);
        inbox.post(new Letter(calls, 'b'));

        inbox.deliverAll();
        inbox.deliverAll();

        assertEquals("aB", calls.toString());
    }

    /**
     * A discard that throws is logged and the next events are discarded all the same.
     */
    @Test
    void testCloseDiscardFailure()
    {
        final StringBuilder calls = new StringBuilder();
        final GameLoopTest.Recorder recorder = new GameLoopTest.Recorder();
        final BoundedInbox inbox = new BoundedInbox(4, new Log(recorder));
        inbox.post(new InboxEvent()
        {
            @Override
            public void deliver()
            {
                calls.append('x');
            }

            @Override
            public void discard()
            {
                throw new IllegalStateException("discard");
            }
        });
        inbox.post(new Letter(calls, 'a'));

        inbox.close();

        assertEquals("A", calls.toString());
        assertEquals(List.of("ERROR " + BoundedInbox.ERROR_DISCARD), recorder.logged);
    }

    /**
     * An inbox closed during a delivery discards in arrival order: the events left of the delivery, then those posted
     * during it; each ends once, and a second close changes nothing.
     */
    @Test
    void testCloseDuringDeliveryOrder()
    {
        final StringBuilder calls = new StringBuilder();
        final BoundedInbox inbox = new BoundedInbox(4, new Log());
        inbox.post(() ->
        {
            assertTrue(inbox.post(new Letter(calls, 'c')));
            inbox.close();
            inbox.close();
            assertFalse(inbox.post(new Letter(calls, 'd')));
            calls.append('a');
        });
        inbox.post(new Letter(calls, 'b'));

        inbox.deliverAll();
        inbox.close();
        inbox.deliverAll();

        assertEquals("aBC", calls.toString());
    }

    /**
     * A log that throws on the report of the dropped events fails the loop; each accepted event is discarded once, the
     * rejected one never.
     */
    @Test
    void testDropReportFailure()
    {
        final StringBuilder calls = new StringBuilder();
        final GameLoop loop = new GameLoop(new LoopConfig(100, 0.25, 1.0, 0.000_25, 2, LoopDriver.UNCAPPED),
                                           new ControllableClock(),
                                           new Log(GameLoopInboxTest::failWrite),
                                           step -> calls.append('u'),
                                           (alpha, delta) -> calls.append('r'));
        final Inbox inbox = loop.getInbox();
        assertTrue(inbox.post(new Letter(calls, 'a')));
        assertTrue(inbox.post(new Letter(calls, 'b')));
        assertFalse(inbox.post(new Letter(calls, 'c')));

        assertEquals("sink", assertThrows(IllegalStateException.class, loop::iterate).getMessage());

        assertSame(LoopState.FAILED, loop.getState());
        assertTrue(inbox.isClosed());
        assertEquals("AB", calls.toString());
    }

    /**
     * A discard that throws while the log throws too keeps neither the next discards from running nor the exception of
     * the event from reaching the caller.
     */
    @Test
    void testDiscardReportFailure()
    {
        final StringBuilder calls = new StringBuilder();
        final BoundedInbox inbox = new BoundedInbox(4, new Log(GameLoopInboxTest::failWrite));
        inbox.post(() ->
        {
            inbox.post(new FailingDiscard(new IllegalArgumentException("discard")));
            inbox.post(new Letter(calls, 'b'));
            throw new IllegalStateException("event");
        });
        inbox.post(new FailingDiscard(new IllegalStateException("discard")));
        inbox.post(new Letter(calls, 'a'));

        assertEquals("event", assertThrows(IllegalStateException.class, inbox::deliverAll).getMessage());
        assertEquals("A", calls.toString());
        inbox.close();

        assertEquals("AB", calls.toString());
    }

    /**
     * A delivery cannot start from inside a delivery.
     */
    @Test
    void testNestedDelivery()
    {
        final BoundedInbox inbox = new BoundedInbox(4, new Log());
        inbox.post(inbox::deliverAll);

        assertThrows(IllegalStateException.class, inbox::deliverAll);
        inbox.post(inbox::getDroppedCount);
        inbox.deliverAll();
        assertEquals(0L, inbox.getDroppedCount());
    }

    /**
     * A {@code null} event is rejected.
     */
    @Test
    void testNullEvent()
    {
        final Inbox inbox = new BoundedInbox(4, new Log());

        assertThrows(IllegalArgumentException.class, () -> inbox.post(null));
    }

    /**
     * Several threads post at once: every event is accepted and delivered on the runtime thread.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testConcurrentPosts() throws InterruptedException
    {
        final ControllableClock clock = new ControllableClock();
        final GameLoopTest.Recorder recorder = new GameLoopTest.Recorder();
        final GameLoop loop = start(1024, clock, recorder);
        final Inbox inbox = loop.getInbox();
        final AtomicInteger delivered = new AtomicInteger();
        final Thread runtime = Thread.currentThread();
        final InboxEvent event = () ->
        {
            if (Thread.currentThread() == runtime)
            {
                delivered.incrementAndGet();
            }
        };
        final int threads = 4;
        final int posts = 200;
        final CountDownLatch done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++)
        {
            new Thread(() ->
            {
                for (int i = 0; i < posts; i++)
                {
                    inbox.post(event);
                }
                done.countDown();
            }).start();
        }
        assertTrue(done.await(10, TimeUnit.SECONDS));

        loop.iterate();

        assertEquals(threads * posts, delivered.get());
        assertEquals(0L, inbox.getDroppedCount());
    }

    /**
     * An iteration allocates nothing, inbox delivery included (ADR-0019), measured in steady state by
     * {@link AllocationMeasure}.
     */
    @Test
    void testIterationAllocatesNothing()
    {
        final ControllableClock clock = new ControllableClock();
        final long[] counter = new long[1];
        final GameLoop loop = new GameLoop(GameLoopTest.CONFIG,
                                           clock,
                                           new Log(),
                                           step -> counter[0]++,
                                           (alpha, delta) -> counter[0]++);
        final InboxEvent event = () -> counter[0]++;
        loop.setLagListener(seconds -> counter[0]++);
        iterate(loop, clock, event);

        final long allocated = AllocationMeasure.steadyState(() -> iterate(loop, clock, event), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(counter[0] > 0L);
    }

    /**
     * Runs many iterations with irregular frames, a long frame now and then, and one posted event each.
     *
     * @param loop The loop.
     * @param clock The clock.
     * @param event The event posted each iteration.
     */
    private static void iterate(GameLoop loop, ControllableClock clock, InboxEvent event)
    {
        for (int i = 0; i < 20_000; i++)
        {
            loop.getInbox().post(event);
            clock.advance(3_000_000L + i % 7 * 5_000_000L + i % 101 / 100 * 400_000_000L);
            loop.iterate();
        }
    }

    /**
     * Event whose discard throws.
     */
    private static final class FailingDiscard implements InboxEvent
    {
        /** Exception of the discard. */
        private final RuntimeException failure;

        /**
         * Creates the event.
         *
         * @param failure The exception of the discard.
         */
        FailingDiscard(RuntimeException failure)
        {
            this.failure = failure;
        }

        @Override
        public void deliver()
        {
            throw new IllegalStateException("deliver");
        }

        @Override
        public void discard()
        {
            throw failure;
        }
    }
}
