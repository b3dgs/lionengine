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
package com.b3dgs.lionengine.examples.editing;

import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.ParticleReloader;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * The game of {@link LiveEditExample}: an emitter of dust built from the particle file, stepped when the editor says
 * so; posts the change.
 */
final class LiveEditGame implements UpdateCallback, RenderCallback, AutoCloseable
{
    /** Capacity of the emitter. */
    private static final int CAPACITY = 64;
    /** Seed of the random source. */
    private static final long SEED = 7L;

    /** The clock of the loop. */
    private final SimulatedClock clock = new SimulatedClock();
    /** The reloader of the particle files. */
    private final ParticleReloader reloader;
    /** The emitter. */
    private final ParticleEmitter emitter;
    /** The change the editor posts: the rate replaced. */
    private final OperationGroup change = new OperationGroup(List.of(Operation.replace("/rate",
                                                                                         LiveEditExample.NEW_RATE)),
                                                             "rate");
    /** The editor, set before the first step. */
    private LiveEditor editor;
    /** Steps run. */
    private int steps;
    /** First step at which the emitter had the new rate. */
    private int changedAt;

    /**
     * Creates the game: its emitter and the reloader that knows it.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    LiveEditGame(Resources resources, TextureStore textures)
    {
        reloader = new ParticleReloader(resources);
        emitter = new ParticleEmitter(new ParticleLoader(resources).load(LiveEditExample.DUST),
                                      CAPACITY,
                                      new RandomSource(SEED),
                                      textures);
        reloader.add(LiveEditExample.DUST, emitter);
        emitter.start();
    }

    /**
     * Returns the clock of the loop.
     *
     * @return The clock.
     */
    SimulatedClock getClock()
    {
        return clock;
    }

    /**
     * Returns the reloader of the particle files.
     *
     * @return The reloader.
     */
    ParticleReloader getReloader()
    {
        return reloader;
    }

    /**
     * Sets the editor.
     *
     * @param editor The editor.
     */
    void setEditor(LiveEditor editor)
    {
        this.editor = editor;
    }

    /**
     * Returns the steps run.
     *
     * @return The steps.
     */
    int getSteps()
    {
        return steps;
    }

    /**
     * Returns the first step at which the emitter had the new rate.
     *
     * @return The step, {@code 0} if none.
     */
    int getChangedAt()
    {
        return changedAt;
    }

    /**
     * Returns the rate of the emitter.
     *
     * @return The rate, in particles per second.
     */
    double getRate()
    {
        return emitter.getDefinition().getRate();
    }

    @Override
    public void update(double seconds)
    {
        steps++;
        if (editor.stepsWorld())
        {
            emitter.update(seconds);
        }
        if (changedAt == 0 && Math.round(emitter.getDefinition().getRate()) == LiveEditExample.NEW_RATE)
        {
            changedAt = steps;
        }
        if (steps == LiveEditExample.CHANGE_STEP)
        {
            editor.post(LiveEditExample.DUST, change);
        }
    }

    @Override
    public void render(double alpha, double elapsedSeconds)
    {
        // Headless: nothing drawn.
    }

    @Override
    public void close()
    {
        reloader.remove(LiveEditExample.DUST, emitter);
        emitter.close();
    }
}
