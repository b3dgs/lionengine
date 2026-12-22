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

import java.util.List;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The rules of a hunt: a soldier with a bag walks a hollow full of monsters and has to slay a number of them.
 *
 * <p>
 * A hunt starts {@link Phase#READY}, the monsters only wandering, becomes {@link Phase#HUNTING} after
 * {@value Tuning#READY_TIME} s, and ends {@link Phase#CLEANSED} once the monsters asked for are slain or
 * {@link Phase#FALLEN} when the soldier dies. The world still runs once the hunt is over, the soldier standing still.
 * The soldier picks up what lies within {@value Tuning#PICK_RADIUS} m of it, but an item it left itself only after
 * walking {@value Tuning#LEAVE_RADIUS} m away from it. What happens is told by {@link Events} flags, kept until
 * {@link #takeEvents()}.
 * </p>
 *
 * <p>
 * The same seed and the same orders give the same hunt: every draw comes from the random source of the world.
 * </p>
 *
 * <p>
 * A hunt takes place in the level drawn for the game or in one made by {@link Wilds}, and its loot is as plentiful as
 * the player chose (ADR-0188).
 * </p>
 *
 * @since 11.0.0
 */
public final class Stage
{
    /** Key of the notice of a full bag. */
    public static final String NO_ROOM = "notice.no_room";
    /** Key of the notice of an item picked up: its name is {@code {0}}. */
    public static final String GAINED = "notice.gained";
    /** Key of the notice of a weapon with nothing to shoot: the name of the ammunition is {@code {0}}. */
    public static final String NO_AMMO = "notice.no_ammo";
    /** Time a notice stays, in seconds. */
    private static final double NOTICE_TIME = 1.6;
    /** Shortest toss that has a direction, in meters. */
    private static final double NEAR = 0.01;

    /** The level of the hunt. */
    private Level level;
    /** Share of the loot, in percent. */
    private int share = Tuning.DEFAULT_LOOT;
    /** Time the rules ran, in seconds: the clock of what is animated on the ground. */
    private double clock;
    /** The catalog of the items. */
    private final ItemCatalog catalog;
    /** Seed of the first hunt. */
    private final long seed;
    /** The body of the soldier. */
    private final Soldier soldier = new Soldier();
    /** What the player asks. */
    private final Orders orders = new Orders();
    /** The effects. */
    private final Effects effects = new Effects();
    /** The objects of the hunt. */
    private Realm realm;
    /** The minds of the monsters. */
    private MonsterSystem minds;
    /** The bag of the soldier. */
    private Bag bag;
    /** The fight. */
    private Battle battle;
    /** Hunts started. */
    private int hunts;
    /** Phase of the hunt. */
    private Phase phase = Phase.READY;
    /** Time in the phase, in seconds. */
    private double phaseTime;
    /** Time hunted, in seconds. */
    private double time;
    /** Events not taken yet. */
    private int events;
    /** The key of the text of the last notice, empty for none. */
    private String noticeKey = "";
    /** The item the last notice names, {@code null} for none. */
    private ItemDefinition noticeItem;
    /** Time left of the notice, in seconds. */
    private double noticeTime;

    /**
     * Creates the rules and starts a first hunt.
     *
     * @param level The level.
     * @param catalog The catalog of the items.
     * @param seed The seed of the first hunt; each following hunt uses the next one.
     */
    public Stage(Level level, ItemCatalog catalog, long seed)
    {
        this.level = level;
        this.catalog = catalog;
        this.seed = seed;
        start(Tuning.DEFAULT_FOES);
    }

    /**
     * Starts a new hunt in the same level, with the same share of the loot: a rested soldier with its first things,
     * and the first monsters at their places.
     *
     * @param foes The monsters to slay.
     */
    public void start(int foes)
    {
        start(level, foes, share);
    }

    /**
     * Starts a new hunt in a level.
     *
     * @param hollow The level, which the caller keeps open as long as the hunt lasts.
     * @param foes The monsters to slay.
     * @param rate The share of the loot, in percent: {@code 100} keeps the odds of the tables of {@link Drops}.
     */
    public void start(Level hollow, int foes, int rate)
    {
        level = hollow;
        share = rate;
        realm = new Realm(level, seed + hunts);
        minds = new MonsterSystem(realm);
        realm.addSystem(minds, MonsterSystem.SLOT);
        bag = new Bag(catalog);
        battle = new Battle(level, realm, bag, effects, foes, rate);
        hunts++;
        soldier.reset();
        orders.clear();
        effects.clear();
        final List<Level.Place> places = level.getMonsters();
        for (int i = 0; i < places.size() && i < Tuning.MAX_MONSTERS; i++)
        {
            final Level.Place place = places.get(i);
            final double rest = Tuning.REST_MIN + realm.getRandom().nextDouble() * Tuning.REST_MAX;
            realm.addMonster(place.kind(), place.x(), place.y(), rest);
        }
        phase = Phase.READY;
        phaseTime = 0.0;
        time = 0.0;
        noticeKey = "";
        noticeItem = null;
        noticeTime = 0.0;
        events = Events.START;
    }

    /**
     * Advances the hunt by one step, and the shimmer of the water of its level with it.
     *
     * @param seconds The step, in seconds.
     */
    public void update(double seconds)
    {
        battle.getSplashes().clear();
        phaseTime += seconds;
        clock += seconds;
        level.update(seconds);
        noticeTime = Math.max(0.0, noticeTime - seconds);
        if (phase == Phase.READY && phaseTime >= Tuning.READY_TIME)
        {
            enter(Phase.HUNTING);
        }
        final boolean hunting = phase == Phase.HUNTING;
        minds.setHunting(hunting);
        if (hunting)
        {
            time += seconds;
            final int done = soldier.update(realm, bag.getArm(), orders, seconds);
            if ((done & Events.REFUSE) != 0)
            {
                tell(NO_AMMO, bag.getAmmo());
            }
            events |= done;
        }
        else
        {
            soldier.stand(realm, seconds);
        }
        realm.update(seconds);
        if (minds.takeAlarm())
        {
            events |= Events.GROWL;
        }
        if (hunting)
        {
            fight(seconds);
        }
        effects.update(seconds);
    }

    /**
     * Resolves the blows and what the soldier walks on, and ends the hunt when it is won or lost.
     *
     * @param seconds The step, in seconds.
     */
    private void fight(double seconds)
    {
        events |= battle.update(soldier, seconds);
        gather(seconds);
        if (realm.getFighter(realm.getSoldier()).isDead())
        {
            enter(Phase.FALLEN);
        }
        else if (battle.isCleansed())
        {
            enter(Phase.CLEANSED);
        }
    }

    /**
     * Enters a phase.
     *
     * @param next The phase.
     */
    private void enter(Phase next)
    {
        phase = next;
        phaseTime = 0.0;
    }

    /**
     * Picks up what the soldier walks on.
     *
     * @param seconds The step, in seconds.
     */
    private void gather(double seconds)
    {
        final Transformable position = realm.getPosition(realm.getSoldier());
        final Query query = realm.getLootQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Loot loot = realm.getLoot(id);
            final Transformable place = realm.getPosition(id);
            final double distance = Math.hypot(place.getX() - position.getX(), place.getY() - position.getY());
            loot.tick(seconds);
            if (loot.isLeft())
            {
                loot.setLeft(distance <= Tuning.LEAVE_RADIUS);
            }
            else if (distance <= Tuning.PICK_RADIUS)
            {
                pick(id, loot);
            }
        }
    }

    /**
     * Puts an item of the ground in the bag, as far as it has room.
     *
     * @param id The object on the ground.
     * @param loot Its trait.
     */
    private void pick(long id, Loot loot)
    {
        final Item item = loot.getItem();
        final boolean gold = Bag.GOLD.equals(item.getDefinition().getId());
        final int before = item.getCount();
        final int left = bag.store(item);
        if (left < before)
        {
            events |= gold ? Events.GOLD : Events.PICKUP;
            tell(GAINED, item.getDefinition());
        }
        if (left > 0)
        {
            loot.setLeft(true);
            if (left == before)
            {
                events |= Events.REFUSE;
                tell(NO_ROOM, null);
            }
        }
        else
        {
            realm.remove(id);
        }
    }

    /**
     * Shows a notice; the display writes it in the language of the player.
     *
     * @param key The key of the text of the notice.
     * @param item The item it names, {@code null} for none.
     */
    private void tell(String key, ItemDefinition item)
    {
        noticeKey = key;
        noticeItem = item;
        noticeTime = NOTICE_TIME;
    }

    /**
     * Uses an item of the bag: drinks a flask, wears a thing of the backpack, or takes off a thing worn.
     *
     * @param item The item, {@code null} for none.
     */
    public void use(Item item)
    {
        if (item != null && !isOver())
        {
            final String category = item.getDefinition().getCategory();
            if (Bag.POTION.equals(category))
            {
                drink(item);
            }
            else if (Bag.isWorn(category))
            {
                final boolean done = item.hasEquipment() ? bag.takeOff(item) : bag.wear(item);
                events |= done ? Events.EQUIP : Events.REFUSE;
            }
        }
    }

    /**
     * Drinks a flask if it does any good.
     *
     * @param item The flask.
     */
    private void drink(Item item)
    {
        final Fighter fighter = realm.getFighter(realm.getSoldier());
        final int heal = Bag.number(item, Bag.HEAL, 0);
        final int vigor = Bag.number(item, Bag.VIGOR, 0);
        final boolean hurt = heal > 0 && fighter.getHealth() < fighter.getMaxHealth();
        final boolean tired = vigor > 0 && soldier.getEndurance() < Tuning.MAX_ENDURANCE;
        if (hurt || tired)
        {
            fighter.heal(heal);
            soldier.refresh(vigor);
            Bag.spend(item);
            events |= Events.DRINK;
        }
        else
        {
            events |= Events.REFUSE;
        }
    }

    /**
     * Throws an item, already out of the bag, on the ground.
     *
     * @param item The item.
     * @param towardX The horizontal coordinate of the place thrown toward, in meters.
     * @param towardY The vertical coordinate of the place thrown toward, in meters.
     */
    public void toss(Item item, double towardX, double towardY)
    {
        final Transformable position = realm.getPosition(realm.getSoldier());
        final double dx = towardX - position.getX();
        final double dy = towardY - position.getY();
        final double length = Math.hypot(dx, dy);
        double x = position.getX();
        double y = position.getY();
        if (length > NEAR)
        {
            final double tossedX = x + dx / length * Tuning.TOSS;
            final double tossedY = y + dy / length * Tuning.TOSS;
            if (realm.getField().isFree((int) Math.floor(tossedX), (int) Math.floor(tossedY)))
            {
                x = tossedX;
                y = tossedY;
            }
        }
        realm.addLoot(item, x, y, true);
        events |= Events.DROP;
    }

    /**
     * Takes the events of the hunt.
     *
     * @return The {@link Events} flags raised since the last call.
     */
    public int takeEvents()
    {
        final int taken = events;
        events = 0;
        return taken;
    }

    /**
     * Returns what the player asks, to be set before each step.
     *
     * @return The orders.
     */
    public Orders getOrders()
    {
        return orders;
    }

    /**
     * Returns the phase of the hunt.
     *
     * @return The phase.
     */
    public Phase getPhase()
    {
        return phase;
    }

    /**
     * Returns the time spent in the phase.
     *
     * @return The time, in seconds.
     */
    public double getPhaseTime()
    {
        return phaseTime;
    }

    /**
     * Tells whether a fire is near enough to the soldier to be heard, as of the last step of the hunt.
     *
     * @return {@code true} within {@value Tuning#FIRE_HEARD} m of a fire.
     */
    public boolean isFireNear()
    {
        return battle.isFireNear();
    }

    /**
     * Tells whether the hunt is over.
     *
     * @return {@code true} once cleansed or fallen.
     */
    public boolean isOver()
    {
        return phase == Phase.CLEANSED || phase == Phase.FALLEN;
    }

    /**
     * Returns the time hunted.
     *
     * @return The time, in seconds.
     */
    public double getTime()
    {
        return time;
    }

    /**
     * Returns the monsters slain.
     *
     * @return The count.
     */
    public int getKills()
    {
        return battle.getKills();
    }

    /**
     * Returns the monsters to slay.
     *
     * @return The count.
     */
    public int getTarget()
    {
        return battle.getTarget();
    }

    /**
     * Returns the living monsters.
     *
     * @return The count, as of the last step.
     */
    public int getAlive()
    {
        return battle.getAlive();
    }

    /**
     * Returns the objects of the hunt.
     *
     * @return The objects; other ones after {@link #start(int)}.
     */
    public Realm getRealm()
    {
        return realm;
    }

    /**
     * Returns the level of the hunt.
     *
     * @return The level.
     */
    public Level getLevel()
    {
        return level;
    }

    /**
     * Returns the arrows and the bolts in flight.
     *
     * @return The pool.
     */
    public Shots getShots()
    {
        return battle.getShots();
    }

    /**
     * Returns the time the rules ran.
     *
     * @return The time, in seconds, hunts and waits together: it never goes back.
     */
    public double getClock()
    {
        return clock;
    }

    /**
     * Returns the bag of the soldier.
     *
     * @return The bag; another one after {@link #start(int)}.
     */
    public Bag getBag()
    {
        return bag;
    }

    /**
     * Returns the body of the soldier.
     *
     * @return The soldier.
     */
    public Soldier getSoldier()
    {
        return soldier;
    }

    /**
     * Returns the places struck in the last step.
     *
     * @return The splashes.
     */
    public Splashes getSplashes()
    {
        return battle.getSplashes();
    }

    /**
     * Returns the effects.
     *
     * @return The effects.
     */
    public Effects getEffects()
    {
        return effects;
    }

    /**
     * Returns the key of the text of the notice shown.
     *
     * @return {@link #GAINED}, {@link #NO_ROOM} or {@link #NO_AMMO}; empty for no notice.
     */
    public String getNoticeKey()
    {
        return noticeTime > 0.0 ? noticeKey : "";
    }

    /**
     * Returns the item the last notice names.
     *
     * @return The definition of the item, {@code null} for a notice that names none.
     */
    public ItemDefinition getNoticeItem()
    {
        return noticeItem;
    }
}
