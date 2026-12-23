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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the combat (real-time-strategy.md, "Combat"; ADR-0286) on the open field: the damage of a blow and of a
 * shot, the time of a blow and of the next attack, a blow out of reach, a shot following its target and one falling at
 * a target gone, the targets chosen, the answers, the chase limit, a death and its body, a building and a site falling
 * with their rubble and the queue lost.
 */
final class CombatTest
{
    /** The middle of the field. */
    private static final double MIDDLE = 32.5;
    /** Steps of an attack of a raider: 1 s. */
    private static final int RAIDER_ATTACK = 60;
    /** Steps from the start of an attack of a raider to its blow, the first step counted: 40 % of 1 s. */
    private static final int RAIDER_BLOW = 24;
    /** Steps a body lies: 8 s. */
    private static final int BODY_STEPS = 480;
    /** Most steps of a scenario. */
    private static final int MOST = 3600;

    /** The match. */
    private Arena arena;

    /**
     * Closes the match.
     */
    @AfterEach
    void close()
    {
        if (arena != null)
        {
            arena.close();
        }
    }

    /**
     * Returns the health of a unit.
     *
     * @param id The unit.
     * @return Its health.
     */
    private int health(long id)
    {
        return arena.getMatch().getBoard().getUnit(id).getHealth();
    }

    /**
     * A blow or a shot takes {@code max(1, damage - armor)}.
     */
    @Test
    void testDamage()
    {
        assertEquals(7, Combat.damage(Kind.GOBLIN_RAIDER.getDamage(), Kind.SKELETON_GUARD.getArmor()));
        assertEquals(1, Combat.damage(Kind.BONE_THRALL.getDamage(), Kind.CRYPT.getArmor()));
        assertEquals(1, Combat.damage(1, Kind.BONE_KEEP.getArmor()));
        assertEquals(Kind.SKELETON_ARCHER.getDamage(), Combat.damage(Kind.SKELETON_ARCHER.getDamage(), 0));
    }

    /**
     * A blow lands at 40 % of the attack time and takes the damage minus the armor; the next attack starts when the
     * attack time is over.
     */
    @Test
    void testBlow()
    {
        arena = new Arena(Fog.OFF);
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        final long guard = arena.unit(Kind.SKELETON_GUARD, 2, MIDDLE + 0.7, MIDDLE);
        final Fight fight = arena.getMatch().getBoard().getUnit(raider).getFight();
        arena.attack(1, new long[]
        {
            raider
        }, guard);
        assertTrue(arena.until(fight::isStriking, 10));
        final int start = arena.getStep();
        final int whole = Kind.SKELETON_GUARD.getHealth();
        assertTrue(arena.until(() -> health(guard) < whole, RAIDER_ATTACK));
        assertEquals(start + RAIDER_BLOW - 1, arena.getStep());
        final int blow = Combat.damage(Kind.GOBLIN_RAIDER.getDamage(), Kind.SKELETON_GUARD.getArmor());
        assertEquals(whole - blow, health(guard));
        assertTrue(arena.until(() -> health(guard) < whole - blow, RAIDER_ATTACK + 1));
        assertEquals(start + RAIDER_BLOW - 1 + RAIDER_ATTACK, arena.getStep());
        assertEquals(whole - 2 * blow, health(guard));
        assertEquals(2, arena.seen(Events.CLEAVER).size());
    }

    /**
     * A blow does not land on a target that moved beyond the range plus 0.3 m since the attack started.
     */
    @Test
    void testBlowOutOfReach()
    {
        arena = new Arena(Fog.OFF);
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        final long thrall = arena.unit(Kind.BONE_THRALL, 2, MIDDLE + 0.7, MIDDLE);
        final Fight fight = arena.getMatch().getBoard().getUnit(raider).getFight();
        arena.attack(1, new long[]
        {
            raider
        }, thrall);
        assertTrue(arena.until(fight::isStriking, 10));
        final Transformable position = arena.getMatch().getBoard().getPosition(thrall);
        position.setPosition(MIDDLE + Kind.GOBLIN_RAIDER.getRange() + Combat.REACH + 0.5, MIDDLE);
        arena.run(RAIDER_BLOW);
        assertEquals(1, arena.seen(Events.CLEAVER).size());
        assertEquals(Kind.BONE_THRALL.getHealth(), health(thrall));
    }

    /**
     * An arrow leaves at 40 % of the attack time of the archer and follows its target, which walks away, until it hits
     * it where it is.
     */
    @Test
    void testShotFollows()
    {
        arena = new Arena(Fog.OFF);
        final long archer = arena.unit(Kind.SKELETON_ARCHER, 2, MIDDLE - 4.0, MIDDLE);
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        arena.attack(2, new long[]
        {
            archer
        }, raider);
        final Board board = arena.getMatch().getBoard();
        assertTrue(arena.until(() -> board.getShots().getCount() > 0, RAIDER_ATTACK * 2));
        assertEquals(1, arena.seen(Events.BOW).size());
        arena.order(OrderType.MOVE, 1, new long[]
        {
            raider
        }, MIDDLE, MIDDLE + 10.0);
        final int whole = Kind.GOBLIN_RAIDER.getHealth();
        assertTrue(arena.until(() -> health(raider) < whole, RAIDER_ATTACK));
        final List<Rules.Seen> hits = arena.seen(Events.HIT_FLESH);
        assertEquals(1, hits.size());
        assertTrue(hits.get(0).y() > MIDDLE + 0.2, () -> String.valueOf(hits.get(0).y()));
        assertEquals(whole - Combat.damage(Kind.SKELETON_ARCHER.getDamage(), Kind.GOBLIN_RAIDER.getArmor()),
                     health(raider));
        assertTrue(arena.seen(Events.PEBBLE).isEmpty());
    }

    /**
     * A sling stone at a target that died falls where the target was, a puff there, and hurts nobody.
     */
    @Test
    void testShotFalls()
    {
        arena = new Arena(Fog.OFF);
        final long slinger = arena.unit(Kind.GOBLIN_SLINGER, 1, MIDDLE - 4.0, MIDDLE);
        final long thrall = arena.unit(Kind.BONE_THRALL, 2, MIDDLE, MIDDLE);
        arena.attack(1, new long[]
        {
            slinger
        }, thrall);
        final Board board = arena.getMatch().getBoard();
        assertTrue(arena.until(() -> board.getShots().getCount() > 0, RAIDER_ATTACK * 2));
        arena.getMatch().getRealm().getGraves().kill(thrall, 0);
        assertTrue(arena.until(() -> board.getShots().getCount() == 0, RAIDER_ATTACK));
        final List<Rules.Seen> puffs = arena.seen(Events.PEBBLE);
        assertEquals(1, puffs.size());
        assertEquals(MIDDLE, puffs.get(0).x(), 0.5);
        assertTrue(arena.seen(Events.HIT_BONE).isEmpty());
    }

    /**
     * A soldier at rest takes the nearest enemy it sees within its sight: units before buildings, ties by the id.
     */
    @Test
    void testTargets()
    {
        arena = new Arena(Fog.OFF);
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        final long first = arena.unit(Kind.BONE_THRALL, 2, MIDDLE - 4.0, MIDDLE);
        arena.unit(Kind.BONE_THRALL, 2, MIDDLE + 4.0, MIDDLE);
        arena.building(Kind.GRAVEYARD, 2, (int) MIDDLE, (int) MIDDLE - 3);
        final Fight fight = arena.getMatch().getBoard().getUnit(raider).getFight();
        assertTrue(arena.until(() -> fight.getTarget() != Board.NONE, Minds.SCAN + 1));
        assertEquals(first, fight.getTarget());
        assertFalse(fight.isOrdered());
        assertEquals(Mind.ATTACK, arena.getMatch().getMind(raider));

        final long guard = arena.unit(Kind.SKELETON_GUARD, 1, MIDDLE + 10.0, MIDDLE + 10.0);
        final long keep = arena.building(Kind.CRYPT, 2, (int) MIDDLE + 12, (int) MIDDLE + 8);
        final Fight walls = arena.getMatch().getBoard().getUnit(guard).getFight();
        assertTrue(arena.until(() -> walls.getTarget() != Board.NONE, Minds.SCAN + 1));
        assertEquals(keep, walls.getTarget());
    }

    /**
     * A worker at rest hurt answers its attacker; a worker ordered to move ignores it until it arrives.
     */
    @Test
    void testAnswer()
    {
        arena = new Arena(Fog.OFF);
        final long digger = arena.unit(Kind.GOBLIN_DIGGER, 1, MIDDLE, MIDDLE);
        final long guard = arena.unit(Kind.SKELETON_GUARD, 2, MIDDLE + 0.7, MIDDLE);
        arena.attack(2, new long[]
        {
            guard
        }, digger);
        assertTrue(arena.until(() -> health(digger) < Kind.GOBLIN_DIGGER.getHealth(), RAIDER_ATTACK * 2));
        arena.run(2);
        assertEquals(Mind.ATTACK, arena.getMatch().getMind(digger));
        assertEquals(guard, arena.getMatch().getBoard().getUnit(digger).getFight().getTarget());

        final long walker = arena.unit(Kind.GOBLIN_DIGGER, 1, MIDDLE + 6.0, MIDDLE + 6.0);
        final long archer = arena.unit(Kind.SKELETON_ARCHER, 2, MIDDLE + 6.0, MIDDLE + 10.0);
        arena.order(OrderType.MOVE, 1, new long[]
        {
            walker
        }, MIDDLE + 6.0, MIDDLE + 26.0);
        arena.attack(2, new long[]
        {
            archer
        }, walker);
        assertTrue(arena.until(() -> health(walker) < Kind.GOBLIN_DIGGER.getHealth(), RAIDER_ATTACK * 3));
        arena.run(2);
        assertEquals(Mind.MOVE, arena.getMatch().getMind(walker));
    }

    /**
     * A soldier chases a target it chose up to twice its sight from where the chase started, then goes back there and
     * rests.
     */
    @Test
    void testChaseLimit()
    {
        arena = new Arena(Fog.OFF);
        final double startX = MIDDLE - 12.0;
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, startX, MIDDLE);
        final long digger = arena.unit(Kind.GOBLIN_DIGGER, 2, startX + 4.0, MIDDLE);
        final Fight fight = arena.getMatch().getBoard().getUnit(raider).getFight();
        assertTrue(arena.until(() -> fight.getTarget() == digger, Minds.SCAN + 1));
        arena.order(OrderType.MOVE, 2, new long[]
        {
            digger
        }, Level.SIZE - 4.0, MIDDLE);
        final Transformable position = arena.getMatch().getBoard().getPosition(raider);
        final double limit = Fights.CHASE * Kind.GOBLIN_RAIDER.getSight();
        double farthest = 0.0;
        for (int i = 0; i < MOST && arena.getMatch().getMind(raider) != Mind.MOVE; i++)
        {
            arena.step();
            farthest = Math.max(farthest, Math.hypot(position.getX() - startX, position.getY() - MIDDLE));
        }
        assertEquals(Mind.MOVE, arena.getMatch().getMind(raider));
        assertTrue(farthest > limit && farthest < limit + 0.1, () -> String.valueOf(position.getX()));
        assertTrue(arena.until(() -> arena.getMatch().getMind(raider) == Mind.IDLE, MOST));
        assertEquals(startX, position.getX(), Paths.NEAR);
        assertEquals(MIDDLE, position.getY(), Paths.NEAR);
        assertEquals(Board.NONE, fight.getTarget());
    }

    /**
     * A unit at {@code 0} health dies: it leaves the world, a body of its kind lies for 8 s, the sides count the death.
     */
    @Test
    void testDeath()
    {
        arena = new Arena(Fog.OFF);
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        final long thrall = arena.unit(Kind.BONE_THRALL, 2, MIDDLE + 0.7, MIDDLE);
        final Board board = arena.getMatch().getBoard();
        board.getUnit(thrall).hurt(Kind.BONE_THRALL.getHealth() - 1);
        arena.attack(1, new long[]
        {
            raider
        }, thrall);
        assertTrue(arena.until(() -> !board.isUnit(thrall), RAIDER_ATTACK * 2));
        assertEquals(1, arena.seen(Events.SKELETON_DEATH).size());
        assertEquals(1, board.getBodies().getCount());
        final long body = board.getBodies().getId(0);
        assertEquals(Kind.BONE_THRALL, board.getBody(body).getKind());
        assertEquals(1, arena.getMatch().getSide(2).getCount(Side.LOST));
        assertEquals(1, arena.getMatch().getSide(1).getCount(Side.SLAIN));
        arena.run(RAIDER_ATTACK);
        assertEquals(Mind.IDLE, arena.getMatch().getMind(raider));
        arena.run(BODY_STEPS);
        assertFalse(board.isBody(body));
    }

    /**
     * A building at {@code 0} health falls: removed, its cells free again, its rubble laid in the ground layer, its
     * training queue lost; a site falls the same way, nothing given back.
     */
    @Test
    void testBuildingFalls()
    {
        arena = new Arena(Fog.OFF);
        final Match match = arena.getMatch();
        final Board board = match.getBoard();
        final int x = (int) MIDDLE;
        final int y = (int) MIDDLE;
        final long farm = arena.building(Kind.GRAVEYARD, 2, x, y);
        board.getBuilding(farm).hurt(Kind.GRAVEYARD.getHealth() - 1);
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, x - 0.5, y + 1.0);
        arena.attack(1, new long[]
        {
            raider
        }, farm);
        assertTrue(arena.until(() -> !board.isBuilding(farm), RAIDER_ATTACK * 2));
        assertEquals(1, arena.seen(Events.FALLEN).size());
        final TileMap ground = match.getLevel().getMap(Level.GROUND_LAYER);
        assertEquals(Graves.SMALL_RUBBLE, ground.get(x, y + 1));
        assertEquals(Graves.SMALL_RUBBLE + 1, ground.get(x + 1, y + 1));
        assertEquals(Graves.SMALL_RUBBLE + 2, ground.get(x, y));
        assertEquals(Graves.SMALL_RUBBLE + 2 + 1, ground.get(x + 1, y));
        assertTrue(match.getGround().isPassable(x, y));
        assertTrue(match.getGround().isPassable(x + 1, y + 1));
        assertEquals(1, match.getSide(2).getCount(Side.RAZED));

        final long keep = arena.building(Kind.BONE_KEEP, 2, x + 6, y);
        board.getBuilding(keep).enqueue(Kind.SKELETON_GUARD);
        final int gold = match.getSide(2).getGold();
        final long site = match.getRealm().getSites().plan(Kind.GRAVEYARD, 2, x + 12, y);
        board.flush();
        match.getRealm().getSites().start(site);
        match.getRealm().getGraves().fall(keep);
        match.getRealm().getGraves().fall(site);
        arena.step();
        assertFalse(board.isBuilding(keep));
        assertFalse(board.isBuilding(site));
        assertEquals(gold, match.getSide(2).getGold());
        assertEquals(Graves.LARGE_RUBBLE + 2 * 3, ground.get(x + 6, y));
        assertEquals(Graves.SMALL_RUBBLE, ground.get(x + 12, y + 1));
        assertTrue(match.getGround().isPassable(x + 12, y));
        assertEquals(3, match.getSide(2).getCount(Side.RAZED));
    }
}
