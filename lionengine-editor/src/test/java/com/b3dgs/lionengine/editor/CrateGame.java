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

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * A game for the playtest tools of the agent server: its level read through the resources of the context, the probe
 * {@value #CRATE_X} the x of the first object of the second layer, the probe {@value #RUN} the steps
 * {@code runRight} is held.
 */
final class CrateGame implements PlaytestGame
{
    /** The probe of the x of the crate. */
    static final String CRATE_X = "crateX";
    /** The probe of the steps run. */
    static final String RUN = "run";
    /** The level the game refuses. */
    static final String REFUSED = "refused.json";
    /** The action held. */
    private static final Action RUN_RIGHT = new Action(2, "runRight", ActionKind.DIGITAL);
    /** The actions of the game. */
    static final List<Action> ACTIONS = List.of(new Action(1, "runLeft", ActionKind.DIGITAL), RUN_RIGHT);

    /**
     * Creates the game.
     */
    CrateGame()
    {
        super();
    }

    @Override
    public List<PlaytestProbe> getProbes()
    {
        return List.of(PlaytestProbe.number(CRATE_X, "m", "The x of the crate in the level."),
                       PlaytestProbe.number(RUN, "", "The steps runRight is held."));
    }

    @Override
    public PlaytestRun start(PlaytestContext context)
    {
        if (REFUSED.equals(context.level().path()))
        {
            throw new IllegalArgumentException("Level refused");
        }
        final JsonObject level;
        try (InputStream input = context.resources().open(context.level()))
        {
            level = new JsonReader().read(input.readAllBytes(), context.level().path()).asObject();
        }
        catch (final IOException exception)
        {
            throw new ResourceException(context.level(), ResourceException.Reason.INACCESSIBLE, exception);
        }
        final double x = level.get("layers")
                              .asArray()
                              .get(1)
                              .asObject()
                              .get("objects")
                              .asArray()
                              .get(0)
                              .asObject()
                              .get("x")
                              .asDouble();
        return new Run(context, x);
    }

    /**
     * A run.
     */
    private static final class Run implements PlaytestRun
    {
        /** The context. */
        private final PlaytestContext context;
        /** The x of the crate. */
        private final double x;
        /** The steps run. */
        private int run;

        /**
         * Creates a run.
         *
         * @param context The context.
         * @param x The x of the crate.
         */
        Run(PlaytestContext context, double x)
        {
            this.context = context;
            this.x = x;
        }

        @Override
        public void step(ActionFrame input)
        {
            if (input.isDown(RUN_RIGHT))
            {
                run++;
            }
        }

        @Override
        public Object getValue(String probe)
        {
            if (CRATE_X.equals(probe))
            {
                return Double.valueOf(x);
            }
            return Integer.valueOf(run);
        }

        @Override
        public boolean isEnded()
        {
            return false;
        }

        @Override
        public void draw()
        {
            final CommandBuffer commands = new CommandBuffer(32, 16, 1);
            final int pixel = context.backend().getTextureStore().create(1, 1, new int[]
            {
                0xFFFF0000
            });
            commands.add(pixel, 0, 0, 1, 1).scale((float) x, 1.0F);
            context.backend().present(commands);
            context.backend().getTextureStore().release(pixel);
        }

        @Override
        public void close()
        {
            // Nothing to release
        }
    }
}
