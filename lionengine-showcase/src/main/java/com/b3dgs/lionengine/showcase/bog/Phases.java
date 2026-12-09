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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.StateHandler;
import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;

/**
 * The phases of a computer player (ADR-0272, "Computer player", ADR-0287 decision 6): one {@link StateMachine} shared
 * by the computer players, a {@link StateTrack} each, updated at each of its decisions.
 *
 * <p>
 * Every phase manages the economy first ({@link Rival#manage()}); the soldiers are trained from {@link Phase#GROWING}
 * on. Then, in this order: an enemy it saw hurting one of its buildings or workers makes it defend
 * ({@link Phase#DEFENDING}, its soldiers near there called, until {@value Army#ALERT} s after the last blow, its
 * attacks held meanwhile); an attack ready is sent ({@link Phase#ATTACKING}, which lasts while soldiers of an attack
 * live, sent on at each decision); without a complete barracks it opens ({@link Phase#OPENING}); with the barracks and
 * the workers of its level it masses ({@link Phase#MASSING}), else it grows ({@link Phase#GROWING}).
 * </p>
 */
final class Phases
{
    /** The machine of the phases. */
    static final StateMachine<Phase, Rival> MACHINE = build();

    /**
     * Builds the machine: a handler for each phase, every change between two phases allowed.
     *
     * @return The machine.
     */
    private static StateMachine<Phase, Rival> build()
    {
        final StateMachineBuilder<Phase, Rival> builder = new StateMachineBuilder<>(Phase.class);
        builder.handler(Phase.OPENING, new Act(false))
               .handler(Phase.GROWING, new Act(false))
               .handler(Phase.MASSING, new Act(false))
               .handler(Phase.ATTACKING, new Act(false))
               .handler(Phase.DEFENDING, new Act(true));
        for (final Phase from : Phase.values())
        {
            for (final Phase to : Phase.values())
            {
                if (from != to)
                {
                    builder.allow(from, to);
                }
            }
        }
        return builder.build();
    }

    /**
     * Chooses the phase to have once the economy is managed (see the class description), and sends an attack ready.
     *
     * @param track The track of the computer player.
     * @param rival The computer player.
     * @return The phase to have.
     */
    static Phase settle(StateTrack<Phase> track, Rival rival)
    {
        final Phase next;
        if (rival.isAssaulted())
        {
            next = Phase.DEFENDING;
        }
        else if (rival.isReady())
        {
            rival.attack();
            next = Phase.ATTACKING;
        }
        else if (rival.hasWave())
        {
            next = Phase.ATTACKING;
        }
        else
        {
            next = settleHome(track, rival);
        }
        return next;
    }

    /**
     * Chooses the phase of a computer player neither attacking nor defending.
     *
     * @param track The track of the computer player.
     * @param rival The computer player.
     * @return {@link Phase#OPENING}, {@link Phase#GROWING} or {@link Phase#MASSING}.
     */
    private static Phase settleHome(StateTrack<Phase> track, Rival rival)
    {
        final Phase next;
        if (!rival.hasBarracks() && track.getState() == Phase.OPENING)
        {
            next = Phase.OPENING;
        }
        else
        {
            next = rival.isComplete() ? Phase.MASSING : Phase.GROWING;
        }
        return next;
    }

    /**
     * Private constructor.
     */
    private Phases()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The handler of a phase: the economy, the soldiers trained once the opening is over, the attack sent on, the
     * defense when it defends, then the phase to have.
     */
    private static final class Act implements StateHandler<Phase, Rival>
    {
        /** {@code true} to call the soldiers to the defense. */
        private final boolean defense;

        /**
         * Creates the handler.
         *
         * @param defense {@code true} to call the soldiers to the defense.
         */
        Act(boolean defense)
        {
            this.defense = defense;
        }

        @Override
        public Phase update(StateTrack<Phase> track, Rival rival, double stepSeconds)
        {
            rival.manage();
            if (track.getState() != Phase.OPENING)
            {
                rival.trainSoldiers();
            }
            rival.press();
            if (defense)
            {
                rival.defend();
            }
            return settle(track, rival);
        }
    }
}
