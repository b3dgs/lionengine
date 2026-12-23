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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.ecs.Query;

/**
 * Tests the computer player (real-time-strategy.md, "The computer player", ADR-0287): its build order at each level,
 * its placement, an attack and its timing, the defense, a town hall rebuilt, no resource but the rules' ones, and a
 * hard computer beating an easy one.
 */
final class RivalTest
{
    /** Steps of a second. */
    private static final int SECOND = 60;
    /** Side of the computer player against an idle side. */
    private static final int RIVAL = 2;
    /** Matches of the hard computer against the easy one. */
    private static final int MATCHES = 10;
    /** Matches the hard computer must win. */
    private static final int WINS = 8;
    /** Longest match of the hard computer against the easy one, in minutes. */
    private static final int LONGEST = 30;

    /**
     * Opens a match on Mire Crossing, the computer player of a level on side 2, side 1 idle.
     *
     * @param fixtures The fixtures.
     * @param skill The level.
     * @param fog The fog.
     * @return The match.
     */
    private static Match open(Fixtures fixtures, Skill skill, Fog fog)
    {
        final Maps maps = fixtures.getMaps();
        final Match match = new Match(maps.play(maps.getCrossing()), Faction.GOBLINS, Faction.SKELETONS, 1L, fog);
        match.getRivals().add(RIVAL, skill);
        return match;
    }

    /**
     * Runs steps of a match.
     *
     * @param match The match.
     * @param steps The steps.
     */
    private static void run(Match match, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            match.update(Fixtures.STEP);
        }
    }

    /**
     * Counts the units of a side alive.
     *
     * @param match The match.
     * @param side The side.
     * @param workers {@code true} for the workers, {@code false} for the soldiers.
     * @return The count.
     */
    private static int count(Match match, int side, boolean workers)
    {
        int count = 0;
        final Query units = match.getBoard().getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = match.getBoard().getUnit(units.getId(i));
            final boolean kind = unit.getKind().isWorker() == workers;
            count += unit.getSide() == side && !unit.isDead() && kind ? 1 : 0;
        }
        return count;
    }

    /**
     * Counts the buildings of a kind of a side, of any stage but gone.
     *
     * @param match The match.
     * @param kind The kind.
     * @return The count.
     */
    private static int count(Match match, Kind kind)
    {
        int count = 0;
        final Query buildings = match.getBoard().getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = match.getBoard().getBuilding(buildings.getId(i));
            count += building.getKind() == kind && building.getStage() != Building.GONE ? 1 : 0;
        }
        return count;
    }

    /**
     * Its build order at each level: a farm at once (food 4 of 5), the workers trained up to the count of its level and
     * never beyond, the first barracks only once it has six workers, the barracks of its level at most, its phases
     * from the opening (then growing, or massing at once for the easy level whose one barracks completes its economy),
     * soldiers 60 % of close combat within one, and no attack before the time of its level.
     *
     * @param skill The level.
     */
    @ParameterizedTest
    @EnumSource(Skill.class)
    void testBuildOrder(Skill skill)
    {
        try (Fixtures fixtures = new Fixtures())
        {
            final Match match = open(fixtures, skill, Fog.FULL);
            final Rival rival = match.getRivals().get(RIVAL);
            final Faction faction = match.getSide(RIVAL).getFaction();
            assertEquals(Phase.OPENING, rival.getPhase());
            final List<Phase> phases = new ArrayList<>();
            phases.add(rival.getPhase());
            int farmAt = -1;
            boolean barracks = false;
            for (int step = 1; step <= 6 * 60 * SECOND; step++)
            {
                match.update(Fixtures.STEP);
                if (farmAt < 0 && count(match, faction.getFarm()) > 0)
                {
                    farmAt = step;
                }
                if (!barracks && count(match, faction.getBarracks()) > 0)
                {
                    barracks = true;
                    assertTrue(count(match, RIVAL, true) >= Rival.FIRST_BARRACKS);
                }
                assertTrue(count(match, RIVAL, true) <= skill.getWorkers());
                assertTrue(count(match, faction.getBarracks()) <= skill.getBarracks());
                if (phases.get(phases.size() - 1) != rival.getPhase())
                {
                    phases.add(rival.getPhase());
                }
                assertTrue(match.getTime() >= skill.getFirstTime() || rival.getArmy().getWaveCount() == 0);
            }
            assertTrue(farmAt > 0 && farmAt <= skill.getThinking() * SECOND + 2, String.valueOf(farmAt));
            assertTrue(barracks);
            assertEquals(skill.getWorkers(), count(match, RIVAL, true));
            assertTrue(phases.get(1) == Phase.GROWING || phases.get(1) == Phase.MASSING, phases.toString());
            final int melee = countUnits(match, faction.getMelee());
            final int distant = countUnits(match, faction.getDistant());
            assertTrue(melee + distant > 0);
            assertTrue(Math.abs(distant * 100 - (melee + distant) * Rival.DISTANT_SHARE) <= 100,
                       melee + " " + distant);
            match.close();
        }
    }

    /**
     * Counts the units of a kind alive.
     *
     * @param match The match.
     * @param kind The kind.
     * @return The count.
     */
    private static int countUnits(Match match, Kind kind)
    {
        int count = 0;
        final Query units = match.getBoard().getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = match.getBoard().getUnit(units.getId(i));
            count += unit.getKind() == kind && !unit.isDead() ? 1 : 0;
        }
        return count;
    }

    /**
     * Its placement: the first footprint met on the squares around a middle cell, walked from the bottom-left cell
     * counter-clockwise; one free cell around it, away from a building planned, out of the lane of the gold.
     */
    @Test
    void testPlacement()
    {
        try (Arena arena = new Arena(Fog.OFF))
        {
            final Match match = arena.getMatch();
            final Placer placer = new Placer(match.getRealm());
            arena.building(Kind.GREAT_HUT, 1, 30, 30);
            final Kind farm = Kind.MUSHROOM_FARM;
            assertTrue(placer.find(farm, 1, 31, 31));
            assertEquals(27, placer.getX());
            assertEquals(27, placer.getY());
            match.getGround().fill(26, 26, true);
            assertTrue(placer.find(farm, 1, 31, 31));
            assertEquals(28, placer.getX());
            assertEquals(27, placer.getY());
            match.getGround().fill(26, 26, false);
            match.getBoard().planBuilding(farm, 1, 27, 27);
            match.getBoard().flush();
            assertTrue(placer.find(farm, 1, 31, 31));
            assertEquals(30, placer.getX());
            assertEquals(27, placer.getY());
            placer.setLane(27, 27, 3, 30, 30, 3);
            assertTrue(placer.find(farm, 1, 31, 31));
            assertEquals(34, placer.getX());
            assertEquals(27, placer.getY());
            placer.clearLane();
            assertTrue(placer.find(farm, 1, 31, 31));
            assertEquals(30, placer.getX());
        }
    }

    /**
     * An attack of the hard computer: not before 4:00 and with 8 soldiers at least, every soldier at rest sent with an
     * attack-move to the other start it knows, the next attack 2:00 later and 4 soldiers larger.
     */
    @Test
    void testWave()
    {
        try (Fixtures fixtures = new Fixtures())
        {
            final Match match = open(fixtures, Skill.HARD, Fog.FULL);
            final Rival rival = match.getRivals().get(RIVAL);
            int step = 0;
            while (rival.getPhase() != Phase.ATTACKING && step < 10 * 60 * SECOND)
            {
                match.update(Fixtures.STEP);
                step++;
            }
            assertEquals(Phase.ATTACKING, rival.getPhase());
            final double launched = match.getTime();
            assertTrue(launched >= Skill.HARD.getFirstTime(), String.valueOf(launched));
            final Army army = rival.getArmy();
            assertTrue(army.getWaveCount() >= Skill.HARD.getFirstArmy());
            assertEquals(Skill.HARD.getFirstArmy() + Skill.HARD.getGrowth(), rival.getWaveSize());
            assertEquals(launched + Skill.HARD.getInterval(), rival.getWaveTime(), 1.0);
            final double half = Kind.GREAT_HUT.getSize() / 2.0;
            assertEquals(match.getLevel().getStartX(1) + half, army.getTargetX(), 1E-9);
            assertEquals(match.getLevel().getStartY(1) + half, army.getTargetY(), 1E-9);
            run(match, 2);
            int advancing = 0;
            final Query units = match.getBoard().getUnits();
            for (int i = 0; i < units.getCount(); i++)
            {
                final long id = units.getId(i);
                final Unit unit = match.getBoard().getUnit(id);
                if (army.isInWave(id))
                {
                    assertTrue(unit.getFight().isAdvancing());
                    advancing++;
                }
            }
            assertEquals(army.getWaveCount(), advancing);
            match.close();
        }
    }

    /**
     * The defense: an enemy raider hurting its town hall calls its soldiers near there, which attack-move to it and
     * kill it; the defense ends {@value Army#ALERT} s after the last blow.
     */
    @Test
    void testDefense()
    {
        try (Fixtures fixtures = new Fixtures())
        {
            final Match match = open(fixtures, Skill.NORMAL, Fog.FULL);
            final Rival rival = match.getRivals().get(RIVAL);
            int step = 0;
            while (count(match, RIVAL, false) < 2 && step < 6 * 60 * SECOND)
            {
                match.update(Fixtures.STEP);
                step++;
            }
            assertTrue(count(match, RIVAL, false) >= 2);
            final Level level = match.getLevel();
            final long hall = findHall(match, RIVAL);
            final double x = level.getStartX(RIVAL) + 1.5;
            final double y = level.getStartY(RIVAL) + 4.0;
            final long raider = match.addUnit(Kind.GOBLIN_RAIDER, 1, x, y);
            match.getBoard().flush();
            run(match, Sight.PERIOD * 2);
            match.give(Order.toward(OrderType.ATTACK, 1, new long[]
            {
                raider
            }, hall));
            int waited = 0;
            while (rival.getPhase() != Phase.DEFENDING && waited < 20 * SECOND)
            {
                match.update(Fixtures.STEP);
                waited++;
            }
            assertEquals(Phase.DEFENDING, rival.getPhase());
            final double place = Math.hypot(rival.getArmy().getAssaultX() - x, rival.getArmy().getAssaultY() - y);
            assertTrue(place < Army.CALL);
            int fought = 0;
            while (match.getBoard().isUnit(raider) && fought < 60 * SECOND)
            {
                match.update(Fixtures.STEP);
                fought++;
            }
            assertFalse(match.getBoard().isUnit(raider));
            final double over = match.getTime();
            while (rival.getPhase() == Phase.DEFENDING && match.getTime() < over + Army.ALERT + 2.0)
            {
                match.update(Fixtures.STEP);
            }
            assertNotEquals(Phase.DEFENDING, rival.getPhase());
            assertTrue(match.getTime() >= over + Army.ALERT - 2.0);
            match.close();
        }
    }

    /**
     * Finds the town hall of a side.
     *
     * @param match The match.
     * @param side The side.
     * @return The town hall, {@link Board#NONE} for none.
     */
    private static long findHall(Match match, int side)
    {
        long found = Board.NONE;
        final Query buildings = match.getBoard().getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = match.getBoard().getBuilding(buildings.getId(i));
            if (building.getSide() == side && building.getKind().isHall() && building.isStanding())
            {
                found = buildings.getId(i);
            }
        }
        return found;
    }

    /**
     * A town hall rebuilt: its town hall fallen, the computer pays a new one with what it has and builds it at its
     * start.
     */
    @Test
    void testRebuild()
    {
        try (Fixtures fixtures = new Fixtures())
        {
            final Match match = open(fixtures, Skill.NORMAL, Fog.FULL);
            run(match, 30 * SECOND);
            match.getRealm().getGraves().fall(findHall(match, RIVAL));
            run(match, 1);
            assertEquals(Board.NONE, findHall(match, RIVAL));
            final Side side = match.getSide(RIVAL);
            side.addGold(Kind.CRYPT.getGold());
            side.addWood(Kind.CRYPT.getWood());
            int step = 0;
            while (findHall(match, RIVAL) == Board.NONE && step < 10 * SECOND)
            {
                match.update(Fixtures.STEP);
                step++;
            }
            final long hall = findHall(match, RIVAL);
            assertNotEquals(Board.NONE, hall);
            final Building building = match.getBoard().getBuilding(hall);
            assertEquals(Kind.CRYPT, building.getKind());
            assertEquals(match.getLevel().getStartX(RIVAL), building.getCellX());
            assertEquals(match.getLevel().getStartY(RIVAL), building.getCellY());
            run(match, (int) (Kind.CRYPT.getTime() + 30) * SECOND);
            assertTrue(match.getBoard().getBuilding(hall).isComplete());
            match.close();
        }
    }

    /**
     * No resource but the rules' ones: over a match of two computers, the gold and the wood of each side never pass
     * what it started with plus what its workers brought home, and the computer never gives an order it cannot pay.
     */
    @Test
    void testResources()
    {
        try (Fixtures fixtures = new Fixtures())
        {
            final Maps maps = fixtures.getMaps();
            final Match match = new Match(maps.play(maps.getBarrows()), Faction.SKELETONS, Faction.GOBLINS, 3L);
            match.getRivals().add(1, Skill.HARD);
            match.getRivals().add(2, Skill.EASY);
            for (int step = 0; step < 10 * 60 * SECOND; step++)
            {
                match.update(Fixtures.STEP);
                for (int number = 1; number <= Side.COUNT; number++)
                {
                    final Side side = match.getSide(number);
                    assertTrue(side.getGold() <= Side.START_GOLD + side.getCount(Side.GOLD_GATHERED));
                    assertTrue(side.getWood() <= Side.START_WOOD + side.getCount(Side.WOOD_GATHERED));
                }
                final Events events = match.getEvents();
                for (int i = 0; i < events.getCount(); i++)
                {
                    final int kind = events.getKind(i);
                    assertFalse(kind == Events.NOT_ENOUGH_GOLD || kind == Events.NOT_ENOUGH_WOOD);
                }
            }
            assertTrue(match.getRivals().get(1).getGiven() > 0);
            match.close();
        }
    }

    /**
     * A hard computer beats an easy one in at least {@value #WINS} of {@value #MATCHES} seeded matches under the full
     * fog: the three maps in turn, the factions swapped every other match.
     */
    @Test
    void testHardBeatsEasy()
    {
        int wins = 0;
        for (long seed = 1; seed <= MATCHES; seed++)
        {
            try (Fixtures fixtures = new Fixtures())
            {
                final Maps maps = fixtures.getMaps();
                final Level level = switch ((int) (seed % 3))
                {
                    case 0 -> maps.createRandom(seed);
                    case 1 -> maps.play(maps.getCrossing());
                    default -> maps.play(maps.getBarrows());
                };
                final Faction first = seed % 2 == 0 ? Faction.SKELETONS : Faction.GOBLINS;
                final Match match = new Match(level, first, first.getOther(), seed, Fog.FULL);
                match.getRivals().add(1, Skill.HARD);
                match.getRivals().add(2, Skill.EASY);
                for (int step = 0; step < LONGEST * 60 * SECOND && match.getResult() == Realm.PLAYING; step++)
                {
                    match.update(Fixtures.STEP);
                }
                wins += match.getResult() == 1 ? 1 : 0;
                match.close();
            }
        }
        assertTrue(wins >= WINS, String.valueOf(wins));
    }
}
