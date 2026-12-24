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
package com.b3dgs.lionengine.showcase.fell.app;

import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The weight of the blows: what each one shakes, the rumble of the soldier it reaches, and the hit stop, the moment the
 * two soldiers stand still on a blow so that it is felt.
 *
 * <p>
 * The hit stop counts in real time: it lasts as long in the slow motion of the last blow as at the normal speed.
 * Allocates nothing.
 * </p>
 */
final class Blows
{
    /** Share of its full weight that the lightest blow has. */
    private static final double LIGHT = 0.42;
    /** Share of the shake of a rumble given to the light motor. */
    private static final double HIGH_MOTOR = 0.6;
    /** Time of a rumble of full weight, in seconds. */
    private static final double RUMBLE_TIME = 0.35;
    /** A strike that reaches the body or its armor. */
    private static final Weight HIT = new Weight(0.8, 0.12, 0.9);
    /** A strike stopped by a guard. */
    private static final Weight BLOCK = new Weight(0.35, 0.05, 0.4);
    /** A strike parried. */
    private static final Weight PARRY = new Weight(0.4, 0.1, 0.5);
    /** Two strikes that meet. */
    private static final Weight CLASH = new Weight(0.5, 0.08, 0.5);
    /** A shield that splinters. */
    private static final Weight SPLINTER = new Weight(0.6, 0.09, 0.7);
    /** A guard that breaks. */
    private static final Weight BREAK = new Weight(0.5, 0.07, 0.6);
    /** The blow that kills. */
    private static final Weight KILL = new Weight(1.0, 0.14, 1.0);
    /** A body that meets the ground. */
    private static final Weight FALL = new Weight(0.3, 0.0, 0.0);
    /** What has no weight: a swing in the air, a step. */
    private static final Weight NONE = new Weight(0.0, 0.0, 0.0);
    /** The weight of each kind of event, by ordinal. */
    private static final Weight[] WEIGHTS = createWeights();

    /**
     * Creates the weights of the events.
     *
     * @return The weight of each kind, by ordinal.
     */
    private static Weight[] createWeights()
    {
        final EventKind[] kinds = EventKind.values();
        final Weight[] weights = new Weight[kinds.length];
        for (final EventKind kind : kinds)
        {
            weights[kind.ordinal()] = getWeight(kind);
        }
        return weights;
    }

    /**
     * Returns the full weight of a kind of event.
     *
     * @param kind The kind.
     * @return Its weight.
     */
    private static Weight getWeight(EventKind kind)
    {
        return switch (kind)
        {
            case HIT_FLESH, HIT_LEATHER, HIT_PLATE -> HIT;
            case BLOCK_SHIELD, BLOCK_WEAPON -> BLOCK;
            case PARRY -> PARRY;
            case CLASH -> CLASH;
            case SHIELD_BROKEN -> SPLINTER;
            case GUARD_BROKEN -> BREAK;
            case DEATH -> KILL;
            case FALL -> FALL;
            default -> NONE;
        };
    }

    /** The game. */
    private final Game game;
    /** Real time the soldiers still stand, in seconds. */
    private double stop;

    /**
     * Creates the weight of the blows.
     *
     * @param game The game.
     */
    Blows(Game game)
    {
        super();

        this.game = game;
    }

    /**
     * Forgets the blow that holds the soldiers, for a new match.
     */
    void clear()
    {
        stop = 0.0;
    }

    /**
     * Gives their weight to the blows of the last step: the stage shakes for the heaviest one, which also holds the
     * soldiers, and each player feels its own.
     *
     * @param duel The duel, its step done.
     */
    void react(Duel duel)
    {
        double shake = 0.0;
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            final DuelEvent event = duel.getEvent(i);
            final Weight weight = WEIGHTS[event.getKind().ordinal()];
            final double force = LIGHT + (1.0 - LIGHT) * event.getStrength();
            shake = Math.max(shake, weight.shake() * force);
            stop = Math.max(stop, weight.stop() * force);
            if (weight.rumble() > 0.0)
            {
                rumble(duel, event.getSide(), weight.rumble() * force);
            }
        }
        if (shake > 0.0)
        {
            game.getStage().shake(shake);
        }
    }

    /**
     * Shakes the devices of the player a blow reached, or of both for a clash.
     *
     * @param duel The duel.
     * @param reached The side, {@code null} for both.
     * @param force The force, in {@code [0, 1]}.
     */
    private void rumble(Duel duel, Side reached, double force)
    {
        if (reached == null)
        {
            rumble(duel, Side.LEFT, force);
            rumble(duel, Side.RIGHT, force);
        }
        else if (duel.getSettings().getCpu(reached) == null)
        {
            game.getControls().rumble(reached, force, force * HIGH_MOTOR, force * RUMBLE_TIME);
        }
    }

    /**
     * Tells whether a blow holds the soldiers still.
     *
     * @return {@code true} while they stand still.
     */
    boolean isStopped()
    {
        return stop > 0.0;
    }

    /**
     * Lets the time of a hit stop pass.
     *
     * @param seconds The real time, in seconds.
     */
    void pass(double seconds)
    {
        stop -= seconds;
    }

    /**
     * The full weight of a kind of event.
     *
     * @param shake The shake of the stage, in {@code [0, 1]}.
     * @param stop The hit stop, in seconds of real time.
     * @param rumble The rumble, in {@code [0, 1]}.
     */
    private record Weight(double shake, double stop, double rumble)
    {
        // The values only
    }
}
