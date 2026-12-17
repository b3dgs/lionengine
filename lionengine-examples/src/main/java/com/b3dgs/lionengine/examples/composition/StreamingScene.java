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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.composition.LevelChange;
import com.b3dgs.lionengine.composition.LevelOffset;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelPreload;
import com.b3dgs.lionengine.level.LevelRequest;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * The scene of {@link LevelStreamingExample}: it plays the first level, starts the preload of the second at a given
 * frame, advances it once per step, changes to it in one step when it is ready and the player reaches the exit, then
 * closes the old maps one per step.
 */
final class StreamingScene implements Scene
{
    /** The frame at which the preload starts. */
    static final int START_FRAME = 20;
    /** The frame from which the change happens, once the preload is ready. */
    static final int CHANGE_FRAME = 90;

    /**
     * What the step just run was doing.
     */
    enum Phase
    {
        /** The level is played, nothing is loaded. */
        PLAY,
        /** The next level is preloading. */
        PRELOAD,
        /** The step that changed the level. */
        CHANGE,
        /** The old maps are being closed. */
        RELEASE,
        /** Everything is done. */
        DONE
    }

    /** The game. */
    private final StreamingGame game;
    /** The workers. */
    private final WorkerPool workers;
    /** The inbox of the loop. */
    private final Inbox inbox;
    /** The preload, {@code null} before it starts. */
    private LevelPreload preload;
    /** The phase of the step run last. */
    private Phase phase = Phase.PLAY;
    /** The frame. */
    private int frame;
    /** The updates the preload was pending for. */
    private int preloadSteps;
    /** The offset of the second level. */
    private LevelOffset offset = LevelOffset.ZERO;
    /** The failure of the preload, {@code null} if none. */
    private RuntimeException failure;

    /**
     * Creates the scene.
     *
     * @param game The game.
     * @param workers The loading worker pool of the platform.
     * @param inbox The inbox of the game loop.
     */
    StreamingScene(StreamingGame game, WorkerPool workers, Inbox inbox)
    {
        super();

        this.game = game;
        this.workers = workers;
        this.inbox = inbox;
    }

    @Override
    public void enter()
    {
        // Nothing to prepare: the game plays its first level already.
    }

    @Override
    public void update(double stepSeconds)
    {
        game.getWorld().getWorld().update(stepSeconds);
        frame++;
        if (frame == START_FRAME)
        {
            preload = LevelPreload.start(new LevelRequest(game.getResources(),
                                                          LevelStreamingExample.SECOND,
                                                          null,
                                                          game.getObjects().getCheck()),
                                         game.getCache(),
                                         game.getGroup(),
                                         workers,
                                         inbox);
        }
        if (preload != null && phase != Phase.DONE)
        {
            advance();
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        // The measure is about the steps: nothing is drawn.
    }

    @Override
    public void exit()
    {
        if (preload != null && preload.getState() == AsyncState.PENDING)
        {
            preload.cancel();
        }
    }

    @Override
    public void dispose()
    {
        // The game owns what the scene uses.
    }

    /**
     * Advances the preload, then the change and the release.
     */
    private void advance()
    {
        final LevelChange change = game.getChange();
        if (preload.getState() == AsyncState.PENDING)
        {
            preload.update();
            preloadSteps++;
            phase = Phase.PRELOAD;
        }
        else if (preload.getState() == AsyncState.READY && phase == Phase.PRELOAD && frame >= CHANGE_FRAME)
        {
            changeLevel(change);
        }
        else if (preload.getState() == AsyncState.FAILED)
        {
            failure = preload.getFailure();
            phase = Phase.DONE;
        }
        else if (phase == Phase.CHANGE || phase == Phase.RELEASE)
        {
            change.update();
            phase = change.getReleasing() == 0 ? Phase.DONE : Phase.RELEASE;
        }
    }

    /**
     * Changes to the level preloaded, the player having entered the exit of the level played.
     *
     * @param change The change of level.
     */
    private void changeLevel(LevelChange change)
    {
        offset = LevelChange.seamless(findExit(), preload.getLevel());
        final long[] ids = change.change(preload, game.getIds(), game.getMaps(), offset);
        game.play(preload.getLevel(), preload.getMaps(), ids);
        phase = Phase.CHANGE;
    }

    /**
     * Returns the first exit of the level played.
     *
     * @return The exit.
     */
    private LevelExit findExit()
    {
        for (final LevelLayer layer : game.getLevel().layers())
        {
            if (layer instanceof final ObjectLayer objects && !objects.exits().isEmpty())
            {
                return objects.exits().get(0);
            }
        }
        throw new IllegalStateException("The level played has no exit");
    }

    /**
     * Returns the phase of the step run last.
     *
     * @return The phase.
     */
    Phase getPhase()
    {
        return phase;
    }

    /**
     * Returns the number of updates the preload was pending for.
     *
     * @return The number of steps.
     */
    int getPreloadSteps()
    {
        return preloadSteps;
    }

    /**
     * Returns the offset the second level was placed at.
     *
     * @return The offset.
     */
    LevelOffset getOffset()
    {
        return offset;
    }

    /**
     * Returns the failure of the preload.
     *
     * @return The failure, {@code null} if none.
     */
    RuntimeException getFailure()
    {
        return failure;
    }
}
