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

import java.util.List;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The schema of the playtest scripts, {@code "format": "lionengine.playtest"}, version {@value #VERSION}
 * (playtest-bots.md decision 2, ADR-0420): what {@code schema} exports and {@code validate} checks, before the checks
 * against the actions and probes of the game ({@link PlaytestReader}).
 */
final class PlaytestSchema
{
    /** The format of a script. */
    static final String FORMAT = "lionengine.playtest";
    /** The version of the format. */
    static final int VERSION = 1;
    /** The seconds of a run at most: the most steps of a run are one hour at the rate of the game. */
    static final int MAX_SECONDS = 3600;
    /** The most steps of a run whatever the rate: one hour at the largest rate; the reader applies the game's. */
    static final int MAX_STEPS = MAX_SECONDS * LoopConfig.MAX_UPDATE_RATE;
    /** The most pictures of a run. */
    static final int MAX_FRAMES = 16;

    /** The member of a held or released action. */
    static final String DOWN_NAME = "down";
    /** The member of an analog value. */
    static final String VALUE_NAME = "value";
    /** The member of a tap. */
    static final String TAP_NAME = "tap";
    /** The member of an equality. */
    static final String EQUALS_NAME = "equals";
    /** The member of a lower bound. */
    static final String AT_LEAST_NAME = "atLeast";
    /** The member of an upper bound. */
    static final String AT_MOST_NAME = "atMost";
    /** The member of a check at a step. */
    static final String AT_NAME = "at";
    /** The member of a check by a step. */
    static final String BY_NAME = "by";
    /** The member of a check at every step. */
    static final String ALWAYS_NAME = "always";
    /** Description of a step. */
    private static final String STEP_DESCRIPTION = "Step, from 0 (the state before the first update), at most the"
                                                   + " steps of the script.";

    /** An event of the input timeline. */
    static final Schema EVENT = new Schema();
    /** The step of an event. */
    static final Parameter<Integer> EVENT_STEP = EVENT.integer("step")
                                                      .description("Step whose update the event applies before, from"
                                                                   + " 0, below the steps of the script; the events"
                                                                   + " in order of step.")
                                                      .min(Integer.valueOf(0))
                                                      .max(Integer.valueOf(MAX_STEPS - 1))
                                                      .required();
    /** The action of an event. */
    static final Parameter<String> EVENT_ACTION = EVENT.text("action")
                                                       .minLength(1)
                                                       .description("Id of an action of the game.")
                                                       .required();
    /** A digital action held or released. */
    static final Parameter<Boolean> EVENT_DOWN = EVENT.bool(DOWN_NAME)
                                                      .description("A digital action held (true) or released"
                                                                   + " (false) from this step.")
                                                      .optional();
    /** An analog value. */
    static final Parameter<Double> EVENT_VALUE = EVENT.real(VALUE_NAME)
                                                      .description("The value of an analog action from this step.")
                                                      .min(Double.valueOf(-1.0))
                                                      .max(Double.valueOf(1.0))
                                                      .optional();
    /** A tap. */
    static final Parameter<Boolean> EVENT_TAP = EVENT.bool(TAP_NAME)
                                                     .description("A digital action pressed and released in this"
                                                                  + " step; true only.")
                                                     .optional();
    /** What an event changes. */
    static final Alternatives EVENT_CHANGE = EVENT.alternatives("change")
                                                  .description("What the event changes: a digital action held or"
                                                               + " released, a tap, or an analog value.")
                                                  .alternative(DOWN_NAME, EVENT_DOWN)
                                                  .alternative(VALUE_NAME, EVENT_VALUE)
                                                  .alternative(TAP_NAME, EVENT_TAP)
                                                  .required();

    /** An expectation. */
    static final Schema EXPECT = new Schema();
    /** The probe of an expectation. */
    static final Parameter<String> EXPECT_PROBE = EXPECT.text("probe")
                                                        .minLength(1)
                                                        .description("Name of a probe of the game, or ended.")
                                                        .required();
    /** A number compared. */
    static final Parameter<Double> EQUALS_NUMBER = EXPECT.real(EQUALS_NAME).form();
    /** A boolean compared. */
    static final Parameter<Boolean> EQUALS_BOOLEAN = EXPECT.bool(EQUALS_NAME).form();
    /** A text compared. */
    static final Parameter<String> EQUALS_TEXT = EXPECT.text(EQUALS_NAME).form();
    /** The value a probe equals. */
    static final Parameter<Object> EXPECT_EQUALS = EXPECT.union(EQUALS_NAME, EQUALS_NUMBER, EQUALS_BOOLEAN, EQUALS_TEXT)
                                                         .description("The value the probe equals: a number, a"
                                                                      + " boolean or a text, of the type of the"
                                                                      + " probe.")
                                                         .optional();
    /** The lower bound of a number. */
    static final Parameter<Double> EXPECT_AT_LEAST = EXPECT.real(AT_LEAST_NAME)
                                                           .description("The least value of a number probe.")
                                                           .optional();
    /** The upper bound of a number. */
    static final Parameter<Double> EXPECT_AT_MOST = EXPECT.real(AT_MOST_NAME)
                                                          .description("The largest value of a number probe.")
                                                          .optional();
    /** The comparison of an expectation. */
    static final Alternatives EXPECT_COMPARISON = EXPECT.alternatives("comparison")
                                                        .description("How the probe is compared.")
                                                        .alternative(EQUALS_NAME, EXPECT_EQUALS)
                                                        .alternative(AT_LEAST_NAME, EXPECT_AT_LEAST)
                                                        .alternative(AT_MOST_NAME, EXPECT_AT_MOST)
                                                        .required();
    /** A check at a step. */
    static final Parameter<Integer> EXPECT_AT = EXPECT.integer(AT_NAME)
                                                      .description("Checked after this step. " + STEP_DESCRIPTION)
                                                      .min(Integer.valueOf(0))
                                                      .max(Integer.valueOf(MAX_STEPS))
                                                      .optional();
    /** A check by a step. */
    static final Parameter<Integer> EXPECT_BY = EXPECT.integer(BY_NAME)
                                                      .description("Passed at the first step it holds, failed after"
                                                                   + " this step if it never held. "
                                                                   + STEP_DESCRIPTION)
                                                      .min(Integer.valueOf(0))
                                                      .max(Integer.valueOf(MAX_STEPS))
                                                      .optional();
    /** A check at every step. */
    static final Parameter<Boolean> EXPECT_ALWAYS = EXPECT.bool(ALWAYS_NAME)
                                                          .description("Checked after every step, failed at the"
                                                                       + " first step it does not hold; true only.")
                                                          .optional();
    /** The moment of an expectation. */
    static final Alternatives EXPECT_MOMENT = EXPECT.alternatives("moment")
                                                    .description("When the probe is compared.")
                                                    .alternative(AT_NAME, EXPECT_AT)
                                                    .alternative(BY_NAME, EXPECT_BY)
                                                    .alternative(ALWAYS_NAME, EXPECT_ALWAYS)
                                                    .required();

    /** The schema of a script. */
    static final Schema SCHEMA = new Schema();
    /** The format. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(Integer.valueOf(1))
                                                         .max(Integer.valueOf(VERSION))
                                                         .required();
    /** The level. */
    static final Parameter<String> LEVEL = SCHEMA.resourceKey("level")
                                                 .minLength(1)
                                                 .description("Key of the level file the game plays.")
                                                 .required();
    /** The seed. */
    static final Parameter<Long> SEED = SCHEMA.longInteger("seed")
                                              .description("Seed of the run; the game's own seed when absent.")
                                              .optional();
    /** The steps. */
    static final Parameter<Integer> STEPS = SCHEMA.integer("steps")
                                                  .description("The most steps the run takes, of one step of the"
                                                                + " game each, at most one hour at its update"
                                                                + " rate.")
                                                  .min(Integer.valueOf(1))
                                                  .max(Integer.valueOf(MAX_STEPS))
                                                  .required();
    /** The input timeline. */
    static final Parameter<List<Configuration>> INPUT = SCHEMA.object("input", EVENT)
                                                              .list()
                                                              .description("The events of the input, in order of"
                                                                           + " step; nothing pressed when absent.")
                                                              .optional();
    /** The expectations. */
    static final Parameter<List<Configuration>> EXPECTATIONS = SCHEMA.object("expect", EXPECT)
                                                                     .list()
                                                                     .description("The expectations; the run only"
                                                                                  + " reports when absent.")
                                                                     .optional();
    /** The steps whose picture is drawn. */
    static final Parameter<List<Integer>> FRAMES = SCHEMA.integer("frames")
                                                         .min(Integer.valueOf(0))
                                                         .max(Integer.valueOf(MAX_STEPS))
                                                         .list()
                                                         .maxCount(MAX_FRAMES)
                                                         .description("The steps whose picture is drawn, at most "
                                                                      + MAX_FRAMES + ", each at most the steps.")
                                                         .optional();

    static
    {
        SCHEMA.close();
    }

    /**
     * Returns the most steps of a script for a game.
     *
     * @param rate The update rate of the game, in steps per second.
     * @return One hour of steps at the rate.
     */
    static int getMaxSteps(int rate)
    {
        return MAX_SECONDS * rate;
    }

    /**
     * Private constructor.
     */
    private PlaytestSchema()
    {
        throw new UnsupportedOperationException();
    }
}
