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

import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;

/**
 * The input of each step of a run, from the timeline of a script (playtest-bots.md, "The input of a step", ADR-0420):
 * an action is down from its {@code down: true} step to its {@code down: false} step, pressed in the first and released
 * in the second; a tap is pressed and released in its step, up; an analog action keeps its last value. Allocates
 * nothing per step.
 */
final class PlaytestTimeline
{
    /** Edge bit: pressed in the step. */
    private static final int PRESSED = 1;
    /** Edge bit: released in the step. */
    private static final int RELEASED = 1 << 1;

    /** The actions of the game. */
    private final List<Action> actions;
    /** The events, in order of step. */
    private final List<PlaytestScript.Event> events;
    /** The frame given to the game, reused. */
    private final ActionFrame frame;
    /** Whether each action is down, by index in the actions. */
    private final boolean[] down;
    /** The edges of the step of each action, by index in the actions: {@link #PRESSED}, {@link #RELEASED}. */
    private final int[] edges;
    /** The value of each analog action, by index in the actions. */
    private final double[] values;
    /** The index of the next event. */
    private int next;

    /**
     * Creates the timeline.
     *
     * @param actions The actions of the game.
     * @param events The events, in order of step.
     */
    PlaytestTimeline(List<Action> actions, List<PlaytestScript.Event> events)
    {
        this.actions = List.copyOf(actions);
        this.events = events;
        frame = new ActionFrame(actions);
        down = new boolean[actions.size()];
        edges = new int[actions.size()];
        values = new double[actions.size()];
    }

    /**
     * Returns the input of the update after a step: the events of that step applied.
     *
     * @param step The step before the update, from {@code 0}, increasing by one at each call.
     * @return The frame of the update, reused by the next call.
     */
    ActionFrame next(int step)
    {
        Arrays.fill(edges, 0);
        while (next < events.size() && events.get(next).step() == step)
        {
            apply(events.get(next));
            next++;
        }
        final int count = actions.size();
        for (int i = 0; i < count; i++)
        {
            final Action action = actions.get(i);
            if (action.kind() == ActionKind.ANALOG)
            {
                frame.setValue(action, values[i]);
            }
            else
            {
                frame.setDigital(action, down[i], (edges[i] & PRESSED) != 0, (edges[i] & RELEASED) != 0);
            }
        }
        return frame;
    }

    /**
     * Applies an event.
     *
     * @param event The event.
     */
    private void apply(PlaytestScript.Event event)
    {
        int index = 0;
        while (!actions.get(index).name().equals(event.action()))
        {
            index++;
        }
        switch (event.change())
        {
            case DOWN -> press(index);
            case UP -> release(index);
            case TAP ->
            {
                edges[index] |= PRESSED | RELEASED;
                down[index] = false;
            }
            default -> values[index] = event.value();
        }
    }

    /**
     * Holds an action down, pressed in this step if it was up.
     *
     * @param index The place of the action.
     */
    private void press(int index)
    {
        if (!down[index])
        {
            edges[index] |= PRESSED;
        }
        down[index] = true;
    }

    /**
     * Lets an action go, released in this step if it was down.
     *
     * @param index The place of the action.
     */
    private void release(int index)
    {
        if (down[index])
        {
            edges[index] |= RELEASED;
        }
        down[index] = false;
    }
}
