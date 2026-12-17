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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The run of a playtest script (playtest-bots.md, "The run", ADR-0420): the play scene of the game built by its hook
 * on an off-screen {@link ViewPlatform} with the AWT renderer, at the logical frame of the registry; step {@code 0} the
 * state before the first update; then for each step the input of the timeline, one update, the probes read, the
 * expectations checked and the pictures of that step drawn; stopped after the steps of the script, once every
 * expectation is decided and no picture is left, or when the play ended.
 */
final class PlaytestRunner
{
    /** The registry, its logical frame and actions. */
    private final EditorRegistry registry;
    /** The hook of the game. */
    private final PlaytestGame game;
    /** The update rate of the game, in steps per second. */
    private final int rate;
    /** The probes of the game. */
    private final List<PlaytestProbe> probes;

    /**
     * Checks the update rate of a hook.
     *
     * @param game The hook (not {@code null}).
     * @return The rate, in steps per second.
     * @throws IllegalArgumentException If the rate is outside the range of {@link LoopConfig}.
     */
    static int checkRate(PlaytestGame game)
    {
        final int value = game.getUpdateRate();
        if (value < LoopConfig.MIN_UPDATE_RATE || value > LoopConfig.MAX_UPDATE_RATE)
        {
            throw new IllegalArgumentException("Update rate of the game out of range [" + LoopConfig.MIN_UPDATE_RATE
                                               + ", " + LoopConfig.MAX_UPDATE_RATE + "]: " + value);
        }
        return value;
    }

    /**
     * Creates a runner.
     *
     * @param registry The registry (not {@code null}).
     * @param game The hook of the game (not {@code null}).
     * @throws IllegalArgumentException If the update rate of the hook is out of range.
     */
    PlaytestRunner(EditorRegistry registry, PlaytestGame game)
    {
        this.registry = registry;
        this.game = game;
        rate = checkRate(game);
        probes = List.copyOf(game.getProbes());
    }

    /**
     * Runs a script.
     *
     * @param script The script, read against the registry (not {@code null}).
     * @param resources The resources the level is read with (not {@code null}).
     * @param pictures {@code true} to draw the pictures the script asks.
     * @return The result.
     * @throws IllegalArgumentException If the hook refuses the level.
     * @throws IllegalStateException If the game gives a value not of the type of its probe.
     * @throws com.b3dgs.lionengine.DefinitionException If the level or a file it names is refused.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    PlaytestResult run(PlaytestScript script, Resources resources, boolean pictures)
    {
        final Log log = new Log();
        final ViewPlatform platform = new ViewPlatform(registry.getLogicalWidth(),
                                                       registry.getLogicalHeight(),
                                                       log.getSink());
        try
        {
            final AwtRenderBackend backend = new AwtRenderBackend(platform);
            platform.attach(backend);
            final PlaytestContext context = new PlaytestContext(new ResourceKey(script.level()),
                                                                resources,
                                                                script.seed(),
                                                                platform,
                                                                backend,
                                                                log);
            try (PlaytestRun run = game.start(context))
            {
                return new Steps(script, run, pictures ? script.frames() : List.of(), backend).run();
            }
        }
        finally
        {
            platform.close();
        }
    }

    /**
     * Reads the values of the probes.
     *
     * @param run The run.
     * @return The values by name, in the order of the probes, {@value PlaytestProbe#ENDED} last.
     * @throws IllegalStateException If a value is not of the type of its probe.
     */
    private Map<String, Object> read(PlaytestRun run)
    {
        final Map<String, Object> values = new LinkedHashMap<>();
        for (final PlaytestProbe probe : probes)
        {
            final Object value = run.getValue(probe.name());
            values.put(probe.name(), checked(probe, value));
        }
        values.put(PlaytestProbe.ENDED, Boolean.valueOf(run.isEnded()));
        return values;
    }

    /**
     * Checks the type of a value of a probe.
     *
     * @param probe The probe.
     * @param value The value the game gave.
     * @return The value, a number as a {@link Double}.
     * @throws IllegalStateException If the value is not of the type of the probe.
     */
    private static Object checked(PlaytestProbe probe, Object value)
    {
        final Object checked;
        if (probe.type() == PlaytestProbe.Type.NUMBER && value instanceof final Number number)
        {
            checked = Double.valueOf(number.doubleValue());
        }
        else if (probe.type() == PlaytestProbe.Type.BOOLEAN && value instanceof Boolean
                 || probe.type() == PlaytestProbe.Type.TEXT && value instanceof String)
        {
            checked = value;
        }
        else
        {
            throw new IllegalStateException("Value of the probe " + probe.name() + " not a " + probe.type() + ": "
                                            + value);
        }
        return checked;
    }

    /**
     * The steps of one run.
     */
    private final class Steps
    {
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

        /**
         * Creates the steps.
         *
         * @param script The script.
         * @param run The run of the game.
         * @param frames The steps whose picture is drawn.
         * @param backend The backend the pictures are captured from.
         */
        Steps(PlaytestScript script, PlaytestRun run, List<Integer> frames, AwtRenderBackend backend)
        {
            this.script = script;
            this.run = run;
            this.frames = frames;
            this.backend = backend;
            checks = new PlaytestChecks(script.expectations());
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
            Map<String, Object> values = observe(step);
            PlaytestResult.Stop stop = stopOf(step, values);
            while (stop == null)
            {
                run.step(timeline.next(step));
                step++;
                values = observe(step);
                stop = stopOf(step, values);
            }
            return new PlaytestResult(rate, step, stop, checks.finish(step, values), events, values, drawn);
        }

        /**
         * Reads the probes after a step, checks the expectations, lists the events and draws the picture asked.
         *
         * @param step The step.
         * @return The values of the probes.
         */
        private Map<String, Object> observe(int step)
        {
            final Map<String, Object> values = read(run);
            for (final PlaytestProbe probe : probes)
            {
                if (probe.event() && Boolean.TRUE.equals(values.get(probe.name())))
                {
                    events.add(new PlaytestResult.Happened(step, probe.name()));
                }
            }
            checks.check(step, values);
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
            return values;
        }

        /**
         * Tells why the run stops after a step.
         *
         * @param step The step.
         * @param values The values of the probes after that step.
         * @return Why it stops, {@code null} to go on.
         */
        private PlaytestResult.Stop stopOf(int step, Map<String, Object> values)
        {
            final PlaytestResult.Stop stop;
            if (Boolean.TRUE.equals(values.get(PlaytestProbe.ENDED)))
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
}
