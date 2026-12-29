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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;

/**
 * The reader of the playtest scripts (playtest-bots.md, "lionengine.playtest, version 1", ADR-0420): the schema of
 * {@link PlaytestSchema}, then the checks against the steps of the script and, when the launcher gives a playtest hook,
 * against the actions of the game the registry holds and the probes of the hook: without a hook a script cannot run,
 * only its form is checked. A refusal is a {@link com.b3dgs.lionengine.DefinitionException} with the line and the
 * field.
 */
final class PlaytestReader implements FormatReader
{
    /** Separator of a message and its value. */
    private static final String COLON = ": ";

    /**
     * Reads a script.
     *
     * @param root The root of the file (not {@code null}).
     * @param registry The registry, its actions and playtest hook (not {@code null}).
     * @return The script.
     * @throws com.b3dgs.lionengine.DefinitionException If the script is not valid.
     */
    static PlaytestScript read(JsonValue root, EditorRegistry registry)
    {
        final Configuration file = new Configuration(root.asObject());
        PlaytestSchema.HEADER.read(file);
        final String level = PlaytestSchema.LEVEL.read(file);
        final Long seed = PlaytestSchema.SEED.isPresent(file) ? PlaytestSchema.SEED.read(file) : null;
        final int steps = checkSteps(file, PlaytestSchema.STEPS.readInt(file), registry.getPlaytest());
        final List<Action> actions = registry.getPlaytest() == null ? null : registry.getActions();
        final List<PlaytestScript.Event> events = readEvents(file, steps, actions);
        final List<PlaytestScript.Expectation> expectations = readExpectations(file, steps, getProbes(registry));
        final List<Integer> frames = readFrames(file, steps);
        file.checkAllRead();
        return new PlaytestScript(level, seed, steps, events, expectations, frames);
    }

    /**
     * Checks the steps of a script against the update rate of the game.
     *
     * @param file The script.
     * @param steps The steps of the script.
     * @param game The hook of the game, {@code null} when the launcher gives none (nothing to check against).
     * @return The steps.
     * @throws IllegalArgumentException If the update rate of the hook is out of range.
     * @throws com.b3dgs.lionengine.DefinitionException If the steps exceed one hour at the rate of the game.
     */
    private static int checkSteps(Configuration file, int steps, PlaytestGame game)
    {
        if (game != null && steps > PlaytestSchema.getMaxSteps(PlaytestRunner.checkRate(game)))
        {
            throw file.createError(PlaytestSchema.STEPS.getName(),
                                   "Steps above one hour at " + game.getUpdateRate() + " steps per second: " + steps);
        }
        return steps;
    }

    /**
     * Returns the types of the probes a script may read.
     *
     * @param registry The registry.
     * @return The types by probe name, {@code null} when the launcher gives no hook (the probes are not checked).
     */
    static Map<String, PlaytestProbe.Type> getProbes(EditorRegistry registry)
    {
        final PlaytestGame game = registry.getPlaytest();
        Map<String, PlaytestProbe.Type> types = null;
        if (game != null)
        {
            types = new HashMap<>();
            for (final PlaytestProbe probe : game.getProbes())
            {
                types.put(probe.name(), probe.type());
            }
            types.put(PlaytestProbe.ENDED, PlaytestProbe.Type.BOOLEAN);
        }
        return types;
    }

    /**
     * Reads the events.
     *
     * @param file The script.
     * @param steps The steps of the script.
     * @param actions The actions of the game, {@code null} not to check them.
     * @return The events.
     */
    private static List<PlaytestScript.Event> readEvents(Configuration file, int steps, List<Action> actions)
    {
        final List<PlaytestScript.Event> events = new ArrayList<>();
        if (PlaytestSchema.INPUT.isPresent(file))
        {
            final Set<String> seen = new HashSet<>();
            int last = 0;
            for (final Configuration entry : PlaytestSchema.INPUT.read(file))
            {
                final PlaytestScript.Event event = readEvent(entry, actions);
                final String name = PlaytestSchema.EVENT_STEP.getName();
                if (event.step() >= steps)
                {
                    throw entry.createError(name, "Step not below the steps of the script" + COLON + event.step());
                }
                if (event.step() < last)
                {
                    throw entry.createError(name, "Step before the step of the event above" + COLON + event.step());
                }
                if (!seen.add(event.step() + " " + event.action()))
                {
                    throw entry.createError(PlaytestSchema.EVENT_ACTION.getName(),
                                            "Two events of one action in one step" + COLON + event.action());
                }
                last = event.step();
                events.add(event);
            }
        }
        return events;
    }

    /**
     * Reads an event.
     *
     * @param entry The event.
     * @param actions The actions of the game, {@code null} not to check them.
     * @return The event.
     */
    private static PlaytestScript.Event readEvent(Configuration entry, List<Action> actions)
    {
        final int step = PlaytestSchema.EVENT_STEP.readInt(entry);
        final String action = PlaytestSchema.EVENT_ACTION.read(entry);
        final ActionKind kind = getKind(entry, actions, action);
        final int change = PlaytestSchema.EVENT_CHANGE.read(entry);
        final PlaytestScript.Event event = switch (change)
        {
            case 1 -> readValue(entry, step, action, kind);
            case 0 -> readDown(entry, step, action, kind);
            default -> readTap(entry, step, action, kind);
        };
        entry.checkAllRead();
        return event;
    }

    /**
     * Reads an event that gives a value to an analog action.
     *
     * @param entry The event.
     * @param step The step.
     * @param action The id of the action.
     * @param kind The kind of the action, {@code null} when the actions are not checked.
     * @return The event.
     */
    private static PlaytestScript.Event readValue(Configuration entry, int step, String action, ActionKind kind)
    {
        final double value = PlaytestSchema.EVENT_VALUE.readDouble(entry);
        checkKind(entry, PlaytestSchema.VALUE_NAME, kind, ActionKind.ANALOG, action);
        return new PlaytestScript.Event(step, action, PlaytestScript.Change.VALUE, value);
    }

    /**
     * Reads an event that presses or releases a digital action.
     *
     * @param entry The event.
     * @param step The step.
     * @param action The id of the action.
     * @param kind The kind of the action, {@code null} when the actions are not checked.
     * @return The event.
     */
    private static PlaytestScript.Event readDown(Configuration entry, int step, String action, ActionKind kind)
    {
        final boolean down = PlaytestSchema.EVENT_DOWN.readBoolean(entry);
        checkKind(entry, PlaytestSchema.DOWN_NAME, kind, ActionKind.DIGITAL, action);
        return new PlaytestScript.Event(step,
                                        action,
                                        down ? PlaytestScript.Change.DOWN : PlaytestScript.Change.UP,
                                        0.0);
    }

    /**
     * Reads an event that presses and releases a digital action in one step.
     *
     * @param entry The event.
     * @param step The step.
     * @param action The id of the action.
     * @param kind The kind of the action, {@code null} when the actions are not checked.
     * @return The event.
     */
    private static PlaytestScript.Event readTap(Configuration entry, int step, String action, ActionKind kind)
    {
        checkTrue(entry, PlaytestSchema.EVENT_TAP.readBoolean(entry), PlaytestSchema.TAP_NAME);
        checkKind(entry, PlaytestSchema.TAP_NAME, kind, ActionKind.DIGITAL, action);
        return new PlaytestScript.Event(step, action, PlaytestScript.Change.TAP, 0.0);
    }

    /**
     * Returns the kind of the action of an event.
     *
     * @param entry The event.
     * @param actions The actions of the game, {@code null} not to check them.
     * @param id The id of the action, as in the bindings files.
     * @return The kind of the action, {@code null} when the actions are not checked.
     */
    private static ActionKind getKind(Configuration entry, List<Action> actions, String id)
    {
        ActionKind kind = null;
        if (actions != null)
        {
            for (final Action action : actions)
            {
                if (action.name().equals(id))
                {
                    kind = action.kind();
                }
            }
            if (kind == null)
            {
                throw entry.createError(PlaytestSchema.EVENT_ACTION.getName(),
                                        "Not an action of the game" + COLON + id);
            }
        }
        return kind;
    }

    /**
     * Checks that a member fits the kind of its action.
     *
     * @param entry The event.
     * @param member The member.
     * @param kind The kind of the action, {@code null} when the actions are not checked.
     * @param fits The kind the member fits.
     * @param id The id of the action.
     */
    private static void checkKind(Configuration entry, String member, ActionKind kind, ActionKind fits, String id)
    {
        if (kind != null && kind != fits)
        {
            throw entry.createError(member, "Not of the kind of the action" + COLON + id);
        }
    }

    /**
     * Checks that a member is {@code true}.
     *
     * @param entry The entry.
     * @param value The value of the member.
     * @param member The member.
     */
    private static void checkTrue(Configuration entry, boolean value, String member)
    {
        if (!value)
        {
            throw entry.createError(member, "Only true is allowed" + COLON + member);
        }
    }

    /**
     * Reads the expectations.
     *
     * @param file The script.
     * @param steps The steps of the script.
     * @param probes The types of the probes, {@code null} not to check them.
     * @return The expectations.
     */
    private static List<PlaytestScript.Expectation> readExpectations(Configuration file,
                                                                     int steps,
                                                                     Map<String, PlaytestProbe.Type> probes)
    {
        final List<PlaytestScript.Expectation> expectations = new ArrayList<>();
        if (PlaytestSchema.EXPECTATIONS.isPresent(file))
        {
            for (final Configuration entry : PlaytestSchema.EXPECTATIONS.read(file))
            {
                expectations.add(new PlaytestExpectationReader(entry, steps, probes).read());
            }
        }
        return expectations;
    }

    /**
     * Reads the steps of the pictures.
     *
     * @param file The script.
     * @param steps The steps of the script.
     * @return The steps of the pictures.
     */
    private static List<Integer> readFrames(Configuration file, int steps)
    {
        final List<Integer> frames = new ArrayList<>();
        if (PlaytestSchema.FRAMES.isPresent(file))
        {
            for (final Integer frame : PlaytestSchema.FRAMES.read(file))
            {
                if (frame.intValue() > steps)
                {
                    throw file.createError(PlaytestSchema.FRAMES.getName(),
                                           "Frame step above the steps of the script" + COLON + frame);
                }
                frames.add(frame);
            }
        }
        return frames;
    }

    /** The registry of the editor. */
    private final EditorRegistry registry;

    /**
     * Creates the reader.
     *
     * @param registry The registry, its actions and playtest hook read when a file is read (not {@code null}).
     */
    PlaytestReader(EditorRegistry registry)
    {
        this.registry = registry;
    }

    @Override
    public void read(DataFile file)
    {
        read(file.root(), registry);
    }
}
