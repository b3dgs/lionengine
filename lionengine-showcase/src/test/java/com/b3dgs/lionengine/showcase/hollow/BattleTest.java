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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the fight of a hunt without the minds of the monsters: the arc and the reach of a swing, the armor
 * formula, the time without damage, what the fallen leave, the monsters that come out of the lairs, and the end of the
 * hunt (REQ-DOC-001, ADR-0183).
 */
final class BattleTest
{
    /** One update step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int SECOND = 60;
    /** Seed of the world. */
    private static final long SEED = 3L;
    /** Tolerance of the positions, in meters. */
    private static final double DELTA = 1.0e-6;
    /** Endurance a swing costs. */
    private static final int EFFORT = 10;
    /** Id of the iron shield. */
    private static final String IRON_SHIELD = "iron_shield";
    /** Id of the chain mail. */
    private static final String CHAIN_MAIL = "chain_mail";
    /** Id of the iron helm. */
    private static final String IRON_HELM = "iron_helm";

    /** The assets, which hold the level and the catalog. */
    private final Assets assets = LevelTest.load();
    /** The objects, without the minds of the monsters. */
    private Realm realm;
    /** The bag of the soldier. */
    private Bag bag;
    /** The effects. */
    private Effects effects;
    /** The body of the soldier. */
    private Soldier soldier;
    /** What the player asks. */
    private Orders orders;
    /** The fight. */
    private Battle battle;
    /** Events seen since the last reset. */
    private int seen;

    /**
     * Creates the test.
     */
    BattleTest()
    {
        super();
    }

    /**
     * Starts a fight of twenty monsters with a bare world.
     */
    @BeforeEach
    void start()
    {
        fight(20);
    }

    /**
     * Releases the assets.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * Starts a fight in a world without monsters.
     *
     * @param target The monsters to slay.
     */
    private void fight(int target)
    {
        realm = new Realm(assets.getLevel(), SEED);
        bag = new Bag(assets.getWares().getCatalog());
        effects = new Effects();
        soldier = new Soldier();
        orders = new Orders();
        battle = new Battle(assets.getLevel(), realm, bag, effects, target);
        seen = 0;
    }

    /**
     * Plays a step of the soldier, of the fight and of the world.
     *
     * @param count The steps.
     */
    private void steps(int count)
    {
        for (int i = 0; i < count; i++)
        {
            soldier.update(realm, bag.getArm(), orders, STEP);
            seen |= battle.update(soldier, STEP);
            realm.update(STEP);
        }
    }

    /**
     * Returns the position of the soldier.
     *
     * @return The position.
     */
    private Transformable position()
    {
        return realm.getPosition(realm.getSoldier());
    }

    /**
     * Adds a monster and returns it once it exists.
     *
     * @param kind The kind.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The id of the monster.
     */
    private long add(Kind kind, double x, double y)
    {
        final Query query = realm.getMonsterQuery();
        realm.addMonster(kind, x, y, 1.0);
        realm.update(STEP);
        return query.getId(query.getCount() - 1);
    }

    /**
     * Adds a monster at a distance and an angle from the soldier.
     *
     * @param distance The distance, in meters.
     * @param degrees The angle from the right, counter-clockwise.
     * @return The id of the monster.
     */
    private long around(double distance, double degrees)
    {
        final double angle = Math.toRadians(degrees);
        return add(Kind.KNIGHT, position().getX() + Math.cos(angle) * distance,
                   position().getY() + Math.sin(angle) * distance);
    }

    /**
     * Returns the health of a monster.
     *
     * @param id The monster.
     * @return The health.
     */
    private int health(long id)
    {
        return realm.getFighter(id).getHealth();
    }

    /**
     * Makes a monster land a blow on the soldier, once the soldier can be hurt, and tells the health it took.
     *
     * @param id The monster.
     * @return The health the soldier lost.
     */
    private int blow(long id)
    {
        final Fighter fighter = realm.getFighter(realm.getSoldier());
        fighter.spawn(Tuning.MAX_HEALTH);
        realm.getMonster(id).think(Mind.STRIKE, 0.0);
        realm.getMonster(id).deal(true);
        steps(1);
        return Tuning.MAX_HEALTH - fighter.getHealth();
    }

    /**
     * A swing strikes the monsters in front of the soldier within reach, in an arc around its aim, and the monsters
     * very close; the others are not struck.
     */
    @Test
    void testArcAndReach()
    {
        final long ahead = around(1.0, 0.0);
        final long edge = around(1.0, 60.0);
        final long beyondArc = around(1.0, 70.0);
        final long behind = around(1.0, 180.0);
        final long reach = around(Tuning.REACH - 0.01, 0.0);
        final long beyondReach = around(Tuning.REACH + 0.1, 0.0);
        final long close = around(0.5, 180.0);
        orders.aim(true, position().getX() + 1.0, position().getY());

        for (int i = 0; i < SECOND / 4; i++)
        {
            steps(1);
        }

        final int struck = Kind.KNIGHT.getHealth() - bag.getDamage();
        assertEquals(struck, health(ahead));
        assertEquals(struck, health(edge));
        assertEquals(struck, health(reach));
        assertEquals(struck, health(close));
        assertEquals(Kind.KNIGHT.getHealth(), health(beyondArc));
        assertEquals(Kind.KNIGHT.getHealth(), health(behind));
        assertEquals(Kind.KNIGHT.getHealth(), health(beyondReach));
        assertEquals(Events.HIT, seen & Events.HIT);
        assertTrue(effects.isActive(0));
        assertEquals(Effects.SLASH, effects.getType(0));
    }

    /**
     * A blow on a skeleton throws bone shards, one on a goblin blood, and a monster slain by the blow is buried, counted
     * and raises the event.
     */
    @Test
    void testWound()
    {
        final long skeleton = add(Kind.SKELETON, position().getX() + 1.0, position().getY());
        final long goblin = add(Kind.GOBLIN, position().getX(), position().getY() + 1.0);
        orders.aim(true, position().getX() + 1.0, position().getY());
        steps(SECOND / 4);

        assertEquals(Effects.BONES, effectTypes().get(1));
        assertEquals(Kind.SKELETON.getHealth() - 12, health(skeleton));
        assertEquals(Kind.GOBLIN.getHealth(), health(goblin));
        assertEquals(Mind.CHASE, realm.getMonster(skeleton).getMind());

        bag.getEquipment().unequip(Bag.WEAPON);
        bag.getEquipment().equip(Bag.WEAPON, bag.create("battle_axe", 1));
        orders.aim(true, position().getX(), position().getY() + 1.0);
        seen = 0;
        steps(SECOND);

        assertEquals(Events.SLAIN, seen & Events.SLAIN);
        assertEquals(Mind.DEAD, realm.getMonster(goblin).getMind());
        assertEquals(1, battle.getKills());
        assertEquals(20, battle.getTarget());
        assertFalse(battle.isCleansed());
        assertTrue(effectTypes().contains(Effects.BLOOD));
    }

    /**
     * Lists the types of the effects shown, in the order of the pool.
     *
     * @return The types.
     */
    private List<Integer> effectTypes()
    {
        final List<Integer> types = new ArrayList<>();
        for (int i = 0; i < Effects.COUNT; i++)
        {
            if (effects.isActive(i))
            {
                types.add(effects.getType(i));
            }
        }
        return types;
    }

    /**
     * A blow of a monster takes {@code damage x 12 / (12 + armor)} health, rounded: the armor of the shield, the
     * armor and the helm adds up.
     */
    @Test
    void testArmorFormula()
    {
        final long skeleton = add(Kind.SKELETON, position().getX() - 0.5, position().getY());
        final long knight = add(Kind.KNIGHT, position().getX() - 0.5, position().getY());
        final long goblin = add(Kind.GOBLIN, position().getX() - 0.5, position().getY());
        final long brute = add(Kind.BRUTE, position().getX() - 0.5, position().getY());

        assertEquals(Kind.SKELETON.getDamage(), blow(skeleton));
        assertEquals(Kind.KNIGHT.getDamage(), blow(knight));
        assertEquals(Kind.GOBLIN.getDamage(), blow(goblin));
        assertEquals(Kind.BRUTE.getDamage(), blow(brute));

        bag.store(bag.create(IRON_SHIELD, 1));
        assertEquals(4, bag.getArmor());
        assertEquals(Math.round(Kind.SKELETON.getDamage() * 12.0 / 16.0), blow(skeleton));
        assertEquals(Math.round(Kind.KNIGHT.getDamage() * 12.0 / 16.0), blow(knight));

        bag.store(bag.create(CHAIN_MAIL, 1));
        bag.store(bag.create(IRON_HELM, 1));
        assertEquals(12, bag.getArmor());
        assertEquals(5, blow(skeleton));
        assertEquals(9, blow(knight));
        assertEquals(3, blow(goblin));
        assertEquals(6, blow(brute));
    }

    /**
     * A blow throws the soldier back from the monster, bleeds, raises the event and leaves the soldier safe for a
     * while, in which no other blow lands; it lands again once the time is over.
     */
    @Test
    void testSafe()
    {
        final long first = add(Kind.GOBLIN, position().getX() - 0.5, position().getY());
        final long second = add(Kind.GOBLIN, position().getX() - 0.5, position().getY());
        final Fighter fighter = realm.getFighter(realm.getSoldier());
        realm.getMonster(first).think(Mind.STRIKE, 0.0);
        realm.getMonster(first).deal(true);
        realm.getMonster(second).think(Mind.STRIKE, 0.0);
        realm.getMonster(second).deal(true);

        steps(1);

        assertEquals(Tuning.MAX_HEALTH - Kind.GOBLIN.getDamage(), fighter.getHealth());
        assertEquals(Events.HURT, seen);
        assertTrue(fighter.isSafe());
        assertEquals(Tuning.SAFE_TIME, fighter.getSafe(), STEP);
        assertEquals(Tuning.KNOCK_SPEED, fighter.getKnockX(), DELTA);
        assertEquals(0.0, fighter.getKnockY(), DELTA);
        assertEquals(Effects.BLOOD, effects.getType(0));

        realm.getMonster(second).think(Mind.STRIKE, 0.0);
        realm.getMonster(second).deal(true);
        steps(SECOND / 2);
        assertEquals(Tuning.MAX_HEALTH - Kind.GOBLIN.getDamage(), fighter.getHealth());

        steps(SECOND / 2);
        assertFalse(fighter.isSafe());
        realm.getMonster(first).think(Mind.STRIKE, 0.0);
        realm.getMonster(first).deal(true);
        steps(1);
        assertEquals(Tuning.MAX_HEALTH - 2 * Kind.GOBLIN.getDamage(), fighter.getHealth());
    }

    /**
     * A blow that takes the last health kills the soldier, with the defeat on top of the hurt.
     */
    @Test
    void testDefeat()
    {
        final long brute = add(Kind.BRUTE, position().getX() + 0.5, position().getY() - 0.5);
        realm.getFighter(realm.getSoldier()).strike(Tuning.MAX_HEALTH - 1, 0.0, 0.0);
        realm.getFighter(realm.getSoldier()).tick(Tuning.STUN_TIME);

        assertEquals(1, blowFrom(brute));

        assertEquals(Events.HURT | Events.DEFEAT, seen);
        assertTrue(realm.getFighter(realm.getSoldier()).isDead());
        assertEquals(0, realm.getFighter(realm.getSoldier()).getHealth());
    }

    /**
     * Makes a monster land a blow on the soldier as it is.
     *
     * @param id The monster.
     * @return The health the soldier lost.
     */
    private int blowFrom(long id)
    {
        final int before = realm.getFighter(realm.getSoldier()).getHealth();
        realm.getMonster(id).think(Mind.STRIKE, 0.0);
        realm.getMonster(id).deal(true);
        steps(1);
        return before - realm.getFighter(realm.getSoldier()).getHealth();
    }

    /**
     * A monster that missed deals no blow.
     */
    @Test
    void testMissed()
    {
        final long goblin = add(Kind.GOBLIN, position().getX() - 0.5, position().getY());
        realm.getMonster(goblin).think(Mind.STRIKE, 0.0);
        realm.getMonster(goblin).deal(false);

        steps(SECOND);

        assertEquals(Tuning.MAX_HEALTH, realm.getFighter(realm.getSoldier()).getHealth());
        assertEquals(0, seen & Events.HURT);
    }

    /**
     * The fallen leave their loot around their body once the delay is over, on free cells, at most as many items as
     * the most a monster leaves.
     */
    @Test
    void testLoot()
    {
        final Query loot = realm.getLootQuery();
        final double x = position().getX();
        final double y = position().getY() + 3.0;
        final int monsters = 30;
        for (int i = 0; i < monsters; i++)
        {
            final long id = add(Kind.KNIGHT, x, y);
            realm.getMonster(id).die(true);
        }
        steps(SECOND / 10);
        assertEquals(0, loot.getCount());
        assertEquals(0, seen & Events.DROP);

        steps(SECOND / 2);

        assertEquals(Events.DROP, seen & Events.DROP);
        assertTrue(loot.getCount() > monsters);
        assertTrue(loot.getCount() <= monsters * Drops.MOST);
        boolean scattered = false;
        for (int i = 0; i < loot.getCount(); i++)
        {
            final Transformable place = realm.getPosition(loot.getId(i));
            final double distance = Math.hypot(place.getX() - x, place.getY() - y);
            scattered |= distance > 0.3;
            assertTrue(distance < 0.6, "Distance " + distance);
            assertTrue(assets.getLevel().isFree((int) Math.floor(place.getX()), (int) Math.floor(place.getY())));
            assertFalse(realm.getLoot(loot.getId(i)).isLeft());
        }
        assertTrue(scattered);
    }

    /**
     * What falls where a wall is lies at the feet of the body instead of in the wall.
     */
    @Test
    void testLootAgainstWall()
    {
        final Query loot = realm.getLootQuery();
        final double x = 23.8;
        final double y = 40.5;
        assertFalse(assets.getLevel().isFree(24, 40));
        for (int i = 0; i < 30; i++)
        {
            realm.getMonster(add(Kind.KNIGHT, x, y)).die(true);
        }

        steps(SECOND);

        boolean onBody = false;
        for (int i = 0; i < loot.getCount(); i++)
        {
            final Transformable place = realm.getPosition(loot.getId(i));
            onBody |= Math.hypot(place.getX() - x, place.getY() - y) < DELTA;
            assertTrue(assets.getLevel().isFree((int) Math.floor(place.getX()), (int) Math.floor(place.getY())));
        }
        assertTrue(onBody);
    }

    /**
     * A monster slain without loot, as the monsters left when the hollow is cleansed, leaves nothing.
     */
    @Test
    void testNoLoot()
    {
        for (int i = 0; i < 30; i++)
        {
            realm.getMonster(add(Kind.KNIGHT, position().getX(), position().getY() + 3.0)).die(false);
        }

        steps(SECOND);

        assertEquals(0, realm.getLootQuery().getCount());
        assertEquals(0, seen & Events.DROP);
    }

    /**
     * While fewer monsters live than the hunt asks for, one comes out of a lair at each respawn time, at a lair, a
     * monster of the family of the lair or its elite, and never more than the hunt asks for.
     */
    @Test
    void testRefill()
    {
        fight(3);
        final Query monsters = realm.getMonsterQuery();
        steps((int) (Tuning.RESPAWN_TIME * SECOND) - 3);
        assertEquals(0, monsters.getCount());

        steps(6);
        assertEquals(1, monsters.getCount());

        steps((int) (Tuning.RESPAWN_TIME * SECOND));
        assertEquals(2, monsters.getCount());
        steps((int) (Tuning.RESPAWN_TIME * SECOND));
        assertEquals(3, monsters.getCount());
        steps(SECOND * 10);

        assertEquals(3, monsters.getCount());
        assertEquals(3, battle.getAlive());
        for (int i = 0; i < monsters.getCount(); i++)
        {
            final long id = monsters.getId(i);
            final Transformable place = realm.getPosition(id);
            boolean lair = false;
            for (final Level.Place candidate : assets.getLevel().getLairs())
            {
                lair |= Math.hypot(place.getX() - candidate.x(), place.getY() - candidate.y()) < DELTA
                        && (candidate.kind() == realm.getMonster(id).getKind()
                            || candidate.kind().getElite() == realm.getMonster(id).getKind());
            }
            assertTrue(lair, "Monster " + i);
            assertEquals(Mind.REST, realm.getMonster(id).getMind());
        }
    }

    /**
     * The monsters out of the lairs never exceed the most alive at once, come out of lairs farther than the respawn
     * distance, and are elites now and then.
     */
    @Test
    void testRefillMost()
    {
        fight(Tuning.MAX_FOES);
        final Level level = assets.getLevel();
        final Level.Place near = level.getLairs().get(0);
        position().setPosition(near.x(), near.y());
        final Query monsters = realm.getMonsterQuery();

        steps((int) (Tuning.RESPAWN_TIME * (Tuning.MAX_MONSTERS + 8)) * SECOND);

        assertEquals(Tuning.MAX_MONSTERS, monsters.getCount());
        assertEquals(Tuning.MAX_MONSTERS, battle.getAlive());
        int elites = 0;
        for (int i = 0; i < monsters.getCount(); i++)
        {
            final Transformable place = realm.getPosition(monsters.getId(i));
            assertTrue(Math.hypot(place.getX() - near.x(), place.getY() - near.y()) > Tuning.RESPAWN_DISTANCE);
            elites += realm.getMonster(monsters.getId(i)).getKind().isElite() ? 1 : 0;
        }
        assertTrue(elites > 0);
        assertTrue(elites < Tuning.MAX_MONSTERS);
    }

    /**
     * Once as many monsters are slain as the hunt asks for, the others crumble without leaving anything, the event is
     * raised once and no monster comes out of a lair any more.
     */
    @Test
    void testCleansed()
    {
        fight(1);
        final long first = add(Kind.SKELETON, position().getX() + 1.0, position().getY());
        final long second = add(Kind.GOBLIN, position().getX() + 8.0, position().getY());
        final long third = add(Kind.BRUTE, position().getX() - 8.0, position().getY());
        bag.getEquipment().unequip(Bag.WEAPON);
        bag.getEquipment().equip(Bag.WEAPON, bag.create("battle_axe", 1));
        orders.aim(true, position().getX() + 1.0, position().getY());

        steps(SECOND / 2);

        assertEquals(Events.SLAIN | Events.VICTORY, seen & (Events.SLAIN | Events.VICTORY));
        assertTrue(battle.isCleansed());
        assertEquals(1, battle.getKills());
        assertEquals(Mind.DEAD, realm.getMonster(first).getMind());
        assertEquals(Mind.DEAD, realm.getMonster(second).getMind());
        assertEquals(Mind.DEAD, realm.getMonster(third).getMind());
        assertTrue(realm.getFighter(second).isDead());
        assertTrue(realm.getFighter(third).isDead());

        seen = 0;
        orders.aim(false, 0.0, 0.0);
        steps(SECOND * 2);

        assertEquals(0, seen & Events.VICTORY);
        assertEquals(3, realm.getMonsterQuery().getCount());
        assertTrue(realm.getLootQuery().getCount() <= Drops.MOST);
    }
}
