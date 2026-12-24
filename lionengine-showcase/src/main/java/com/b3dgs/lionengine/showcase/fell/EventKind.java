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
package com.b3dgs.lionengine.showcase.fell;

/**
 * What happened in a step of a duel, for the sounds, the particles and the shakes. The side, the zone, the place and
 * the strength of an event are in {@link DuelEvent}; each kind tells whose side it is.
 *
 * @since 11.0.0
 */
public enum EventKind
{
    /** A strike starts, after its windup: the side is the attacker. */
    SWING,
    /** An attack was asked for without the endurance it costs, and did not start: the side is the tired soldier. */
    TIRED,
    /** A strike hit a zone without armor: the side is the soldier hit. */
    HIT_FLESH,
    /** A strike hit leather: the side is the soldier hit. */
    HIT_LEATHER,
    /** A strike hit plate: the side is the soldier hit. */
    HIT_PLATE,
    /** A strike was stopped by a shield: the side is the soldier that guards. */
    BLOCK_SHIELD,
    /** A strike was stopped by a weapon: the side is the soldier that guards. */
    BLOCK_WEAPON,
    /** A strike was parried: the side is the soldier that parries, its opponent is thrown off balance. */
    PARRY,
    /** Two strikes of the same zone met, between the two soldiers: no side. */
    CLASH,
    /** A shield splintered: the side is the soldier that loses it. */
    SHIELD_BROKEN,
    /** A guard broke for want of endurance: the side is the soldier now exhausted. */
    GUARD_BROKEN,
    /** A soldier hops: its side. */
    JUMP,
    /** A soldier lands from a hop, or from a hit taken in the air: its side. */
    LAND,
    /** A foot of a walking soldier meets the ground: its side. */
    STEP,
    /** A soldier is killed: its side, and the zone and the strength of the blow. */
    DEATH,
    /** The body of a killed soldier meets the ground: its side, and the zone of the blow. */
    FALL,
    /** The introduction of a round starts: no side. */
    ROUND_START,
    /** The fight starts: no side. */
    FIGHT_START,
    /** A round is won: the side is the winner. */
    ROUND_WON,
    /** A round is drawn, and will be replayed: no side. */
    ROUND_DRAWN,
    /** The match is won, in the step of the last {@link #ROUND_WON}: the side is the winner. */
    MATCH_WON,
    /** One of the last seconds of the clock, up to a strength of {@code 1} for the last one: no side. */
    TIME_WARNING,
    /** The clock is at zero, before the {@link #ROUND_WON} or {@link #ROUND_DRAWN} of the same step: no side. */
    TIME_UP
}
