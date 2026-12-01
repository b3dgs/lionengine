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
package com.b3dgs.lionengine.examples.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneManager;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Test a dedicated server: the server of {@link OrdersExample}, a server world with no host player and nothing
 * rendered, updated by a scene of the game loop on the headless platform; a pause of its loop stalls the session, and
 * the player times out (REQ-MP-014, REQ-MP-015, ADR-0038 section 15, ADR-0130).
 */
final class DedicatedServerTest
{
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** One step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Frames to join and receive the units: 4 s. */
    private static final int JOIN_FRAMES = 240;
    /** Frames of a pause longer than the timeout of the session: 11 s. */
    private static final int PAUSE_FRAMES = 660;

    /** Clock of the loop and of the sessions, moved by the test. */
    private final ControllableClock clock = new ControllableClock();
    /** Scenes of the server. */
    private final SceneManager scenes = new SceneManager();
    /** Game loop of the server. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, new Log(), scenes, scenes);
    /** Platform without window. */
    private final HeadlessPlatform platform = new HeadlessPlatform(320,
                                                                   240,
                                                                   new DisplayRequest(ScreenMode.WINDOWED,
                                                                                      null,
                                                                                      null,
                                                                                      ScalingPolicy.FIT,
                                                                                      Collections.emptyList()),
                                                                   new Log().getSink());

    /**
     * Runs frames of the server's platform, the player updating once per frame.
     *
     * @param commander The player.
     * @param frames The frames.
     */
    private void run(Commander commander, int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            clock.advance(FRAME_NANOS);
            platform.iterate();
            commander.update(STEP);
        }
    }

    /**
     * The scene updates the server world once per loop step; the player receives its units; while the loop is paused
     * the server world runs no tick, and the player times out.
     */
    @Test
    void testDedicatedServer()
    {
        final NetworkTime time = clock::nanoTime;
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
        final Garrison garrison = new Garrison(new Barracks(transport, time));
        final Commander commander = new Commander(transport.getLocalAddress(),
                                                  "Commander",
                                                  network.open(UdpTransport.EPHEMERAL_PORT),
                                                  time);
        scenes.switchTo(garrison);
        platform.start(loop, loop.getInbox());
        platform.iterate();
        commander.connect();
        run(commander, JOIN_FRAMES);
        assertTrue(commander.isConnected());
        assertEquals(Barracks.UNITS_PER_PLAYER, commander.getUnits());
        assertEquals(garrison.updates, garrison.barracks.getReplica().getTick());

        platform.post(PlatformEvent.Kind.BACKGROUND);
        run(commander, 2);
        assertEquals(LoopState.PAUSED, loop.getState());
        final int tick = garrison.barracks.getReplica().getTick();
        run(commander, PAUSE_FRAMES);
        assertEquals(tick, garrison.barracks.getReplica().getTick());
        assertFalse(commander.isConnected());

        commander.close();
        scenes.clear();
        assertTrue(garrison.disposed);
    }

    /**
     * The scene of the dedicated server: updates the server world, renders nothing.
     */
    private static final class Garrison implements Scene
    {
        /** The server. */
        private final Barracks barracks;
        /** The updates. */
        private int updates;
        /** {@code true} once disposed. */
        private boolean disposed;

        /**
         * Creates the scene.
         *
         * @param barracks The server.
         */
        Garrison(Barracks barracks)
        {
            this.barracks = barracks;
        }

        @Override
        public void enter()
        {
            // The server is ready.
        }

        @Override
        public void update(double stepSeconds)
        {
            barracks.update(stepSeconds);
            updates++;
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            // A dedicated server renders nothing.
        }

        @Override
        public void exit()
        {
            // Nothing to stop.
        }

        @Override
        public void dispose()
        {
            barracks.close();
            disposed = true;
        }
    }
}
