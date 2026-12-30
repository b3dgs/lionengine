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

import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;

/**
 * The minds of the monsters, an engine {@link StateMachine} shared by every monster, each with its own track in its
 * {@link Monster} (REQ-FSM-001, ADR-0230, ADR-0265).
 *
 * <p>
 * A monster rests, then walks to a place nearby ({@link Mind#WANDER}), then rests again; once it sees the soldier
 * during the hunt it runs after it ({@link Mind#CHASE}), strikes when close ({@link Mind#STRIKE}), catches its breath
 * ({@link Mind#RECOVER}) and chases again; it gives up and rests when it loses the soldier or when the hunt ends. A
 * blow wakes a monster to chase and death ends its mind ({@link Mind#DEAD}): both are asked from outside
 * ({@link Monster#ask(Mind)}) and taken at the next update. The time of a mind is the time of its track: a rest, a
 * walk, a strike and a recovery last the duration of the {@link Monster}, set when the mind is chosen. A monster thrown
 * back by a blow does not act, but the time of its mind runs.
 * </p>
 *
 * <p>
 * What several minds share is written once, in a mind that holds them (REQ-FSM-002, ADR-0588): a calm monster
 * ({@link Mind#CALM}), at rest or on its way, watches for the soldier; one that fights ({@link Mind#FIGHT}) comes back
 * to the chase from a strike or a recovery; one alive ({@link Mind#ALIVE}) may die at any time.
 * </p>
 *
 * <p>
 * The context of every call is the {@link MonsterSystem}, which selects the monster before its update and gives the
 * moves: the walk by the steering of the engine, the way to the soldier, the places to wander to.
 * </p>
 */
final class MindMachine
{
    /** The minds of the monsters. */
    static final StateMachine<Mind, MonsterSystem> MINDS = build();

    /** Rest of a monster that found nowhere to walk or lost the soldier, in seconds. */
    static final double SHORT_REST = 0.3;

    /**
     * Builds the minds: the handler of each mind and the changes allowed between them.
     *
     * @return The minds.
     */
    private static StateMachine<Mind, MonsterSystem> build()
    {
        final StateMachineBuilder<Mind, MonsterSystem> builder = new StateMachineBuilder<>(Mind.class);
        builder.nest(Mind.ALIVE, Mind.CALM).nest(Mind.ALIVE, Mind.FIGHT);
        builder.nest(Mind.CALM, Mind.REST).nest(Mind.CALM, Mind.WANDER);
        builder.nest(Mind.FIGHT, Mind.CHASE).nest(Mind.FIGHT, Mind.STRIKE).nest(Mind.FIGHT, Mind.RECOVER);
        CalmMinds.add(builder);
        builder.handler(Mind.CHASE, new Chase())
               .handler(Mind.STRIKE, new Strike())
               .handler(Mind.RECOVER, new Recover())
               .handler(Mind.DEAD, new Dead());
        builder.allow(Mind.ALIVE, Mind.DEAD);
        builder.allow(Mind.CALM, Mind.CHASE);
        builder.allow(Mind.REST, Mind.REST).allow(Mind.REST, Mind.WANDER).allow(Mind.WANDER, Mind.REST);
        builder.allow(Mind.FIGHT, Mind.CHASE);
        builder.allow(Mind.CHASE, Mind.CHASE).allow(Mind.CHASE, Mind.REST).allow(Mind.CHASE, Mind.STRIKE);
        builder.allow(Mind.STRIKE, Mind.RECOVER);
        return builder.build();
    }

    /**
     * Tells whether the monster selected sees the soldier: during the hunt, within {@value Tuning#SIGHT} m.
     *
     * @param system The minds, with the monster selected.
     * @return {@code true} if it sees the soldier.
     */
    static boolean sees(MonsterSystem system)
    {
        return system.isHunting() && system.getDistance() < Tuning.SIGHT;
    }

    /**
     * Private constructor.
     */
    private MindMachine()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Running after the soldier: strikes when close, gives up and rests a moment when the soldier is lost or the hunt
     * is over.
     */
    private static final class Chase extends AbstractMind
    {
        /**
         * Creates the mind.
         */
        Chase()
        {
            super();
        }

        @Override
        Mind act(StateTrack<Mind> track, MonsterSystem system)
        {
            final Monster monster = system.getMonster();
            final Mind next;
            if (!system.isHunting() || system.getDistance() > Tuning.LOSE)
            {
                monster.setDuration(SHORT_REST);
                next = Mind.REST;
            }
            else if (system.getDistance() < monster.getKind().getStrikeRange())
            {
                next = Mind.STRIKE;
            }
            else
            {
                system.pursue(monster.getKind().getSpeed());
                next = Mind.CHASE;
            }
            return next;
        }
    }

    /**
     * Swinging at the soldier, still: the blow lands partway if the soldier is still in reach, then the monster
     * recovers.
     */
    private static final class Strike extends AbstractMind
    {
        /**
         * Creates the mind.
         */
        Strike()
        {
            super();
        }

        @Override
        public void enter(StateTrack<Mind> track, MonsterSystem system)
        {
            final Monster monster = system.getMonster();
            monster.setDuration(monster.getKind().getStrikeTime());
            monster.ready();
            system.stop(Pose.ATTACK);
            system.getFighter().restart(Pose.ATTACK);
            system.faceSoldier();
        }

        @Override
        Mind act(StateTrack<Mind> track, MonsterSystem system)
        {
            final Monster monster = system.getMonster();
            final Kind kind = monster.getKind();
            system.halt();
            if (track.getTime() >= kind.getStrikeHit())
            {
                monster.deal(system.isHunting() && system.getDistance() <= kind.getStrikeReach());
            }
            return track.getTime() > monster.getDuration() ? Mind.RECOVER : Mind.STRIKE;
        }
    }

    /**
     * Catching its breath after a blow, then chasing again.
     */
    private static final class Recover extends AbstractMind
    {
        /**
         * Creates the mind.
         */
        Recover()
        {
            super();
        }

        @Override
        public void enter(StateTrack<Mind> track, MonsterSystem system)
        {
            final Monster monster = system.getMonster();
            monster.setDuration(monster.getKind().getRecover());
        }

        @Override
        Mind act(StateTrack<Mind> track, MonsterSystem system)
        {
            system.stop(Pose.IDLE);
            return track.getTime() > system.getMonster().getDuration() ? Mind.CHASE : Mind.RECOVER;
        }
    }

    /**
     * Slain: lies still, its mind over.
     */
    private static final class Dead extends AbstractMind
    {
        /**
         * Creates the mind.
         */
        Dead()
        {
            super();
        }

        @Override
        Mind act(StateTrack<Mind> track, MonsterSystem system)
        {
            system.halt();
            return Mind.DEAD;
        }
    }
}
