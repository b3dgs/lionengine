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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.StateHandler;
import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;

/**
 * The modes of the jellies, an engine {@link StateMachine} shared by every jelly, each with its own track in its
 * {@link Hunter} (REQ-FSM-001, ADR-0230, ADR-0264).
 *
 * <p>
 * A jelly waits in the house ({@link HunterMode#HOME}) for its release time, goes out through the door
 * ({@link HunterMode#LEAVING}), then hunts ({@link HunterMode#ACTIVE}), or flees when a sea star has power
 * ({@link HunterMode#SCARED}); eaten, its eyes go back to the house ({@link HunterMode#RETURNING}) and it leaves again.
 * A sea star, the end of its power, a new phase and a jelly eaten are asked from outside
 * ({@link Hunter#ask(HunterMode)}) and taken at the next update; a jelly can be eaten in the step it is scared, before
 * it took the mode. Every mode entered makes the jelly choose its wish again; its moves stay on the tiles of the maze.
 * </p>
 *
 * <p>
 * The context of every call is the {@link HunterSystem}, which selects the jelly before its update and gives the
 * choices of its way.
 * </p>
 */
final class HunterMachine
{
    /** The modes of the jellies. */
    static final StateMachine<HunterMode, HunterSystem> MODES = build();

    /**
     * Builds the modes: the handler of each mode and the changes allowed between them.
     *
     * @return The modes.
     */
    private static StateMachine<HunterMode, HunterSystem> build()
    {
        final StateMachineBuilder<HunterMode, HunterSystem> builder = new StateMachineBuilder<>(HunterMode.class);
        builder.handler(HunterMode.HOME, new Home())
               .handler(HunterMode.LEAVING, new Leaving())
               .handler(HunterMode.ACTIVE, new Active())
               .handler(HunterMode.SCARED, new Scared())
               .handler(HunterMode.RETURNING, new Returning());
        builder.allow(HunterMode.HOME, HunterMode.LEAVING);
        builder.allow(HunterMode.LEAVING, HunterMode.ACTIVE).allow(HunterMode.LEAVING, HunterMode.SCARED);
        builder.allow(HunterMode.ACTIVE, HunterMode.ACTIVE)
               .allow(HunterMode.ACTIVE, HunterMode.SCARED)
               .allow(HunterMode.ACTIVE, HunterMode.RETURNING);
        builder.allow(HunterMode.SCARED, HunterMode.ACTIVE).allow(HunterMode.SCARED, HunterMode.RETURNING);
        builder.allow(HunterMode.RETURNING, HunterMode.LEAVING);
        return builder.build();
    }

    /**
     * Private constructor.
     */
    private HunterMachine()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * A mode whose entry makes the jelly choose its wish again.
     */
    private abstract static class AbstractMode implements StateHandler<HunterMode, HunterSystem>
    {
        /**
         * Creates the mode.
         */
        AbstractMode()
        {
            super();
        }

        @Override
        public void enter(StateTrack<HunterMode> track, HunterSystem system)
        {
            system.getHunter().setDecided(Maze.NONE);
        }
    }

    /**
     * Waits in the house until its release time.
     */
    private static final class Home extends AbstractMode
    {
        /**
         * Creates the mode.
         */
        Home()
        {
            super();
        }

        @Override
        public HunterMode update(StateTrack<HunterMode> track, HunterSystem system, double stepSeconds)
        {
            return track.getTime() >= system.getHunter().getRelease() ? HunterMode.LEAVING : HunterMode.HOME;
        }
    }

    /**
     * Goes out of the house through the door; hunts from the exit on, or flees if a sea star has power.
     */
    private static final class Leaving extends AbstractMode
    {
        /**
         * Creates the mode.
         */
        Leaving()
        {
            super();
        }

        @Override
        public void enter(StateTrack<HunterMode> track, HunterSystem system)
        {
            super.enter(track, system);
            system.getWalker().setHouse(true);
        }

        @Override
        public HunterMode update(StateTrack<HunterMode> track, HunterSystem system, double stepSeconds)
        {
            final HunterMode next;
            if (system.isAtExit())
            {
                next = system.isPowered() ? HunterMode.SCARED : HunterMode.ACTIVE;
            }
            else
            {
                system.steerHome(true);
                next = HunterMode.LEAVING;
            }
            return next;
        }

        @Override
        public void exit(StateTrack<HunterMode> track, HunterSystem system)
        {
            system.getWalker().setHouse(false);
        }
    }

    /**
     * Hunts the puffers.
     */
    private static final class Active extends AbstractMode
    {
        /**
         * Creates the mode.
         */
        Active()
        {
            super();
        }

        @Override
        public HunterMode update(StateTrack<HunterMode> track, HunterSystem system, double stepSeconds)
        {
            system.hunt();
            return HunterMode.ACTIVE;
        }
    }

    /**
     * Flees the puffers during the power of a sea star.
     */
    private static final class Scared extends AbstractMode
    {
        /**
         * Creates the mode.
         */
        Scared()
        {
            super();
        }

        @Override
        public HunterMode update(StateTrack<HunterMode> track, HunterSystem system, double stepSeconds)
        {
            system.flee();
            return HunterMode.SCARED;
        }
    }

    /**
     * Eaten: its eyes go back to the center of the house through the door, untouchable, then it leaves again.
     */
    private static final class Returning extends AbstractMode
    {
        /**
         * Creates the mode.
         */
        Returning()
        {
            super();
        }

        @Override
        public void enter(StateTrack<HunterMode> track, HunterSystem system)
        {
            super.enter(track, system);
            system.getWalker().setHouse(true);
        }

        @Override
        public HunterMode update(StateTrack<HunterMode> track, HunterSystem system, double stepSeconds)
        {
            final HunterMode next;
            if (system.isAtHome())
            {
                next = HunterMode.LEAVING;
            }
            else
            {
                system.steerHome(false);
                next = HunterMode.RETURNING;
            }
            return next;
        }

        @Override
        public void exit(StateTrack<HunterMode> track, HunterSystem system)
        {
            system.restoreLayer();
        }
    }
}
