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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.bog.Arena;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Chore;
import com.b3dgs.lionengine.showcase.bog.Events;
import com.b3dgs.lionengine.showcase.bog.Facing;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Labor;
import com.b3dgs.lionengine.showcase.bog.Load;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Mine;
import com.b3dgs.lionengine.showcase.bog.Unit;

/**
 * Tests of what the view shows of the economy (real-time-strategy.md, "Display", "Sounds and music" and "Files and
 * formats", ADR-0284): the bursts of the events, the sounds of the world and their limit, the pose of a worker, the
 * frame of a site by its stage and of a mine by its state.
 */
final class EffectsTest
{
    /**
     * Each event of the economy sets off its burst: chips, leaves, glints, a puff and the rings of dust.
     */
    @Test
    void testParticles()
    {
        try (Fixtures fixtures = new Fixtures())
        {
            final SpriteSheet speck = fixtures.getGroup()
                                              .add(new ResourceKey("images/speck"),
                                                   new ResourceKey("images/speck.png"),
                                                   new SheetGrid(1, 1, 1, 1, 0, 0));
            final Effects effects = Effects.create(fixtures.getResources(), speck);
            final Events events = new Events();
            events.add(Events.STROKE, 1, 10.0, 10.0);
            events.add(Events.REFUSED, 1, 10.0, 10.0);
            effects.hear(events);
            assertTrue(effects.getCount() >= Effects.CHIPS_LEAST && effects.getCount() <= Effects.CHIPS_MOST);
            effects.clear();
            events.clear();
            events.add(Events.FELLED, 1, 10.0, 10.0);
            events.add(Events.GLINT, 1, 10.0, 10.0);
            events.add(Events.HAMMER, 1, 10.0, 10.0);
            events.add(Events.STARTED, 1, 10.0, 10.0);
            events.add(Events.BUILT, 1, 10.0, 10.0);
            effects.hear(events);
            assertEquals(Effects.LEAVES + Effects.GLINTS + Effects.PUFF + Effects.RING * 2, effects.getCount());
            effects.update(Fixtures.STEP);
            effects.clear();
            assertEquals(0, effects.getCount());
            effects.release();
        }
    }

    /**
     * The particles of a fight (ADR-0286): ichor and bone shards at a blow and at a death, debris when a building
     * falls, a puff where a sling stone lands; flames over a building under half of its health that the side knows,
     * with smoke under a quarter, none over a building whole.
     */
    @Test
    void testBattleParticles()
    {
        try (Arena arena = new Arena(Fog.OFF))
        {
            final Fixtures fixtures = arena.getFixtures();
            final SpriteSheet speck = fixtures.getGroup()
                                              .add(new ResourceKey("images/speck"),
                                                   new ResourceKey("images/speck.png"),
                                                   new SheetGrid(1, 1, 1, 1, 0, 0));
            final Effects effects = Effects.create(fixtures.getResources(), speck);
            final Events events = new Events();
            events.add(Events.HIT_FLESH, 1, 10.0, 10.0);
            events.add(Events.HIT_BONE, 2, 10.0, 10.0);
            events.add(Events.GOBLIN_DEATH, 1, 10.0, 10.0);
            events.add(Events.SKELETON_DEATH, 2, 10.0, 10.0);
            events.add(Events.FALLEN, 2, 10.0, 10.0);
            events.add(Events.PEBBLE, 1, 10.0, 10.0);
            events.add(Events.CLEAVER, 1, 10.0, 10.0);
            effects.hear(events);
            assertEquals(Effects.DROPS + Effects.SHARDS + Effects.REMAINS * 2 + Effects.RUBBLE + Effects.PUFF_STONE,
                         effects.getCount());
            effects.clear();
            final Match match = arena.getMatch();
            final Building hall = match.getBoard().getBuilding(match.getBoard().getBuildings().getId(0));
            effects.burn(match, Effects.BURN_PERIOD);
            assertEquals(0, effects.getCount());
            hall.hurt((int) (hall.getKind().getHealth() * (1.0 - Effects.SMOKING)) + 1);
            effects.burn(match, Effects.BURN_PERIOD);
            assertEquals(Effects.FLAMES + 1, effects.getCount());
            effects.release();
        }
    }

    /**
     * At most four sounds of the world start a step, each at most once, not again within 0.1 s; an event without a
     * sound is left.
     */
    @Test
    void testSounds()
    {
        try (Harness harness = new Harness(false))
        {
            final Soundboard sounds = harness.getGame().getSounds();
            final int before = harness.getAudio().getPlayed().size();
            for (final int kind : new int[]
            {
                Events.STROKE, Events.STROKE, Events.FELLED, Events.GOLD_DROPPED, Events.WOOD_DROPPED, Events.ENTERED,
                Events.REFUSED, Events.GLINT
            })
            {
                sounds.ask(kind, 10.0, 10.0);
            }
            sounds.setListener(10.0, 10.0);
            sounds.playWorld();
            assertEquals(before + Noises.PER_STEP, harness.getAudio().getPlayed().size());
            sounds.ask(Events.FELLED, 10.0, 10.0);
            sounds.playWorld();
            assertEquals(before + Noises.PER_STEP, harness.getAudio().getPlayed().size());
            sounds.update(Noises.REPEAT);
            sounds.ask(Events.FELLED, 10.0, 10.0);
            sounds.playWorld();
            assertEquals(before + Noises.PER_STEP + 1, harness.getAudio().getPlayed().size());
            assertEquals(-1, Noises.of(Events.CONSTRUCTION_COMPLETE));
        }
    }

    /**
     * A worker is drawn walking with its load, striking, hammering or idle; another unit walking or idle.
     */
    @Test
    void testPoses()
    {
        final Unit unit = new Unit();
        unit.spawn(Kind.GOBLIN_DIGGER, 1);
        assertEquals(Poses.IDLE, Poses.of(unit));
        unit.show(true, Facing.DOWN, Fixtures.STEP);
        assertEquals(Poses.WALK, Poses.of(unit));
        unit.getChore().carry(Load.WOOD, 1);
        assertEquals(Poses.CARRY_WOOD, Poses.of(unit));
        unit.getChore().drop();
        unit.getChore().carry(Load.GOLD, 1);
        assertEquals(Poses.CARRY_GOLD, Poses.of(unit));
        unit.show(false, Facing.DOWN, Fixtures.STEP);
        unit.getChore().startWork(Chore.WORK, Chore.STRIKE);
        assertEquals(Poses.STRIKE, Poses.of(unit));
        unit.getChore().startWork(Chore.WORK, Chore.BUILD);
        assertEquals(Poses.HAMMER, Poses.of(unit));
        unit.spawn(Kind.GOBLIN_RAIDER, 1);
        assertEquals(Poses.IDLE, Poses.of(unit));
        unit.show(true, Facing.DOWN, Fixtures.STEP);
        assertEquals(Poses.WALK, Poses.of(unit));
    }

    /**
     * A site is drawn in three stages by its progress, then complete; a mine still, lit with a worker inside, caved.
     */
    @Test
    void testFrames()
    {
        final Building building = new Building();
        building.plan(Kind.WAR_CAMP, 1, 10, 10);
        building.start();
        final int stages = 3;
        final int first = 3 + Kind.WAR_CAMP.getFrame() * stages;
        assertEquals(first, Actors.getFrame(building));
        building.build(Kind.WAR_CAMP.getTime() / 2.0);
        assertEquals(first + 1, Actors.getFrame(building));
        building.build(Kind.WAR_CAMP.getTime() * 0.4);
        assertEquals(first + 2, Actors.getFrame(building));
        building.build(Kind.WAR_CAMP.getTime());
        assertEquals(Kind.WAR_CAMP.getFrame(), Actors.getFrame(building));
        assertEquals(Kind.WAR_CAMP.getHealth(), building.getHealth());

        final Mine mine = new Mine();
        mine.open(1, 1, Labor.LOAD);
        assertEquals(0, Actors.getFrame(mine));
        mine.enter();
        assertEquals(1, Actors.getFrame(mine));
        mine.take(Labor.LOAD * 2);
        assertEquals(2, Actors.getFrame(mine));
    }
}
