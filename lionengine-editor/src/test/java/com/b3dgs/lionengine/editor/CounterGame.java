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

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A game for the playtest tests: a counter raised at each step {@value #GO} is held, the value of the analog action
 * {@value #PUSH}, a label, a flag and the event {@value #TICK} when {@value #GO} is pressed; the play ends once the
 * counter reaches its end.
 */
final class CounterGame implements PlaytestGame, EditorExtension
{
    /** The digital action. */
    static final String GO = "go";
    /** The analog action. */
    static final String PUSH = "push";
    /** The probe of the counter. */
    static final String COUNT = "count";
    /** The probe of the label. */
    static final String LABEL = "label";
    /** The probe of the flag. */
    static final String BIG = "big";
    /** The event. */
    static final String TICK = "tick";
    /** The counter from which the label is high and the flag set. */
    static final int HIGH = 5;
    /** The digital action. */
    static final Action GO_ACTION = new Action(0, GO, ActionKind.DIGITAL);
    /** The analog action. */
    static final Action PUSH_ACTION = new Action(1, PUSH, ActionKind.ANALOG);

    /** The counter that ends the play. */
    private final int end;
    /** {@code true} to give a text for the counter. */
    private final boolean wrong;
    /** The update rate of the game. */
    private final int rate;
    /** The last context given. */
    private PlaytestContext context;
    /** The runs closed. */
    private int closed;

    /**
     * Creates the game.
     *
     * @param end The counter that ends the play.
     * @param wrong {@code true} to give a text for the counter.
     * @param rate The update rate of the game, in steps per second.
     */
    CounterGame(int end, boolean wrong, int rate)
    {
        this.end = end;
        this.wrong = wrong;
        this.rate = rate;
    }

    /**
     * Creates the game at the default rate.
     *
     * @param end The counter that ends the play.
     * @param wrong {@code true} to give a text for the counter.
     */
    CounterGame(int end, boolean wrong)
    {
        this(end, wrong, 60);
    }

    /**
     * Creates the game.
     *
     * @param end The counter that ends the play.
     */
    CounterGame(int end)
    {
        this(end, false);
    }

    @Override
    public void register(EditorRegistry registry)
    {
        registry.addAction(GO_ACTION);
        registry.addAction(PUSH_ACTION);
        registry.setLogicalFrame(32, 16);
        registry.setPlaytest(this);
    }

    @Override
    public int getUpdateRate()
    {
        return rate;
    }

    @Override
    public List<PlaytestProbe> getProbes()
    {
        return List.of(PlaytestProbe.number(COUNT, "", "The counter."),
                       PlaytestProbe.number(PUSH, "", "The value of push."),
                       PlaytestProbe.text(LABEL, "low, else high from 5."),
                       PlaytestProbe.bool(BIG, "The counter from 5."),
                       PlaytestProbe.event(TICK, "Go pressed."));
    }

    @Override
    public PlaytestRun start(PlaytestContext context)
    {
        this.context = context;
        if ("refused.json".equals(context.level().path()))
        {
            throw new IllegalArgumentException("Level refused");
        }
        return new Run(context);
    }

    /**
     * Returns the last context given.
     *
     * @return The context.
     */
    PlaytestContext getContext()
    {
        return context;
    }

    /**
     * Returns the runs closed.
     *
     * @return The count.
     */
    int getClosed()
    {
        return closed;
    }

    /**
     * A run of the counter.
     */
    private final class Run implements PlaytestRun
    {
        /** The context. */
        private final PlaytestContext context;
        /** The counter. */
        private int count;
        /** The push. */
        private double push;
        /** The event. */
        private boolean tick;

        /**
         * Creates a run.
         *
         * @param context The context.
         */
        Run(PlaytestContext context)
        {
            this.context = context;
        }

        @Override
        public void step(ActionFrame input)
        {
            if (input.isDown(GO_ACTION))
            {
                count++;
            }
            tick = input.wasPressed(GO_ACTION);
            push = input.getValue(PUSH_ACTION);
        }

        @Override
        public Object getValue(String probe)
        {
            return switch (probe)
            {
                case COUNT -> wrong ? "many" : Integer.valueOf(count);
                case PUSH -> Double.valueOf(push);
                case LABEL -> count >= HIGH ? "high" : "low";
                case BIG -> Boolean.valueOf(count >= HIGH);
                case TICK -> Boolean.valueOf(tick);
                default -> throw new IllegalArgumentException(probe);
            };
        }

        @Override
        public boolean isEnded()
        {
            return count >= end;
        }

        @Override
        public void draw()
        {
            final CommandBuffer commands = new CommandBuffer(32, 16, 1);
            final int pixel = context.backend().getTextureStore().create(1, 1, new int[]
            {
                0xFFFFFFFF
            });
            commands.add(pixel, 0, 0, 1, 1).scale(count, 1.0F);
            context.backend().present(commands);
            context.backend().getTextureStore().release(pixel);
        }

        @Override
        public void close()
        {
            closed++;
        }
    }
}
