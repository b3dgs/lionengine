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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Battle;
import com.b3dgs.lionengine.showcase.hollow.Drops;
import com.b3dgs.lionengine.showcase.hollow.Effects;
import com.b3dgs.lionengine.showcase.hollow.Events;
import com.b3dgs.lionengine.showcase.hollow.Field;
import com.b3dgs.lionengine.showcase.hollow.Fighter;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Mind;
import com.b3dgs.lionengine.showcase.hollow.Orders;
import com.b3dgs.lionengine.showcase.hollow.PropKind;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Shots;
import com.b3dgs.lionengine.showcase.hollow.Soldier;
import com.b3dgs.lionengine.showcase.hollow.Splashes;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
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
    /** Side of the area around a point that the walls are queried in, in meters. */
    private static final double POINT = 1.0e-6;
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
    /** The places struck. */
    private Splashes splashes;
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
        fight(target, Tuning.DEFAULT_LOOT);
    }

    /**
     * Starts a fight in a world without monsters, with a share of the loot.
     *
     * @param target The monsters to slay.
     * @param loot The share of the loot, in percent.
     */
    private void fight(int target, int loot)
    {
        realm = new Realm(assets.getLevel(), SEED);
        bag = new Bag(assets.getWares().getCatalog());
        effects = new Effects();
        soldier = new Soldier();
        orders = new Orders();
        battle = new Battle(assets.getLevel(), realm, bag, effects, target, loot);
        splashes = battle.getSplashes();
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
        realm.getMonster(id).ask(Mind.STRIKE);
        realm.getMonster(id).ready();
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

        assertEquals(Splashes.BONES, splashTypes().get(0));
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
        assertTrue(splashTypes().contains(Splashes.BLOOD));
    }

    /**
     * Lists the kinds of the splashes told, in order.
     *
     * @return The kinds.
     */
    private List<Integer> splashTypes()
    {
        final List<Integer> types = new ArrayList<>();
        for (int i = 0; i < splashes.getCount(); i++)
        {
            types.add(splashes.getType(i));
        }
        return types;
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
     * The damage of a blow on the soldier: weakened by the armor, halved again by the raised shield when guarded, at
     * least {@code 1} unless parried, which takes nothing.
     */
    @Test
    void testGuardFormula()
    {
        assertEquals(20, Battle.damage(20, 0, Soldier.Block.OPEN));
        assertEquals(10, Battle.damage(20, 0, Soldier.Block.GUARDED));
        assertEquals(0, Battle.damage(20, 0, Soldier.Block.PARRIED));
        assertEquals(10, Battle.damage(20, 12, Soldier.Block.OPEN));
        assertEquals(5, Battle.damage(20, 12, Soldier.Block.GUARDED));
        assertEquals(1, Battle.damage(1, 0, Soldier.Block.GUARDED));
        assertEquals(1, Battle.damage(1, 12, Soldier.Block.GUARDED));
    }

    /**
     * The shield raised toward a monster for longer than the parry window halves its blow, which still throws the
     * soldier back; a blow from behind the shield is not weakened.
     */
    @Test
    void testGuarded()
    {
        bag.store(bag.create(IRON_SHIELD, 1));
        final long front = add(Kind.KNIGHT, position().getX() - 2.0, position().getY());
        final long back = add(Kind.KNIGHT, position().getX() + 2.0, position().getY());
        final long open = Math.round(Kind.KNIGHT.getDamage() * 12.0 / 16.0);
        orders.guard(true);
        orders.aim(false, position().getX() - 5.0, position().getY());
        steps(SECOND / 2);

        assertEquals(Math.round(Kind.KNIGHT.getDamage() * 12.0 / 16.0 / 2.0), blow(front));
        assertEquals(Events.HURT, seen & (Events.HURT | Events.PARRY));
        assertTrue(realm.getFighter(realm.getSoldier()).isStunned());
        steps(SECOND);
        assertEquals(open, blow(back));
    }

    /**
     * The shield raised toward a monster right before its blow parries it: no health lost, no throw, no time without
     * damage, the parry heard and a spark shown; the same blow later than the parry window is only guarded.
     */
    @Test
    void testParry()
    {
        bag.store(bag.create(IRON_SHIELD, 1));
        final long monster = add(Kind.KNIGHT, position().getX() - 0.5, position().getY());
        final Fighter fighter = realm.getFighter(realm.getSoldier());
        orders.aim(false, position().getX() - 2.0, position().getY());
        orders.guard(true);
        seen = 0;

        assertEquals(0, blow(monster));
        assertEquals(Events.PARRY, seen & (Events.HURT | Events.PARRY));
        assertFalse(fighter.isStunned());
        assertFalse(fighter.isSafe());
        assertEquals(0.0, fighter.getKnockX(), DELTA);
        assertTrue(effects.isActive(0));
        assertEquals(Effects.SLASH, effects.getType(0));
        assertTrue(effects.getX(0) < position().getX());

        steps(4);
        seen = 0;
        assertEquals(0, blow(monster));
        assertEquals(Events.PARRY, seen & Events.PARRY);

        steps((int) Math.ceil(Tuning.PARRY_WINDOW / STEP));
        seen = 0;
        assertTrue(blow(monster) > 0);
        assertEquals(Events.HURT, seen & (Events.HURT | Events.PARRY));
    }

    /**
     * Without a shield, asking for it neither weakens nor parries a blow.
     */
    @Test
    void testNoShield()
    {
        final long monster = add(Kind.KNIGHT, position().getX() - 0.5, position().getY());
        orders.aim(false, position().getX() - 2.0, position().getY());
        orders.guard(true);
        seen = 0;

        assertEquals(Kind.KNIGHT.getDamage(), blow(monster));
        assertFalse(soldier.isGuarding());
        assertEquals(Events.HURT, seen & (Events.HURT | Events.PARRY));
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
        realm.getMonster(first).ask(Mind.STRIKE);
        realm.getMonster(first).ready();
        realm.getMonster(first).deal(true);
        realm.getMonster(second).ask(Mind.STRIKE);
        realm.getMonster(second).ready();
        realm.getMonster(second).deal(true);

        steps(1);

        assertEquals(Tuning.MAX_HEALTH - Kind.GOBLIN.getDamage(), fighter.getHealth());
        assertEquals(Events.HURT, seen);
        assertTrue(fighter.isSafe());
        assertEquals(Tuning.SAFE_TIME, fighter.getSafe(), STEP);
        assertEquals(Tuning.KNOCK_SPEED, fighter.getKnockX(), DELTA);
        assertEquals(0.0, fighter.getKnockY(), DELTA);
        assertEquals(Splashes.BLOOD, splashes.getType(0));

        realm.getMonster(second).ask(Mind.STRIKE);

        realm.getMonster(second).ready();
        realm.getMonster(second).deal(true);
        steps(SECOND / 2);
        assertEquals(Tuning.MAX_HEALTH - Kind.GOBLIN.getDamage(), fighter.getHealth());

        steps(SECOND / 2);
        assertFalse(fighter.isSafe());
        realm.getMonster(first).ask(Mind.STRIKE);
        realm.getMonster(first).ready();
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
        realm.getMonster(id).ask(Mind.STRIKE);
        realm.getMonster(id).ready();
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
        realm.getMonster(goblin).ask(Mind.STRIKE);
        realm.getMonster(goblin).ready();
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
     * A place is heard on the screen or a meter around it, not beyond.
     */
    @Test
    void testHeard()
    {
        assertTrue(Events.isHeard(0.0, 0.0));
        assertTrue(Events.isHeard(-Tuning.HEARD_X, Tuning.HEARD_Y));
        assertFalse(Events.isHeard(Tuning.HEARD_X + 0.1, 0.0));
        assertFalse(Events.isHeard(0.0, -Tuning.HEARD_Y - 0.1));
        assertTrue(Tuning.HEARD_X > Tuning.VIEW_WIDTH / 2.0);
        assertTrue(Tuning.HEARD_Y > Tuning.VIEW_WIDTH * Game.HEIGHT / Game.WIDTH / 2.0);
    }

    /**
     * An arrow striking a monster out of the screen wounds it without a sound, and the loot of a monster dying there
     * falls without a sound.
     */
    @Test
    void testFarUnheard()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final double far = Tuning.HEARD_Y + 1.0;
        final long knight = add(Kind.KNIGHT, position().getX(), position().getY() + far);

        fire(0.0, 1.0);

        assertEquals(Kind.KNIGHT.getHealth() - 13, health(knight));
        assertEquals(0, seen & (Events.HIT | Events.SLAIN));
        assertEquals(Events.SHOOT, seen & Events.SHOOT);

        final Query loot = realm.getLootQuery();
        realm.getMonster(knight).die(true);
        seen = 0;
        steps(SECOND);

        assertTrue(loot.getCount() > 0);
        assertEquals(0, seen & Events.DROP);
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
            final Kind kind = realm.getMonster(monsters.getId(i)).getKind();
            elites += kind.getElite() == kind ? 1 : 0;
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

    /**
     * Puts the soldier somewhere, still.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    private void put(double x, double y)
    {
        position().setPosition(x, y);
        position().setPreviousPosition(x, y);
    }

    /**
     * Wears a weapon in place of the one worn.
     *
     * @param id The id of the weapon.
     */
    private void wield(String id)
    {
        bag.getEquipment().unequip(Bag.WEAPON);
        bag.getEquipment().equip(Bag.WEAPON, bag.create(id, 1));
    }

    /**
     * Puts ammunition in the backpack.
     *
     * @param id The id of the ammunition.
     * @param count The count.
     */
    private void load(String id, int count)
    {
        assertEquals(0, bag.store(bag.create(id, count)));
    }

    /**
     * Asks one swing or one shot toward a place near the soldier, and plays it until its blow landed and the rest.
     *
     * @param dx The horizontal distance of the place, in meters.
     * @param dy The vertical distance of the place, in meters.
     */
    private void fire(double dx, double dy)
    {
        seen = 0;
        orders.aim(true, position().getX() + dx, position().getY() + dy);
        steps(1);
        orders.aim(false, 0.0, 0.0);
        steps(SECOND * 2 / 3);
    }

    /**
     * Counts the shots in flight.
     *
     * @return The count.
     */
    private int flying()
    {
        int count = 0;
        for (int i = 0; i < Shots.COUNT; i++)
        {
            count += battle.getShots().isActive(i) ? 1 : 0;
        }
        return count;
    }

    /**
     * Finds the index of the first prop of a kind with the cells to its left open.
     *
     * @param kinds The kinds wanted.
     * @param open The count of open cells wanted at its left.
     * @return The index of the prop, negative if none.
     */
    private int findProp(PropKind[] kinds, int open)
    {
        final Field field = realm.getField();
        int found = -1;
        for (int i = 0; i < field.getCount() && found < 0; i++)
        {
            boolean wanted = false;
            for (final PropKind kind : kinds)
            {
                wanted |= field.getKind(i) == kind;
            }
            final int column = (int) field.getX(i);
            final int row = (int) field.getY(i);
            boolean clear = wanted;
            for (int cell = 1; cell <= open; cell++)
            {
                clear &= field.isFree(column - cell, row);
            }
            if (clear)
            {
                found = i;
            }
        }
        assertTrue(found >= 0);
        return found;
    }

    /**
     * Places the soldier at the left of a prop, in its row.
     *
     * @param index The prop.
     * @param distance The distance to the prop, in meters.
     */
    private void leftOf(int index, double distance)
    {
        final Field field = realm.getField();
        put(field.getX(index) - distance, field.getY(index) - 0.1);
    }

    /**
     * A bow takes an arrow from the backpack and lets it fly toward the aim, with the damage of the bow, and tells the
     * shot; the weapon stays in hand.
     */
    @Test
    void testShoot()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);

        fire(-5.0, 0.0);

        assertEquals(Events.SHOOT, seen & Events.SHOOT);
        assertEquals(4, bag.getAmmoCount());
        assertEquals(1, flying());
        final Shots shots = battle.getShots();
        assertTrue(shots.isActive(0));
        assertEquals(13, shots.getDamage(0));
        assertEquals(-1.0, shots.getDirectionX(0), DELTA);
        assertEquals(0.0, shots.getDirectionY(0), DELTA);
        assertFalse(shots.isBolt(0));
        assertTrue(shots.getX(0) < position().getX() - 0.4);
        assertEquals(position().getY(), shots.getY(0), DELTA);
        assertFalse(effectTypes().contains(Effects.SLASH));
    }

    /**
     * An arrow flies at its speed and ends after its range if it meets nothing.
     */
    @Test
    void testShotRange()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final double y = position().getY();

        fire(0.0, 1.0);

        assertTrue(battle.getShots().isActive(0));
        assertTrue(battle.getShots().getY(0) > y + 5.0);
        steps(SECOND);
        assertFalse(battle.getShots().isActive(0));
        assertEquals(y + 0.4 + Tuning.SHOT_RANGE, battle.getShots().getY(0), 0.5);
    }

    /**
     * The arrow wounds the first monster on its way for the damage of the bow, which it pushes, and stops there: the
     * monster behind is not touched.
     */
    @Test
    void testArrowWounds()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final long first = add(Kind.KNIGHT, position().getX() - 3.0, position().getY());
        final long second = add(Kind.KNIGHT, position().getX() - 5.0, position().getY());

        fire(-5.0, 0.0);

        assertEquals(Kind.KNIGHT.getHealth() - 13, health(first));
        assertEquals(Kind.KNIGHT.getHealth(), health(second));
        assertFalse(battle.getShots().isActive(0));
        assertEquals(Events.HIT, seen & Events.HIT);
        assertTrue(realm.getFighter(first).isStunned());
        assertEquals(Mind.CHASE, realm.getMonster(first).getMind());
        assertEquals(0, seen & Events.SLAIN);
    }

    /**
     * An arrow flies its way of a step as a ray: in one long step it passes a monster, ending far beyond it, and
     * still wounds it, the monster behind it untouched.
     */
    @Test
    void testArrowLongStep()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final long first = add(Kind.KNIGHT, position().getX() - 3.0, position().getY());
        final long second = add(Kind.KNIGHT, position().getX() - 5.0, position().getY());
        orders.aim(true, position().getX() - 5.0, position().getY());
        for (int i = 0; i < SECOND && flying() == 0; i++)
        {
            steps(1);
        }
        orders.aim(false, 0.0, 0.0);
        assertEquals(1, flying());
        final double hitch = 0.5;
        assertTrue(Tuning.SHOT_SPEED * hitch > 3.0 + Tuning.SHOT_RADIUS * 2.0);

        seen |= battle.update(soldier, hitch);

        assertEquals(Kind.KNIGHT.getHealth() - 13, health(first));
        assertEquals(Kind.KNIGHT.getHealth(), health(second));
        assertEquals(0, flying());
        assertEquals(realm.getPosition(first).getX() + Tuning.SHOT_RADIUS, battle.getShots().getX(0), DELTA);
    }

    /**
     * An arrow slays a frail monster, which is counted.
     */
    @Test
    void testArrowSlays()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final long goblin = add(Kind.GOBLIN, position().getX() - 2.0, position().getY());
        assertTrue(Kind.GOBLIN.getHealth() > 13);

        fire(-5.0, 0.0);
        assertEquals(Kind.GOBLIN.getHealth() - 13, health(goblin));
        fire(-5.0, 0.0);

        assertEquals(Mind.DEAD, realm.getMonster(goblin).getMind());
        assertEquals(1, battle.getKills());
    }

    /**
     * An arrow stops at the side of a wall, short of its range.
     */
    @Test
    void testArrowWall()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        assertFalse(assets.getLevel().isFree(24, 40));
        put(23.2, 40.5);

        fire(5.0, 0.0);
        steps(SECOND);

        assertFalse(battle.getShots().isActive(0));
        assertEquals(24.0, battle.getShots().getX(0), DELTA);
    }

    /**
     * An arrow stops at the trunk of a tree and does not wound the monster behind it.
     */
    @Test
    void testArrowTrunk()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final int tree = findProp(new PropKind[]
        {
            PropKind.TREE, PropKind.DEAD_TREE
        }, 3);
        leftOf(tree, 2.0);
        final double x = realm.getField().getX(tree);
        final long behind = add(Kind.KNIGHT, x + 1.0, position().getY());

        fire(5.0, 0.0);
        steps(SECOND);

        assertFalse(battle.getShots().isActive(0));
        assertTrue(battle.getShots().getX(0) < x);
        assertTrue(battle.getShots().getX(0) > x - 0.4);
        assertEquals(Kind.KNIGHT.getHealth(), health(behind));
    }

    /**
     * An arrow flies over the water and wounds the monster beyond it.
     */
    @Test
    void testArrowWater()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final Level level = assets.getLevel();
        final Field field = realm.getField();
        boolean done = false;
        for (int y = 0; y < level.getHeight() && !done; y++)
        {
            for (int x = 2; x < level.getWidth() - 6 && !done; x++)
            {
                final boolean lake = !level.getThings().isEmpty(x, y) && TilesTest.isWater(level.getThings().get(x, y));
                final boolean shore = field.isFree(x - 1, y) && field.isFree(x - 2, y);
                if (lake && shore)
                {
                    for (int far = x + 1; far < x + 6 && !done; far++)
                    {
                        done = field.isFree(far, y) && crossable(x - 2, far, y);
                        if (done)
                        {
                            put(x - 1.5, y + 0.5);
                            final long foe = add(Kind.KNIGHT, far + 0.5, y + 0.5);

                            fire(far + 1.0 - x, 0.0);

                            assertEquals(Kind.KNIGHT.getHealth() - 13, health(foe));
                            assertFalse(battle.getShots().isActive(0));
                        }
                    }
                }
            }
        }
        assertTrue(done);
    }

    /**
     * Tells whether an arrow flies along a row between two cells: nothing there stops it, and a lake lies between.
     *
     * @param from The first column.
     * @param to The last column.
     * @param row The row.
     * @return {@code true} if the way is clear and holds water.
     */
    private boolean crossable(int from, int to, int row)
    {
        final Field field = realm.getField();
        boolean water = false;
        boolean clear = true;
        for (double x = from + 0.5; x <= to + 0.5; x += 0.1)
        {
            final int column = (int) Math.floor(x);
            clear &= field.queryWalls(new Box(x, row + 0.5, POINT, POINT), new Box[0]) == 0
                     && field.getBarrel(x, row + 0.5, 0.5) < 0;
            water |= !assets.getLevel().getThings().isEmpty(column, row)
                     && TilesTest.isWater(assets.getLevel().getThings().get(column, row));
        }
        return clear && water;
    }

    /**
     * Without ammunition nothing is shot, and a crossbow does not take arrows.
     */
    @Test
    void testNoAmmo()
    {
        wield("short_bow");
        fire(5.0, 0.0);
        assertEquals(0, seen & Events.SHOOT);
        assertEquals(0, flying());

        wield("crossbow");
        load(Bag.ARROW, 5);
        fire(5.0, 0.0);
        assertEquals(0, seen & Events.SHOOT);
        assertEquals(0, flying());
        assertEquals(5, bag.getBackpack().count(assets.getWares().getCatalog().getDefinition(Bag.ARROW)));
    }

    /**
     * A crossbow shoots a bolt that wounds harder than an arrow, and an arrow stays in the backpack.
     */
    @Test
    void testBolt()
    {
        wield("crossbow");
        load(Bag.BOLT, 3);
        final long brute = add(Kind.BRUTE, position().getX() - 3.0, position().getY());

        fire(-5.0, 0.0);

        assertEquals(Events.SHOOT, seen & Events.SHOOT);
        assertTrue(battle.getShots().isBolt(0));
        assertEquals(34, battle.getShots().getDamage(0));
        assertEquals(2, bag.getAmmoCount());
        assertEquals(Kind.BRUTE.getHealth() - 34, health(brute));
    }

    /**
     * A swing breaks the barrel in front of the soldier, which tells it, opens its cell and is found no more.
     */
    @Test
    void testBarrelSwing()
    {
        final int barrel = findProp(new PropKind[]
        {
            PropKind.BARREL
        }, 1);
        final Field field = realm.getField();
        put(field.getX(barrel) - 0.8, field.getY(barrel));

        fire(1.0, 0.0);

        assertEquals(Events.BREAK, seen & Events.BREAK);
        assertTrue(field.isBroken(barrel));
        assertTrue(field.isFree((int) field.getX(barrel), (int) field.getY(barrel)));
        assertNotEquals(barrel, field.getBarrel(field.getX(barrel), field.getY(barrel), 0.5));
        assertTrue(splashTypes().contains(Splashes.WOOD));
    }

    /**
     * A blow too weak to break a barrel only hits it, and a second one breaks it.
     */
    @Test
    void testBarrelWeak()
    {
        final int barrel = findProp(new PropKind[]
        {
            PropKind.BARREL
        }, 1);
        final Field field = realm.getField();
        bag.getEquipment().unequip(Bag.WEAPON);
        put(field.getX(barrel) - 0.8, field.getY(barrel));

        fire(1.0, 0.0);

        assertEquals(Events.HIT, seen & Events.HIT);
        assertEquals(0, seen & Events.BREAK);
        assertFalse(field.isBroken(barrel));

        fire(1.0, 0.0);

        assertEquals(Events.BREAK, seen & Events.BREAK);
        assertTrue(field.isBroken(barrel));
    }

    /**
     * An arrow breaks a barrel it meets, and stops there.
     */
    @Test
    void testBarrelArrow()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final int barrel = findProp(new PropKind[]
        {
            PropKind.BARREL
        }, 3);
        final Field field = realm.getField();
        put(field.getX(barrel) - 2.5, field.getY(barrel));

        fire(5.0, 0.0);

        assertEquals(Events.BREAK, seen & Events.BREAK);
        assertTrue(field.isBroken(barrel));
        assertFalse(battle.getShots().isActive(0));
    }

    /**
     * Breaks every barrel of the level with a swing each, and counts what they leave.
     *
     * @param rate The share of the loot, in percent.
     * @return The count of items on the ground, all on free cells.
     */
    private int breakAll(int rate)
    {
        fight(20, rate);
        wield("battle_axe");
        final Field field = realm.getField();
        int barrels = 0;
        for (int i = 0; i < field.getCount(); i++)
        {
            if (field.getKind(i) == PropKind.BARREL)
            {
                barrels++;
                soldier.refresh(Tuning.MAX_ENDURANCE);
                put(field.getX(i) - 0.8, field.getY(i));
                fire(1.0, 0.0);
                assertTrue(field.isBroken(i), "Barrel " + i);
            }
        }
        assertTrue(barrels > 3);
        final Query loot = realm.getLootQuery();
        for (int i = 0; i < loot.getCount(); i++)
        {
            final Transformable place = realm.getPosition(loot.getId(i));
            assertTrue(assets.getLevel().isFree((int) Math.floor(place.getX()), (int) Math.floor(place.getY())));
        }
        return loot.getCount();
    }

    /**
     * The broken barrels leave loot as the share asked: the most at the most, fewer at a very low share.
     */
    @Test
    void testBarrelLoot()
    {
        final int most = breakAll(Tuning.MAX_LOOT);
        final int few = breakAll(1);

        assertTrue(most > 0);
        assertTrue(few < most);
    }

    /**
     * Places the soldier in a fire, as the first one of the level.
     *
     * @return The index of the fire.
     */
    private int inFire()
    {
        final Field field = realm.getField();
        int fire = -1;
        for (int i = 0; i < field.getCount() && fire < 0; i++)
        {
            fire = field.getKind(i) == PropKind.FIRE ? i : -1;
        }
        assertTrue(fire >= 0);
        put(field.getX(fire), field.getY(fire));
        return fire;
    }

    /**
     * A soldier standing in a fire loses the burn damage every burn period whatever its armor and its time without
     * damage, and the burn is told.
     */
    @Test
    void testBurn()
    {
        bag.getEquipment().equip(Bag.ARMOR, bag.create(CHAIN_MAIL, 1));
        inFire();
        final Fighter fighter = realm.getFighter(realm.getSoldier());
        fighter.protect(10.0);
        int burns = 0;

        for (int i = 0; i < SECOND * 2; i++)
        {
            seen = 0;
            steps(1);
            burns += (seen & Events.BURN) == 0 ? 0 : 1;
        }

        assertTrue(burns >= 4 && burns <= 5, "Burns " + burns);
        assertEquals(Tuning.MAX_HEALTH - burns * Tuning.BURN_DAMAGE, fighter.getHealth());
        assertTrue(effectTypes().contains(Effects.BURN));
    }

    /**
     * The burn waits for its period: one burn at first, none in the half of the period, another after it.
     */
    @Test
    void testBurnPeriod()
    {
        inFire();
        final Fighter fighter = realm.getFighter(realm.getSoldier());

        steps(1);
        assertEquals(Tuning.MAX_HEALTH - Tuning.BURN_DAMAGE, fighter.getHealth());
        steps(SECOND / 4);
        assertEquals(Tuning.MAX_HEALTH - Tuning.BURN_DAMAGE, fighter.getHealth());
        steps(SECOND / 4 + 3);
        assertEquals(Tuning.MAX_HEALTH - 2 * Tuning.BURN_DAMAGE, fighter.getHealth());
    }

    /**
     * A soldier who burns to its last health dies of it, with the burn and the defeat told, and burns no more.
     */
    @Test
    void testBurnDeath()
    {
        inFire();
        final Fighter fighter = realm.getFighter(realm.getSoldier());
        fighter.strike(Tuning.MAX_HEALTH - Tuning.BURN_DAMAGE, 0.0, 0.0);
        fighter.tick(Tuning.STUN_TIME);

        steps(1);

        assertEquals(Events.BURN | Events.DEFEAT, seen & (Events.BURN | Events.DEFEAT));
        assertTrue(fighter.isDead());
        seen = 0;
        steps(SECOND * 2);
        assertEquals(0, seen & Events.BURN);
        assertEquals(0, fighter.getHealth());
    }

    /**
     * A monster standing in a fire is not burnt.
     */
    @Test
    void testBurnMonster()
    {
        final int fire = inFire();
        final Field field = realm.getField();
        final long monster = add(Kind.KNIGHT, field.getX(fire), field.getY(fire));

        steps(SECOND * 2);

        assertEquals(Kind.KNIGHT.getHealth(), health(monster));
    }

    /**
     * The fire is heard near, every fire period, and not from afar; a soldier far from a fire does not burn.
     */
    @Test
    void testFire()
    {
        final Field field = realm.getField();
        final int fire = inFire();
        put(field.getX(fire) + 3.0, field.getY(fire));

        steps(1);
        assertEquals(Events.FIRE, seen & Events.FIRE);
        seen = 0;
        steps(SECOND);
        assertEquals(0, seen & Events.FIRE);
        steps(SECOND / 2 + 3);
        assertEquals(Events.FIRE, seen & Events.FIRE);
        assertEquals(Tuning.MAX_HEALTH, realm.getFighter(realm.getSoldier()).getHealth());

        int far = -1;
        for (int y = 0; y < assets.getLevel().getHeight() && far < 0; y++)
        {
            for (int x = 0; x < assets.getLevel().getWidth() && far < 0; x++)
            {
                far = assets.getLevel().isFree(x, y) && !field.isFireNear(x + 0.5, y + 0.5, Tuning.FIRE_HEARD)
                      ? y * assets.getLevel().getWidth() + x
                      : -1;
            }
        }
        assertTrue(far >= 0);
        put(far % assets.getLevel().getWidth() + 0.5, far / assets.getLevel().getWidth() + 0.5);
        seen = 0;
        steps(SECOND * 3);
        assertEquals(0, seen & (Events.FIRE | Events.BURN));
    }

    /**
     * A troll that strikes keeps striking when struck and is not thrown back, while a skeleton that strikes is struck
     * out of its blow to chase; a troll at rest is woken to chase.
     */
    @Test
    void testTroll()
    {
        final long troll = add(Kind.TROLL, position().getX() + 1.0, position().getY());
        final long skeleton = add(Kind.SKELETON, position().getX() + 1.0, position().getY() + 0.3);
        final long sleeper = add(Kind.TROLL, position().getX() + 1.0, position().getY() - 0.3);
        realm.getMonster(troll).ask(Mind.STRIKE);
        realm.getMonster(troll).ready();
        realm.getMonster(skeleton).ask(Mind.STRIKE);
        realm.getMonster(skeleton).ready();
        realm.getMonster(sleeper).ask(Mind.REST);

        fire(1.0, 0.0);

        assertEquals(Kind.TROLL.getHealth() - bag.getDamage(), health(troll));
        assertEquals(Mind.STRIKE, realm.getMonster(troll).getMind());
        assertEquals(Mind.CHASE, realm.getMonster(skeleton).getMind());
        assertEquals(Mind.CHASE, realm.getMonster(sleeper).getMind());
        assertFalse(realm.getFighter(troll).isStunned());
        assertEquals(0.0, realm.getFighter(troll).getKnockX(), DELTA);
        assertEquals(Kind.SKELETON.getHealth() - bag.getDamage(), health(skeleton));
        assertTrue(realm.getFighter(skeleton).isStunned());
        assertTrue(realm.getFighter(skeleton).getKnockX() > 0.0);
    }

    /**
     * A troll is steady, and an arrow does not throw it back either.
     */
    @Test
    void testTrollArrow()
    {
        wield("short_bow");
        load(Bag.ARROW, 5);
        final long troll = add(Kind.TROLL, position().getX() - 3.0, position().getY());

        fire(-5.0, 0.0);

        assertEquals(Kind.TROLL.getHealth() - 13, health(troll));
        assertFalse(realm.getFighter(troll).isStunned());
        assertFalse(battle.getShots().isActive(0));
    }

    /**
     * A blow that slays two monsters at the last kill counts only the target, and the hollow is cleansed.
     */
    @Test
    void testKillsTarget()
    {
        fight(1);
        final long first = add(Kind.GOBLIN, position().getX() + 1.0, position().getY());
        final long second = add(Kind.GOBLIN, position().getX() + 1.0, position().getY() + 0.3);
        wield("battle_axe");

        fire(1.0, 0.0);

        assertEquals(Mind.DEAD, realm.getMonster(first).getMind());
        assertEquals(Mind.DEAD, realm.getMonster(second).getMind());
        assertEquals(1, battle.getKills());
        assertEquals(1, battle.getTarget());
        assertTrue(battle.isCleansed());
        assertEquals(Events.SLAIN | Events.VICTORY, seen & (Events.SLAIN | Events.VICTORY));
    }
}
