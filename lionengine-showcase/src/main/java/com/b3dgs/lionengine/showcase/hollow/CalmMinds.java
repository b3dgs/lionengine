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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;

/**
 * The minds of a monster unaware of the soldier: at rest, on its way to a place nearby, and what both share, the watch
 * for the soldier, written once in the mind that holds them ({@link Mind#CALM}, REQ-FSM-002, ADR-0621).
 */
final class CalmMinds
{
    /**
     * Adds the handlers of these minds.
     *
     * @param builder The builder of the minds.
     */
    static void add(StateMachineBuilder<Mind, MonsterSystem> builder)
    {
        builder.handler(Mind.CALM, new Calm()).handler(Mind.REST, new Rest()).handler(Mind.WANDER, new Wander());
    }

    /**
     * Private constructor.
     */
    private CalmMinds()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Unaware of the soldier, whatever it does meanwhile: raises the alarm and chases the soldier once seen.
     */
    private static final class Calm extends AbstractMind
    {
        /**
         * Creates the mind.
         */
        Calm()
        {
            super();
        }

        @Override
        Mind act(StateTrack<Mind> track, MonsterSystem system)
        {
            final Mind next;
            if (MindMachine.sees(system))
            {
                system.raiseAlarm();
                next = Mind.CHASE;
            }
            else
            {
                next = track.getState();
            }
            return next;
        }
    }

    /**
     * Standing a moment between two walks: walks to a place nearby once its rest is over, or rests a moment more when
     * no place is free.
     */
    private static final class Rest extends AbstractMind
    {
        /**
         * Creates the mind.
         */
        Rest()
        {
            super();
        }

        @Override
        Mind act(StateTrack<Mind> track, MonsterSystem system)
        {
            system.stop(Pose.IDLE);
            return track.getTime() > system.getMonster().getDuration() ? wander(track, system) : Mind.REST;
        }

        /**
         * Picks a place to walk to, or a short rest more when none is free: the rest goes on, not entered again.
         *
         * @param track The track of the monster, resting.
         * @param system The minds, with the monster selected.
         * @return The mind to have.
         */
        private static Mind wander(StateTrack<Mind> track, MonsterSystem system)
        {
            final Mind next;
            if (system.pickPlace())
            {
                next = Mind.WANDER;
            }
            else
            {
                system.getMonster().setDuration(track.getTime() + MindMachine.SHORT_REST);
                next = Mind.REST;
            }
            return next;
        }
    }

    /**
     * Walking to a place nearby, slower than a chase: rests for a random time once there or after
     * {@value Tuning#WANDER_TIME} s.
     */
    private static final class Wander extends AbstractMind
    {
        /**
         * Creates the mind.
         */
        Wander()
        {
            super();
        }

        @Override
        public void enter(StateTrack<Mind> track, MonsterSystem system)
        {
            system.getMonster().setDuration(Tuning.WANDER_TIME);
        }

        @Override
        Mind act(StateTrack<Mind> track, MonsterSystem system)
        {
            final Monster monster = system.getMonster();
            final Mind next;
            if (track.getTime() > monster.getDuration() || system.getTargetDistance() < MonsterSystem.REACHED)
            {
                final double rest = Tuning.REST_MAX - Tuning.REST_MIN;
                monster.setDuration(Tuning.REST_MIN + system.getRandom().nextDouble() * rest);
                next = Mind.REST;
            }
            else
            {
                system.walkToTarget(monster.getKind().getSpeed() * Tuning.WANDER_PACE);
                next = Mind.WANDER;
            }
            return next;
        }
    }
}
