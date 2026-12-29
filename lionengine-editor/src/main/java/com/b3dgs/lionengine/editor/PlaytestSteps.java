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
package com.b3dgs.lionengine.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;

/**
 * The steps of one run of a {@link PlaytestRunner} (playtest-bots.md, "The run", ADR-0420).
 */
final class PlaytestSteps
{
    /** The registry, its logical frame and actions. */
    private final EditorRegistry registry;
    /** The probes of the game. */
    private final List<PlaytestProbe> probes;
    /** The update rate of the game, in steps per second. */
    private final int rate;
    /** The script. */
    private final PlaytestScript script;
    /** The run of the game. */
    private final PlaytestRun run;
    /** The steps whose picture is drawn. */
    private final List<Integer> frames;
    /** The backend the pictures are captured from. */
    private final AwtRenderBackend backend;
    /** The expectations. */
    private final PlaytestChecks checks;
    /** The events of the game. */
    private final List<PlaytestResult.Happened> events = new ArrayList<>();
    /** The pictures drawn. */
    private final List<PlaytestResult.Frame> drawn = new ArrayList<>();
    /** The last step whose picture is asked. */
    private final int lastFrame;
    /** The values of the probes. */
    private final PlaytestValues values;

    /**
     * Creates the steps.
     *
     * @param registry The registry, its logical frame and actions.
     * @param probes The probes of the game.
     * @param rate The update rate of the game, in steps per second.
     * @param script The script.
     * @param run The run of the game.
     * @param frames The steps whose picture is drawn.
     * @param backend The backend the pictures are captured from.
     */
    PlaytestSteps(EditorRegistry registry,
                  List<PlaytestProbe> probes,
                  int rate,
                  PlaytestScript script,
                  PlaytestRun run,
                  List<Integer> frames,
                  AwtRenderBackend backend)
    {
        this.registry = registry;
        this.probes = probes;
        this.rate = rate;
        this.script = script;
        this.run = run;
        this.frames = frames;
        this.backend = backend;
        checks = new PlaytestChecks(script.expectations());
        values = new PlaytestValues(probes);
        int last = -1;
        for (final Integer frame : frames)
        {
            last = Math.max(last, frame.intValue());
        }
        lastFrame = last;
    }

    /**
     * Runs the steps.
     *
     * @return The result.
     */
    PlaytestResult run()
    {
        final PlaytestTimeline timeline = new PlaytestTimeline(registry.getActions(), script.events());
        int step = 0;
        Map<String, Object> state = observe(step);
        PlaytestResult.Stop stop = stopOf(step, state);
        while (stop == null)
        {
            run.step(timeline.next(step));
            step++;
            state = observe(step);
            stop = stopOf(step, state);
        }
        return new PlaytestResult(rate, step, stop, checks.finish(step, state), events, state, drawn);
    }

    /**
     * Reads the probes after a step, checks the expectations, lists the events and draws the picture asked.
     *
     * @param step The step.
     * @return The values of the probes.
     */
    private Map<String, Object> observe(int step)
    {
        final Map<String, Object> state = read(step);
        for (final PlaytestProbe probe : probes)
        {
            if (probe.event() && Boolean.TRUE.equals(state.get(probe.name())))
            {
                events.add(new PlaytestResult.Happened(step, probe.name()));
            }
        }
        checks.check(step, state);
        if (frames.contains(Integer.valueOf(step)))
        {
            run.draw();
            final int width = registry.getLogicalWidth();
            final int height = registry.getLogicalHeight();
            final int[] pixels = new int[width * height];
            backend.capture(FrameSource.LOGICAL, pixels);
            final PixelBuffer picture = new PixelBuffer(width, height);
            picture.setPixels(pixels);
            drawn.add(new PlaytestResult.Frame(step, picture));
        }
        return state;
    }

    /**
     * Reads the probes of the run.
     *
     * @param step The step.
     * @return The values by name, in the order of the probes, {@value PlaytestProbe#ENDED} last.
     * @throws IllegalStateException If the run writes a value the game does not declare so, or misses one in its
     *             first state.
     */
    private Map<String, Object> read(int step)
    {
        if (step == 0)
        {
            run.read(values);
            values.checkWritten();
        }
        else
        {
            values.begin();
            run.read(values);
        }
        final Map<String, Object> state = values.copy();
        state.put(PlaytestProbe.ENDED, Boolean.valueOf(run.isEnded()));
        return state;
    }

    /**
     * Tells why the run stops after a step.
     *
     * @param step The step.
     * @param state The values of the probes after that step.
     * @return Why it stops, {@code null} to go on.
     */
    private PlaytestResult.Stop stopOf(int step, Map<String, Object> state)
    {
        final PlaytestResult.Stop stop;
        if (Boolean.TRUE.equals(state.get(PlaytestProbe.ENDED)))
        {
            stop = PlaytestResult.Stop.ENDED;
        }
        else if (checks.isDecided() && step >= lastFrame)
        {
            stop = PlaytestResult.Stop.DECIDED;
        }
        else if (step >= script.steps())
        {
            stop = PlaytestResult.Stop.STEPS;
        }
        else
        {
            stop = null;
        }
        return stop;
    }
}
