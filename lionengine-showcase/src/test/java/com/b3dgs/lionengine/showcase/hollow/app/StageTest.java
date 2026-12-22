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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Drops;
import com.b3dgs.lionengine.showcase.hollow.Effects;
import com.b3dgs.lionengine.showcase.hollow.Events;
import com.b3dgs.lionengine.showcase.hollow.Fighter;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Mind;
import com.b3dgs.lionengine.showcase.hollow.Phase;
import com.b3dgs.lionengine.showcase.hollow.Pose;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Shots;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the rules of a hunt on the real level, without display or sound: the ready pause, the walk and the walls, the
 * swing and the blows, the monsters slain and what they leave, the items picked up, drunk, worn and thrown, the end of
 * a hunt, and the hunts told apart by their seed (REQ-DOC-001, ADR-0183).
 */
final class StageTest
{
    /** One update step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 5L;
    /** Tolerance of the positions, in meters. */
    private static final double DELTA = 1.0e-6;
    /** Longest wait, in steps. */
    private static final int LONGEST = SECOND * 20;
    /** Monsters to slay in most tests, more than the hunt of a test slays. */
    private static final int FOES = 20;
    /** Id of the iron sword. */
    private static final String IRON_SWORD = "iron_sword";
    /** Id of the battle axe. */
    private static final String BATTLE_AXE = "battle_axe";
    /** Id of the old bone. */
    private static final String BONE = "bone";
    /** Id of the draught that gives endurance back. */
    private static final String DRAUGHT = "stamina_draught";
    /** Cells of the backpack. */
    private static final int CELLS = Tuning.BACKPACK_COLUMNS * Tuning.BACKPACK_ROWS;

    /** Left side of a wall of the level with open ground at its left, in meters: the mountains of the east. */
    private static final double WALL = 78.0;
    /** A row of that open ground, in meters. */
    private static final double ROW = 26.5;

    /** The assets, which hold the level and the catalog. */
    private final Assets assets = LevelTest.load();
    /** The stage. */
    private Stage stage;
    /** Events seen since the last reset, a combination of the event flags. */
    private int seen;

    /**
     * Creates the test.
     */
    StageTest()
    {
        super();
    }

    /**
     * Starts a hunt of the rules, which is the pause before the hunt, with the monsters of the level.
     */
    @BeforeEach
    void start()
    {
        stage = new Stage(assets.getLevel(), assets.getWares().getCatalog(), SEED);
        stage.start(FOES);
        seen = 0;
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
     * Plays steps and collects their events.
     *
     * @param count The steps.
     */
    private void steps(int count)
    {
        for (int i = 0; i < count; i++)
        {
            stage.update(STEP);
            seen |= stage.takeEvents();
        }
    }

    /**
     * Plays steps until the events of the step show an event, or the longest wait.
     *
     * @param event The event.
     * @return {@code true} if the event was seen.
     */
    private boolean until(int event)
    {
        seen = 0;
        for (int i = 0; i < LONGEST && (seen & event) == 0; i++)
        {
            steps(1);
        }
        return (seen & event) != 0;
    }

    /**
     * Returns the position of the soldier.
     *
     * @return The position.
     */
    private Transformable soldier()
    {
        return stage.getRealm().getPosition(stage.getRealm().getSoldier());
    }

    /**
     * Returns the fighter of the soldier.
     *
     * @return The fighter.
     */
    private Fighter fighter()
    {
        return stage.getRealm().getFighter(stage.getRealm().getSoldier());
    }

    /**
     * Puts the soldier somewhere, still.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    private void put(double x, double y)
    {
        soldier().setPosition(x, y);
        soldier().setPreviousPosition(x, y);
    }

    /**
     * Removes the monsters of the level and ends the ready pause, so that the soldier stands alone in a hunt that has
     * begun.
     */
    private void arena()
    {
        final Query query = stage.getRealm().getMonsterQuery();
        steps(1);
        for (int i = 0; i < query.getCount(); i++)
        {
            stage.getRealm().remove(query.getId(i));
        }
        steps(1);
        for (int i = 0; i < SECOND * 2 && stage.getPhase() == Phase.READY; i++)
        {
            steps(1);
        }
        assertEquals(Phase.HUNTING, stage.getPhase());
        assertEquals(0, query.getCount());
        seen = 0;
    }

    /**
     * Adds a monster near the soldier and returns it once it exists.
     *
     * @param kind The kind.
     * @param dx The horizontal distance from the soldier, in meters.
     * @param dy The vertical distance from the soldier, in meters.
     * @return The id of the monster.
     */
    private long foe(Kind kind, double dx, double dy)
    {
        final Query query = stage.getRealm().getMonsterQuery();
        stage.getRealm().addMonster(kind, soldier().getX() + dx, soldier().getY() + dy, 1.0);
        steps(1);
        return query.getId(query.getCount() - 1);
    }

    /**
     * Wears an item in the place of the weapon, as the player does.
     *
     * @param id The id of the item.
     * @return The item worn.
     */
    private Item wear(String id)
    {
        final Item item = stage.getBag().create(id, 1);
        stage.getBag().store(item);
        stage.use(item);
        return item;
    }

    /**
     * Orders a swing at a place near the soldier, to be held.
     *
     * @param dx The horizontal distance of the place, in meters.
     * @param dy The vertical distance of the place, in meters.
     */
    private void swing(double dx, double dy)
    {
        stage.getOrders().aim(true, soldier().getX() + dx, soldier().getY() + dy);
    }

    /**
     * Counts the objects on the ground.
     *
     * @return The count.
     */
    private int loot()
    {
        return stage.getRealm().getLootQuery().getCount();
    }

    /**
     * Counts the monsters lying dead.
     *
     * @return The count.
     */
    private int dead()
    {
        final Query query = stage.getRealm().getMonsterQuery();
        int count = 0;
        for (int i = 0; i < query.getCount(); i++)
        {
            count += stage.getRealm().getMonster(query.getId(i)).getMind() == Mind.DEAD ? 1 : 0;
        }
        return count;
    }

    /**
     * Lays an item on the ground at the feet of the soldier and lets it flush.
     *
     * @param item The item.
     */
    private void lay(Item item)
    {
        stage.getRealm().addLoot(item, soldier().getX(), soldier().getY(), false);
        steps(2);
    }

    /**
     * A hunt starts at the start of the level with the monsters at their places; the soldier waits, deaf to the
     * orders, until the ready pause is over, then the hunt begins and its time runs.
     */
    @Test
    void testReady()
    {
        final Query monsters = stage.getRealm().getMonsterQuery();
        assertEquals(Phase.READY, stage.getPhase());
        assertEquals(Events.START, stage.takeEvents());
        assertEquals(0, stage.takeEvents());
        assertEquals(assets.getLevel().getStartX(), soldier().getX(), DELTA);
        assertEquals(assets.getLevel().getStartY(), soldier().getY(), DELTA);
        assertEquals(FOES, stage.getTarget());
        assertEquals(0, stage.getKills());
        assertFalse(stage.isOver());

        stage.getOrders().move(1.0, 0.0, true);
        steps((int) (Tuning.READY_TIME * SECOND) - 3);

        assertEquals(Phase.READY, stage.getPhase());
        assertEquals(assets.getLevel().getStartX(), soldier().getX(), DELTA);
        assertEquals(0.0, stage.getTime(), DELTA);
        assertEquals(Tuning.READY_TIME, stage.getPhaseTime(), STEP * 4.0);
        assertEquals(assets.getLevel().getMonsters().size(), monsters.getCount());

        steps(5);

        assertEquals(Phase.HUNTING, stage.getPhase());
        assertTrue(stage.getTime() > 0.0);
        assertTrue(stage.getPhaseTime() < Tuning.READY_TIME);
        steps(SECOND);
        assertTrue(soldier().getX() > assets.getLevel().getStartX() + Tuning.WALK_SPEED / 2.0);
    }

    /**
     * Walking moves the soldier at the walking speed, running at the running speed and spends endurance, a diagonal
     * is no faster, and the hunt time runs with the steps.
     */
    @Test
    void testWalk()
    {
        arena();
        final double x = soldier().getX();
        final double y = soldier().getY();
        final double time = stage.getTime();

        stage.getOrders().move(-1.0, 0.0, false);
        steps(SECOND);
        assertEquals(x - Tuning.WALK_SPEED, soldier().getX(), STEP * Tuning.WALK_SPEED);
        assertEquals(y, soldier().getY(), DELTA);
        assertEquals(Tuning.MAX_ENDURANCE, stage.getSoldier().getEndurance(), DELTA);
        assertEquals(1.0, stage.getTime() - time, STEP);

        final double before = soldier().getX();
        stage.getOrders().move(1.0, 0.0, true);
        steps(SECOND / 2);
        assertEquals(before + Tuning.RUN_SPEED / 2.0, soldier().getX(), STEP * Tuning.RUN_SPEED);
        assertTrue(stage.getSoldier().isRunning());
        assertEquals(Tuning.MAX_ENDURANCE - Tuning.RUN_COST / 2.0, stage.getSoldier().getEndurance(), DELTA);

        final double fromX = soldier().getX();
        final double fromY = soldier().getY();
        stage.getOrders().move(-1.0, 1.0, false);
        steps(SECOND / 2);
        assertEquals(Tuning.WALK_SPEED / 2.0,
                     Math.hypot(soldier().getX() - fromX, soldier().getY() - fromY),
                     STEP * Tuning.WALK_SPEED);
        assertTrue(soldier().getX() < fromX);
        assertTrue(soldier().getY() > fromY);
    }

    /**
     * A wall stops the soldier: it walks no farther than its box allows and slides along it.
     */
    @Test
    void testWalls()
    {
        arena();
        put(WALL - 2.5, ROW);
        stage.getOrders().move(1.0, 0.0, false);
        steps(SECOND * 2);

        final double wall = WALL;
        assertTrue(soldier().getX() < wall - Tuning.BODY_WIDTH / 2.0 + DELTA);
        assertTrue(soldier().getX() > wall - Tuning.BODY_WIDTH);
        final double stopped = soldier().getX();
        final double y = soldier().getY();

        stage.getOrders().move(1.0, -1.0, false);
        steps(SECOND / 2);

        assertEquals(stopped, soldier().getX(), DELTA);
        assertTrue(soldier().getY() < y);
        assertTrue(assets.getLevel().isFree((int) Math.floor(soldier().getX()), (int) Math.floor(soldier().getY())));
    }

    /**
     * A swing costs the effort of the weapon, wounds the monster in front of the soldier within reach for the damage
     * of the weapon, throws it back and sends it after the soldier.
     */
    @Test
    void testSwingWounds()
    {
        arena();
        final long skeleton = foe(Kind.SKELETON, 1.2, 0.0);
        swing(1.2, 0.0);

        assertTrue(until(Events.HIT));
        final double hit = stage.getRealm().getPosition(skeleton).getX();

        assertEquals(Events.SWING, seen & Events.SWING);
        assertEquals(Tuning.MAX_ENDURANCE - 10.0, stage.getSoldier().getEndurance(), 0.5);
        assertEquals(Kind.SKELETON.getHealth() - 12, stage.getRealm().getFighter(skeleton).getHealth());
        assertTrue(stage.getRealm().getFighter(skeleton).isStunned());
        assertEquals(Mind.CHASE, stage.getRealm().getMonster(skeleton).getMind());
        assertEquals(Pose.HURT, stage.getRealm().getFighter(skeleton).getPose());
        assertEquals(0, seen & Events.SLAIN);
        steps(SECOND / 4);
        assertTrue(stage.getRealm().getPosition(skeleton).getX() > hit + Tuning.KNOCK_SPEED * Tuning.STUN_TIME / 4.0);
        assertEquals(0, stage.getKills());
    }

    /**
     * A monster behind the soldier or out of reach is not wounded, and a swing in the air still costs endurance.
     */
    @Test
    void testSwingMisses()
    {
        arena();
        final long behind = foe(Kind.SKELETON, -1.2, 0.0);
        final long far = foe(Kind.SKELETON, 3.0, 0.0);
        swing(1.2, 0.0);

        assertTrue(until(Events.SWING));
        steps(SECOND / 5);

        assertEquals(Kind.SKELETON.getHealth(), stage.getRealm().getFighter(behind).getHealth());
        assertEquals(Kind.SKELETON.getHealth(), stage.getRealm().getFighter(far).getHealth());
        assertEquals(0, seen & Events.HIT);
        assertTrue(stage.getSoldier().getEndurance() < Tuning.MAX_ENDURANCE);
    }

    /**
     * A monster very close is struck whichever side it is on.
     */
    @Test
    void testSwingClose()
    {
        arena();
        final long near = foe(Kind.KNIGHT, -0.4, 0.0);
        swing(1.0, 0.0);

        assertTrue(until(Events.HIT));

        assertEquals(Kind.KNIGHT.getHealth() - 12, stage.getRealm().getFighter(near).getHealth());
    }

    /**
     * A monster slain raises the event, counts, leaves what it drops only once the delay is over, and its body, which
     * stands still, is removed after its time.
     */
    @Test
    void testSlain()
    {
        arena();
        wear(BATTLE_AXE);
        assertEquals(Events.EQUIP, stage.takeEvents());
        boolean dropped = false;
        long skeleton = 0L;
        for (int kill = 1; kill <= LONGEST / 10 && !dropped; kill++)
        {
            stage.getSoldier().refresh(Tuning.MAX_ENDURANCE);
            skeleton = foe(Kind.SKELETON, 1.2, 0.0);
            swing(1.2, 0.0);

            assertTrue(until(Events.SLAIN));
            stage.getOrders().aim(false, 0.0, 0.0);

            assertEquals(kill, stage.getKills());
            assertEquals(Mind.DEAD, stage.getRealm().getMonster(skeleton).getMind());
            assertTrue(stage.getRealm().getFighter(skeleton).isDead());
            assertEquals(0, loot());
            assertEquals(Phase.HUNTING, stage.getPhase());
            seen = 0;
            steps((int) (Tuning.DROP_DELAY * SECOND) - 4);
            assertEquals(0, loot());
            assertEquals(0, seen & Events.DROP);
            steps(8);
            dropped = loot() > 0;
            assertEquals(dropped, (seen & Events.DROP) != 0);
            assertTrue(loot() <= Drops.MOST);
        }
        assertTrue(dropped);
        final double x = stage.getRealm().getPosition(skeleton).getX();
        steps(SECOND);
        assertEquals(x, stage.getRealm().getPosition(skeleton).getX(), DELTA);
        assertEquals(stage.getKills(), dead());

        steps((int) (Tuning.CORPSE_TIME * SECOND));
        assertEquals(0, dead());
    }

    /**
     * Walking on an item stores it, tells so and raises the event of the item; gold has its own event; the notice goes
     * away after its time.
     */
    @Test
    void testPickup()
    {
        arena();
        final Item bone = stage.getBag().create(BONE, 1);
        stage.getRealm().addLoot(bone, soldier().getX(), soldier().getY(), false);

        steps(2);

        assertEquals(Events.PICKUP, seen);
        assertEquals(Stage.GAINED, stage.getNoticeKey());
        assertSame(bone.getDefinition(), stage.getNoticeItem());
        assertEquals(0, loot());
        assertSame(stage.getBag().getBackpack(), bone.getInventory());

        seen = 0;
        lay(stage.getBag().create("gold", 7));
        assertEquals(Events.GOLD, seen);
        assertEquals(7, stage.getBag().getGold());
        assertEquals(Stage.GAINED, stage.getNoticeKey());
        assertEquals("gold", stage.getNoticeItem().getId());

        steps((int) (SECOND * 1.7));
        assertEquals("", stage.getNoticeKey());
    }

    /**
     * An item farther than the pick radius stays on the ground until the soldier walks to it.
     */
    @Test
    void testPickupRadius()
    {
        arena();
        stage.getRealm()
             .addLoot(stage.getBag().create(BONE, 1), soldier().getX() + Tuning.PICK_RADIUS + 0.2, soldier().getY(),
                      false);
        steps(SECOND);
        assertEquals(1, loot());
        assertEquals(0, seen);

        stage.getOrders().move(1.0, 0.0, false);
        steps(SECOND / 4);

        assertEquals(Events.PICKUP, seen);
        assertEquals(0, loot());
    }

    /**
     * A full backpack refuses what the soldier walks on, with a notice and an event, and the item stays on the ground,
     * not picked again until the soldier walked away from it.
     */
    @Test
    void testPickupRefused()
    {
        arena();
        for (int i = 0; i < CELLS; i++)
        {
            assertEquals(0, stage.getBag().store(stage.getBag().create(BONE, 10)));
        }
        final Item bone = stage.getBag().create(BONE, 1);
        stage.getRealm().addLoot(bone, soldier().getX(), soldier().getY(), false);

        steps(2);

        assertEquals(Events.REFUSE, seen);
        assertEquals(Stage.NO_ROOM, stage.getNoticeKey());
        assertNull(stage.getNoticeItem());
        assertEquals(1, loot());
        assertFalse(bone.hasInventory());

        int refusals = 0;
        for (int i = 0; i < SECOND * 2; i++)
        {
            stage.update(STEP);
            refusals += (stage.takeEvents() & Events.REFUSE) == 0 ? 0 : 1;
        }
        assertEquals(0, refusals);

        stage.getOrders().move(1.0, 0.0, false);
        steps(SECOND / 2);
        stage.getOrders().move(-1.0, 0.0, false);
        seen = 0;
        steps(SECOND / 2);

        assertEquals(Events.REFUSE, seen);
        assertEquals(1, loot());
    }

    /**
     * A stack that only partly fits is stored for what fits, with the event of the item, and what is left stays on the
     * ground without a refusal.
     */
    @Test
    void testPickupPartial()
    {
        arena();
        for (int i = 0; i < CELLS - 1; i++)
        {
            stage.getBag().store(stage.getBag().create(BONE, 10));
        }
        stage.getBag().store(stage.getBag().create("gold", 990));
        final Item gold = stage.getBag().create("gold", 20);
        stage.getRealm().addLoot(gold, soldier().getX(), soldier().getY(), false);

        steps(2);

        assertEquals(Events.GOLD, seen);
        assertEquals(999, stage.getBag().getGold());
        assertEquals(11, gold.getCount());
        assertEquals(1, loot());
        assertEquals(Stage.GAINED, stage.getNoticeKey());
        assertEquals("gold", stage.getNoticeItem().getId());
    }

    /**
     * A flask heals, spends one of its stack and raises the event; it is refused at full health, and a flask of
     * endurance is refused when the soldier is rested.
     */
    @Test
    void testDrink()
    {
        arena();
        final Item flasks = stage.getBag().getBeltItem(0);

        stage.use(flasks);
        assertEquals(Events.REFUSE, stage.takeEvents());
        assertEquals(2, flasks.getCount());

        fighter().strike(60, 0.0, 0.0);
        stage.use(flasks);

        assertEquals(Events.DRINK, stage.takeEvents());
        assertEquals(Tuning.MAX_HEALTH - 60 + 40, fighter().getHealth());
        assertEquals(1, flasks.getCount());

        stage.use(flasks);
        assertEquals(Events.DRINK, stage.takeEvents());
        assertEquals(Tuning.MAX_HEALTH, fighter().getHealth());
        assertNull(stage.getBag().getBeltItem(0));
        stage.use(null);
        assertEquals(0, stage.takeEvents());
    }

    /**
     * A flask of endurance gives it back, never above the maximum, and is drunk only by a soldier out of breath.
     */
    @Test
    void testDrinkEndurance()
    {
        arena();
        final Item draught = stage.getBag().create(DRAUGHT, 2);
        stage.getBag().store(draught);
        stage.use(draught);
        assertEquals(Events.REFUSE, stage.takeEvents());
        assertEquals(2, draught.getCount());

        stage.getOrders().move(1.0, 0.0, true);
        steps(SECOND);
        stage.getOrders().move(0.0, 0.0, false);
        final double tired = stage.getSoldier().getEndurance();
        assertTrue(tired < Tuning.MAX_ENDURANCE - 10.0);
        assertEquals(Tuning.MAX_HEALTH, fighter().getHealth());

        stage.use(draught);

        assertEquals(Events.DRINK, stage.takeEvents());
        assertEquals(Tuning.MAX_ENDURANCE, stage.getSoldier().getEndurance(), DELTA);
        assertEquals(1, draught.getCount());
    }

    /**
     * Using a thing of the backpack wears it and sends the thing worn to the backpack, using a thing worn takes it
     * off, and a thing that finds no room is refused.
     */
    @Test
    void testWearAndTakeOff()
    {
        arena();
        final Item rusty = stage.getBag().getEquipment().getItem(Bag.WEAPON);
        final Item sword = stage.getBag().create(IRON_SWORD, 1);
        stage.getBag().store(sword);

        stage.use(sword);

        assertEquals(Events.EQUIP, stage.takeEvents());
        assertSame(sword, stage.getBag().getEquipment().getItem(Bag.WEAPON));
        assertSame(stage.getBag().getBackpack(), rusty.getInventory());
        assertEquals(18, stage.getBag().getDamage());

        stage.use(sword);

        assertEquals(Events.EQUIP, stage.takeEvents());
        assertNull(stage.getBag().getEquipment().getItem(Bag.WEAPON));
        assertEquals(Tuning.FIST_DAMAGE, stage.getBag().getDamage());
        assertEquals(Tuning.FIST_EFFORT, stage.getBag().getEffort());

        stage.use(sword);
        assertEquals(Events.EQUIP, stage.takeEvents());
        while (stage.getBag().getBackpack().add(stage.getBag().create(BONE, 10)) == 0)
        {
            assertTrue(stage.getBag().getBackpack().getItems().size() <= CELLS);
        }
        stage.use(sword);
        assertEquals(Events.REFUSE, stage.takeEvents());
        assertSame(sword, stage.getBag().getEquipment().getItem(Bag.WEAPON));
    }

    /**
     * Using a thing that is neither a flask nor a thing worn does nothing, and nothing is used once the hunt is over.
     */
    @Test
    void testUseNothing()
    {
        arena();
        final Item bone = stage.getBag().create(BONE, 1);
        stage.getBag().store(bone);

        stage.use(bone);
        assertEquals(0, stage.takeEvents());

        fighter().strike(Tuning.MAX_HEALTH, 0.0, 0.0);
        steps(1);
        assertTrue(stage.isOver());
        final Item flasks = stage.getBag().getBeltItem(0);
        stage.use(flasks);
        stage.use(stage.getBag().getEquipment().getItem(Bag.WEAPON));
        assertEquals(0, stage.takeEvents());
        assertEquals(2, flasks.getCount());
    }

    /**
     * A thing thrown lies at a meter from the soldier toward the place aimed at, is not picked up again, and is picked
     * up once the soldier walked away from it and came back.
     */
    @Test
    void testToss()
    {
        arena();
        final Item bone = stage.getBag().create(BONE, 1);
        final double x = soldier().getX();
        final double y = soldier().getY();

        stage.toss(bone, x, y + 5.0);
        steps(2);

        assertEquals(Events.DROP, seen);
        assertEquals(1, loot());
        final long id = stage.getRealm().getLootQuery().getId(0);
        assertEquals(x, stage.getRealm().getPosition(id).getX(), DELTA);
        assertEquals(y + Tuning.TOSS, stage.getRealm().getPosition(id).getY(), DELTA);
        steps(SECOND);
        assertEquals(1, loot());

        stage.getOrders().move(0.0, 1.0, false);
        steps(SECOND / 4);
        assertEquals(1, loot());
        stage.getOrders().move(0.0, -1.0, false);
        steps(SECOND / 2);
        assertEquals(1, loot());
        stage.getOrders().move(0.0, 1.0, false);
        steps(SECOND / 2);

        assertEquals(0, loot());
        assertNotEquals(0, seen & Events.PICKUP);
        assertSame(stage.getBag().getBackpack(), bone.getInventory());
    }

    /**
     * A thing thrown on the spot, or toward a wall, lies at the feet of the soldier and stays until the soldier walked
     * the leave radius away.
     */
    @Test
    void testTossAtFeet()
    {
        arena();
        put(WALL - 1.5, ROW);
        stage.getOrders().move(1.0, 0.0, false);
        steps(SECOND);
        stage.getOrders().move(0.0, 0.0, false);
        final double x = soldier().getX();
        final double y = soldier().getY();

        stage.toss(stage.getBag().create(BONE, 1), x, y);
        stage.toss(stage.getBag().create(BONE, 1), x + 5.0, y);
        steps(2);

        assertEquals(2, loot());
        for (int i = 0; i < 2; i++)
        {
            final long id = stage.getRealm().getLootQuery().getId(i);
            assertEquals(x, stage.getRealm().getPosition(id).getX(), DELTA);
            assertEquals(y, stage.getRealm().getPosition(id).getY(), DELTA);
        }
        steps(SECOND);
        assertEquals(2, loot());
        assertEquals(Events.DROP, seen);

        stage.getOrders().move(-1.0, 0.0, false);
        steps((int) (SECOND * (Tuning.LEAVE_RADIUS + 0.4) / Tuning.WALK_SPEED));
        stage.getOrders().move(1.0, 0.0, false);
        steps(SECOND);
        assertEquals(0, loot());
    }

    /**
     * The soldier that dies ends the hunt as fallen, with the event, and stands still after it while the world goes
     * on.
     */
    @Test
    void testFallen()
    {
        arena();
        fighter().strike(Tuning.MAX_HEALTH - 1, 0.0, 0.0);
        foe(Kind.BRUTE, 0.8, 0.0);

        assertTrue(until(Events.DEFEAT));

        assertEquals(Events.HURT, seen & Events.HURT);
        assertEquals(Phase.FALLEN, stage.getPhase());
        assertTrue(stage.isOver());
        assertTrue(fighter().isDead());
        assertEquals(Pose.DIE, fighter().getPose());
        final double time = stage.getTime();
        final double x = soldier().getX();
        stage.getOrders().move(1.0, 0.0, true);
        swing(1.0, 0.0);
        seen = 0;
        steps(SECOND * 2);
        assertEquals(0, seen & (Events.SWING | Events.HIT | Events.HURT | Events.DEFEAT));
        assertEquals(time, stage.getTime(), DELTA);
        assertEquals(x, soldier().getX(), Tuning.KNOCK_SPEED * Tuning.STUN_TIME);
        assertEquals(Phase.FALLEN, stage.getPhase());
        assertTrue(stage.getPhaseTime() > 1.9);
    }

    /**
     * Slaying the monsters asked for ends the hunt as cleansed, with the event; the monsters left crumble and leave
     * nothing.
     */
    @Test
    void testCleansed()
    {
        stage.start(1);
        steps(1);
        final Query monsters = stage.getRealm().getMonsterQuery();
        final int before = monsters.getCount();
        assertEquals(assets.getLevel().getMonsters().size(), before);
        steps(SECOND * 2);
        wear(BATTLE_AXE);
        stage.takeEvents();
        final long skeleton = foe(Kind.SKELETON, 1.2, 0.0);
        swing(1.2, 0.0);

        assertTrue(until(Events.VICTORY));

        assertEquals(Events.SLAIN, seen & Events.SLAIN);
        assertEquals(Phase.CLEANSED, stage.getPhase());
        assertTrue(stage.isOver());
        assertEquals(1, stage.getKills());
        assertEquals(Mind.DEAD, stage.getRealm().getMonster(skeleton).getMind());
        steps(1);
        assertEquals(monsters.getCount(), dead());
        for (int i = 0; i < monsters.getCount(); i++)
        {
            assertTrue(stage.getRealm().getFighter(monsters.getId(i)).isDead());
        }
        steps(SECOND);
        assertTrue(loot() <= Drops.MOST);
        stage.getOrders().move(1.0, 0.0, false);
        final double x = soldier().getX();
        steps(SECOND);
        assertEquals(x, soldier().getX(), DELTA);
        assertEquals(Phase.CLEANSED, stage.getPhase());
        assertEquals(0, seen & Events.DEFEAT);
    }

    /**
     * A new hunt gives back a rested soldier with its first things, a new world, no kills and the start event.
     */
    @Test
    void testRestart()
    {
        arena();
        final Realm realm = stage.getRealm();
        final Bag bag = stage.getBag();
        wear(IRON_SWORD);
        stage.getOrders().move(1.0, 0.0, true);
        steps(SECOND);
        fighter().strike(10, 0.0, 0.0);
        stage.takeEvents();

        stage.start(Tuning.FOES_STEP);
        steps(1);

        assertNotSame(realm, stage.getRealm());
        assertNotSame(bag, stage.getBag());
        assertEquals(Phase.READY, stage.getPhase());
        assertEquals(Events.START, seen & Events.START);
        assertEquals(Tuning.FOES_STEP, stage.getTarget());
        assertEquals(0, stage.getKills());
        assertEquals(0.0, stage.getTime(), DELTA);
        assertEquals(Tuning.MAX_ENDURANCE, stage.getSoldier().getEndurance(), DELTA);
        assertEquals(Tuning.MAX_HEALTH, fighter().getHealth());
        assertEquals(Bag.RUSTY_SWORD, stage.getBag().getEquipment().getItem(Bag.WEAPON).getDefinition().getId());
        assertEquals(2, stage.getBag().getBeltItem(0).getCount());
        assertEquals(assets.getLevel().getStartX(), soldier().getX(), DELTA);
        assertEquals("", stage.getNoticeKey());
        assertEquals(0, loot());
        for (int i = 0; i < Effects.COUNT; i++)
        {
            assertFalse(stage.getEffects().isActive(i));
        }
    }

    /**
     * Two hunts with the same seed and the same orders evolve identically, hunts with other seeds do not.
     */
    @Test
    void testDeterministic()
    {
        final Stage first = new Stage(assets.getLevel(), assets.getWares().getCatalog(), SEED);
        final Stage second = new Stage(assets.getLevel(), assets.getWares().getCatalog(), SEED);
        final Stage other = new Stage(assets.getLevel(), assets.getWares().getCatalog(), SEED + 1L);
        final Stage[] stages =
        {
            first, second, other
        };
        int events = 0;
        for (int i = 0; i < SECOND * 40; i++)
        {
            for (final Stage each : stages)
            {
                each.getOrders().move(i % 300 < 150 ? 1.0 : -1.0, i % 200 < 100 ? 1.0 : -1.0, i % 400 < 100);
                each.getOrders().aim(i % 90 < 30, 24.0 + i % 7, 18.0 + i % 5);
                each.update(STEP);
            }
            assertEquals(first.takeEvents(), second.takeEvents(), "Step " + i);
            events |= other.takeEvents();
        }

        assertEquals(positions(first), positions(second));
        assertEquals(first.getKills(), second.getKills());
        assertEquals(first.getBag().getGold(), second.getBag().getGold());
        assertEquals(first.getRealm().getLootQuery().getCount(), second.getRealm().getLootQuery().getCount());
        assertEquals(first.getPhase(), second.getPhase());
        assertNotEquals(positions(first), positions(other));
        assertNotEquals(0, events);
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
            count += stage.getShots().isActive(i) ? 1 : 0;
        }
        return count;
    }

    /**
     * A hunt can start in another level, such as one made by the generator: the soldier starts at its start, the
     * monsters are those of that level, and the hunts that follow go on in it.
     */
    @Test
    void testStartInLevel()
    {
        final Level wilds = assets.createWilds(SEED);
        assertNotSame(assets.getLevel(), wilds);

        stage.start(wilds, Tuning.FOES_STEP, Tuning.DEFAULT_LOOT);
        steps(1);

        assertSame(wilds, stage.getLevel());
        assertEquals(wilds.getStartX(), soldier().getX(), DELTA);
        assertEquals(wilds.getStartY(), soldier().getY(), DELTA);
        assertEquals(Phase.READY, stage.getPhase());
        assertEquals(Tuning.FOES_STEP, stage.getTarget());
        assertEquals(Math.min(wilds.getMonsters().size(), Tuning.MAX_MONSTERS),
                     stage.getRealm().getMonsterQuery().getCount());
        assertEquals(Events.START, seen & Events.START);

        stage.start(Tuning.FOES_STEP);
        assertSame(wilds, stage.getLevel());
    }

    /**
     * A bow without arrows tells it in a notice that goes after a while; one with arrows tells nothing and shoots.
     */
    @Test
    void testNoAmmoNotice()
    {
        arena();
        wear("short_bow");
        swing(1.0, 0.0);

        steps(1);

        assertEquals(Events.REFUSE, seen & Events.REFUSE);
        assertEquals(Stage.NO_AMMO, stage.getNoticeKey());
        assertSame(stage.getBag().getAmmo(), stage.getNoticeItem());
        assertEquals(0, flying());

        stage.getOrders().aim(false, 0.0, 0.0);
        steps(SECOND * 2);
        assertEquals("", stage.getNoticeKey());
    }

    /**
     * A shot of the bow adds an arrow in flight and takes one from the backpack, and the clock of the rules runs on
     * through the hunts.
     */
    @Test
    void testShotsAndClock()
    {
        assertEquals(0, flying());
        assertEquals(0.0, stage.getClock(), DELTA);
        arena();
        final double clock = stage.getClock();
        assertTrue(clock > 0.0);
        wear("short_bow");
        stage.getBag().store(stage.getBag().create(Bag.ARROW, 4));
        swing(1.0, 0.0);

        steps(SECOND / 4);
        stage.getOrders().aim(false, 0.0, 0.0);

        assertEquals(Events.SHOOT, seen & Events.SHOOT);
        assertEquals(1, flying());
        assertEquals(3, stage.getBag().getAmmoCount());
        assertEquals(clock + SECOND / 4 * STEP, stage.getClock(), DELTA);

        stage.start(Tuning.FOES_STEP);
        assertTrue(stage.getClock() >= clock);
        assertEquals(0, flying());
    }

    /**
     * Lists the position of the soldier and of each monster of a stage.
     *
     * @param tested The stage.
     * @return The positions, as text.
     */
    private static String positions(Stage tested)
    {
        final StringBuilder text = new StringBuilder();
        final Realm realm = tested.getRealm();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        text.append(soldier.getX()).append(',').append(soldier.getY());
        final Query query = realm.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final Transformable place = realm.getPosition(query.getId(i));
            text.append(';').append(place.getX()).append(',').append(place.getY());
        }
        return text.toString();
    }
}
