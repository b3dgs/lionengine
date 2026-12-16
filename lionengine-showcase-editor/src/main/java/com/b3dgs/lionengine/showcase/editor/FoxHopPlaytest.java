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
package com.b3dgs.lionengine.showcase.editor;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.editor.PlaytestContext;
import com.b3dgs.lionengine.editor.PlaytestGame;
import com.b3dgs.lionengine.editor.PlaytestProbe;
import com.b3dgs.lionengine.editor.PlaytestRun;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.showcase.meadow.ScriptedPlay;

/**
 * The playtest hook of Fox Hop (playtest-bots.md batch 3, ADR-0422): the play of the meadow at its level file, read
 * through the resources of the editor, stepped by the input of a script, its values given as the probes {@code x},
 * {@code y}, {@code grounded}, {@code state}, {@code lives}, {@code health}, {@code coins}, {@code score},
 * {@code time} and the events of {@link ScriptedPlay#EVENTS}; the play ends once the meadow is cleared or over.
 */
final class FoxHopPlaytest implements PlaytestGame
{
    /** Probe of the horizontal position. */
    static final String X = "x";
    /** Probe of the vertical position. */
    static final String Y = "y";
    /** Probe of the ground. */
    static final String GROUNDED = "grounded";
    /** Probe of the state. */
    static final String STATE = "state";
    /** Probe of the lives. */
    static final String LIVES = "lives";
    /** Probe of the health. */
    static final String HEALTH = "health";
    /** Probe of the coins. */
    static final String COINS = "coins";
    /** Probe of the score. */
    static final String SCORE = "score";
    /** Probe of the time. */
    static final String TIME = "time";
    /** Unit of a position. */
    private static final String METERS = "m";
    /** No unit. */
    private static final String NONE = "";
    /** The probes. */
    private static final List<PlaytestProbe> PROBES = createProbes();

    /**
     * Creates the probes.
     *
     * @return The probes, the values then the events.
     */
    private static List<PlaytestProbe> createProbes()
    {
        final List<PlaytestProbe> probes = new ArrayList<>();
        probes.add(PlaytestProbe.number(X, METERS, "The center of the fox, from the left of the level."));
        probes.add(PlaytestProbe.number(Y, METERS, "The center of the fox, from the bottom of the level."));
        probes.add(PlaytestProbe.bool(GROUNDED, "Whether the fox stands on the ground."));
        probes.add(PlaytestProbe.text(STATE, "The state of the play: READY, PLAYING, DYING, CLEARED or OVER."));
        probes.add(PlaytestProbe.number(LIVES, NONE, "The lives left, the current one included."));
        probes.add(PlaytestProbe.number(HEALTH, NONE, "The health of the fox."));
        probes.add(PlaytestProbe.number(COINS, NONE, "The coins taken."));
        probes.add(PlaytestProbe.number(SCORE, NONE, "The score."));
        probes.add(PlaytestProbe.number(TIME, "s", "The time the fox ran."));
        for (final String event : ScriptedPlay.EVENTS)
        {
            probes.add(PlaytestProbe.event(event, "The event " + event + " of the meadow happened in the step."));
        }
        return List.copyOf(probes);
    }

    /**
     * Creates the hook.
     */
    FoxHopPlaytest()
    {
        super();
    }

    @Override
    public List<PlaytestProbe> getProbes()
    {
        return PROBES;
    }

    @Override
    public PlaytestRun start(PlaytestContext context)
    {
        return new Run(ScriptedPlay.start(context.platform(),
                                          context.backend(),
                                          context.resources(),
                                          context.level(),
                                          context.log()));
    }

    /**
     * A run of the meadow.
     */
    private static final class Run implements PlaytestRun
    {
        /** The play. */
        private final ScriptedPlay play;

        /**
         * Creates a run.
         *
         * @param play The play.
         */
        Run(ScriptedPlay play)
        {
            this.play = play;
        }

        @Override
        public void step(ActionFrame input)
        {
            play.step(input);
        }

        @Override
        public Object getValue(String probe)
        {
            return switch (probe)
            {
                case X -> Double.valueOf(play.getX());
                case Y -> Double.valueOf(play.getY());
                case GROUNDED -> Boolean.valueOf(play.isGrounded());
                case STATE -> play.getState();
                case LIVES -> Integer.valueOf(play.getLives());
                case HEALTH -> Integer.valueOf(play.getHealth());
                case COINS -> Integer.valueOf(play.getCoins());
                case SCORE -> Integer.valueOf(play.getScore());
                case TIME -> Double.valueOf(play.getTime());
                default -> Boolean.valueOf(play.hasEvent(probe));
            };
        }

        @Override
        public boolean isEnded()
        {
            return play.isEnded();
        }

        @Override
        public void draw()
        {
            play.draw();
        }

        @Override
        public void close()
        {
            play.close();
        }
    }
}
