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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The fight of a hunt: the blows of the soldier and of the monsters, what the fallen leave and the monsters that come
 * out of the lairs.
 *
 * <p>
 * A swing strikes every living monster within {@value Tuning#REACH} m of the soldier and in front of it (the cosine of
 * the angle to its aim at least {@value Tuning#ARC}, or closer than {@value #CLOSE} m), for the damage of the weapon
 * worn. A blow of a monster takes {@code damage x 12 / (12 + armor)} health, at least {@code 1}, and leaves the soldier
 * safe for {@value Tuning#SAFE_TIME} s. A monster slain leaves its loot {@value Tuning#DROP_DELAY} s later, around its
 * body. Every {@value Tuning#RESPAWN_TIME} s, while fewer monsters live than the hunt still asks for (and at most
 * {@value Tuning#MAX_MONSTERS}), one comes out of a lair farther than {@value Tuning#RESPAWN_DISTANCE} m from the
 * soldier: one in {@value Tuning#ELITE_ODDS} is the elite of its kind. Once as many monsters are slain as the hunt
 * asked for, the others crumble and the hollow is cleansed.
 * </p>
 *
 * <p>
 * Since ADR-0188: a bow or a crossbow spends one ammunition of the backpack and lets an arrow fly straight at
 * {@value Tuning#SHOT_SPEED} m/s for {@value Tuning#SHOT_RANGE} m at most; it stops in the first tall thing (a wall, a
 * cliff, a rock, a trunk), barrel or living monster it meets, and flies over the water and the low things; its way of
 * each step is a ray cast of the engine (ADR-0210), so it misses nothing however far it flies in a step. A swing
 * also strikes the barrel in front of the soldier: a broken barrel opens its cell and leaves its loot at once. A
 * soldier standing within {@value Tuning#FIRE_RADIUS} m of a fire loses {@value Tuning#BURN_DAMAGE} health every
 * {@value Tuning#BURN_PERIOD} s, whatever its armor and its time without damage. A troll struck keeps to its blow.
 * </p>
 *
 * <p>
 * A blow from the front of the raised shield of the soldier takes {@value Tuning#GUARD_KEEP} of what it would take
 * otherwise, at least {@code 1}; parried, it takes nothing, neither stops nor throws the soldier back, and strikes a
 * spark from the shield ({@link #damage(int, int, int)}, {@link Soldier#block(double, double)}).
 * </p>
 */
final class Battle
{
    /** Distance under which a monster is struck whatever the aim, in meters. */
    private static final double CLOSE = 0.6;
    /** Height of the middle of a body above its feet, in meters: where the pointer aims and an arrow flies. */
    static final double CHEST = 0.45;
    /** Distance of an arrow from the soldier when it leaves the weapon, in meters. */
    private static final double MUZZLE = 0.4;
    /** Distance of the trail of a swing from the soldier, in meters. */
    private static final double TRAIL = 0.8;
    /** Distance of the loot from the body that leaves it, in meters. */
    private static final double SCATTER = 0.55;
    /** Rest of a monster that comes out of a lair, in seconds. */
    private static final double LAIR_REST = 0.3;
    /** Shortest distance divided by. */
    private static final double NEAR = 0.001;
    /** Degrees of a turn. */
    private static final int TURN = 360;

    /** The level. */
    private final Level level;
    /** The objects. */
    private final Realm realm;
    /** The bag of the soldier. */
    private final Bag bag;
    /** The effects. */
    private final Effects effects;
    /** The places struck in the step. */
    private final Splashes splashes = new Splashes();
    /** Monsters to slay. */
    private final int target;
    /** The ground of the hunt. */
    private final Field field;
    /** The arrows and the bolts in flight. */
    private final Shots shots = new Shots();
    /** What the arrows meet on their way. */
    private final ShotPath path;
    /** What a monster leaves, reused. */
    private final Item[] drops = new Item[Drops.MOST];
    /** Monsters slain. */
    private int kills;
    /** Living monsters, counted at each step. */
    private int alive;
    /** Time left before the next monster comes out of a lair, in seconds. */
    private double respawn = Tuning.RESPAWN_TIME;
    /** {@code true} once the hollow is cleansed. */
    private boolean cleansed;
    /** Events of the step. */
    private int events;
    /** Share of the loot, in percent. */
    private int loot = Tuning.DEFAULT_LOOT;
    /** Time left before the soldier can burn again, in seconds. */
    private double scorch;
    /** Time left before the fire near the soldier is heard again, in seconds. */
    private double crackle;
    /** {@code true} while a fire is near enough to the soldier to be heard. */
    private boolean fireNear;

    /**
     * Creates the fight of a hunt.
     *
     * @param level The level.
     * @param realm The objects.
     * @param bag The bag of the soldier.
     * @param effects The effects.
     * @param target The monsters to slay.
     */
    Battle(Level level, Realm realm, Bag bag, Effects effects, int target)
    {
        this.level = level;
        this.realm = realm;
        this.bag = bag;
        this.effects = effects;
        this.target = target;
        field = realm.getField();
        path = new ShotPath(realm);
    }

    /**
     * Returns the places struck in the step, told to the drawing; the caller empties it at each step.
     *
     * @return The splashes.
     */
    Splashes getSplashes()
    {
        return splashes;
    }

    /**
     * Sets the share of the loot.
     *
     * @param rate The share, in percent: {@code 100} keeps the odds of the tables of {@link Drops}.
     */
    void setLoot(int rate)
    {
        loot = rate;
    }

    /**
     * Resolves the blows of a step.
     *
     * @param soldier The soldier.
     * @param seconds The step, in seconds.
     * @return The events: {@link Events#HIT}, {@link Events#SLAIN}, {@link Events#HURT}, {@link Events#PARRY},
     *         {@link Events#DROP},
     *         {@link Events#VICTORY}, {@link Events#DEFEAT}, {@link Events#SHOOT}, {@link Events#BREAK},
     *         {@link Events#BURN} and {@link Events#FIRE}.
     */
    int update(Soldier soldier, double seconds)
    {
        events = 0;
        if (soldier.takeBlow())
        {
            final Arm arm = bag.getArm();
            if (arm.isRanged())
            {
                shoot(soldier, arm);
            }
            else
            {
                swing(soldier, arm.getDamage());
            }
        }
        fly(seconds);
        suffer(soldier, seconds);
        burn(seconds);
        if (!cleansed && kills >= target)
        {
            cleanse();
        }
        refill(seconds);
        return events;
    }

    /**
     * Strikes the monsters and the barrel in front of the soldier.
     *
     * @param soldier The soldier.
     * @param damage The damage of the weapon worn.
     */
    private void swing(Soldier soldier, int damage)
    {
        final Transformable position = realm.getPosition(realm.getSoldier());
        final double aimX = soldier.getAimX();
        final double aimY = soldier.getAimY();
        effects.add(Effects.SLASH,
                    position.getX() + aimX * TRAIL,
                    position.getY() + aimY * TRAIL + CHEST,
                    Math.toDegrees(Math.atan2(aimY, aimX)));
        final Query query = realm.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable place = realm.getPosition(id);
            final double dx = place.getX() - position.getX();
            final double dy = place.getY() - position.getY();
            final double distance = Math.max(NEAR, Math.hypot(dx, dy));
            final boolean ahead = distance < CLOSE || (dx * aimX + dy * aimY) / distance >= Tuning.ARC;
            if (ahead && distance <= Tuning.REACH)
            {
                wound(id, damage, dx / distance, dy / distance);
            }
        }
        final int barrel = field.getBarrel(position.getX() + aimX * TRAIL,
                                           position.getY() + aimY * TRAIL,
                                           Tuning.BARREL_REACH);
        if (barrel >= 0)
        {
            smash(barrel, damage);
        }
    }

    /**
     * Lets an arrow or a bolt fly toward the aim of the soldier, if the backpack still holds one.
     *
     * @param soldier The soldier.
     * @param arm The weapon worn.
     */
    private void shoot(Soldier soldier, Arm arm)
    {
        final boolean bolt = bag.isBolt();
        if (bag.takeAmmo())
        {
            final Transformable position = realm.getPosition(realm.getSoldier());
            shots.add(position.getX() + soldier.getAimX() * MUZZLE,
                      position.getY() + soldier.getAimY() * MUZZLE,
                      soldier.getAimX(),
                      soldier.getAimY(),
                      arm.getDamage(),
                      bolt);
            events |= Events.SHOOT;
        }
    }

    /**
     * Moves the arrows in flight: each one flies its way of the step, cut short by the first thing it meets on it
     * ({@link ShotPath}), which it strikes.
     *
     * @param seconds The step, in seconds.
     */
    private void fly(double seconds)
    {
        for (int i = 0; i < Shots.COUNT; i++)
        {
            if (shots.isActive(i))
            {
                fly(i, Math.min(Tuning.SHOT_SPEED * seconds, shots.getRange(i)));
            }
        }
    }

    /**
     * Moves an arrow along its way, to the first thing it meets, and strikes it.
     *
     * @param index The arrow.
     * @param distance The length of its way, in meters.
     */
    private void fly(int index, double distance)
    {
        final double dx = shots.getDirectionX(index) * distance;
        final double dy = shots.getDirectionY(index) * distance;
        final int met = path.trace(shots.getX(index), shots.getY(index), dx, dy);
        shots.advance(index, distance * path.getFraction());
        if (met != ShotPath.NOTHING)
        {
            shots.stop(index);
        }
        if (met == ShotPath.BARREL)
        {
            smash(path.getBarrel(), shots.getDamage(index));
        }
        else if (met == ShotPath.MONSTER)
        {
            wound(path.getMonster(),
                  shots.getDamage(index),
                  shots.getDirectionX(index) * Tuning.SHOT_PUSH,
                  shots.getDirectionY(index) * Tuning.SHOT_PUSH);
        }
    }

    /**
     * Strikes a barrel: once broken, it leaves its loot around the place it stood at.
     *
     * @param barrel The barrel, as a prop of the ground.
     * @param damage The damage of the blow.
     */
    private void smash(int barrel, int damage)
    {
        final double x = field.getX(barrel);
        final double y = field.getY(barrel);
        if (field.strike(barrel, damage))
        {
            splashes.add(Splashes.WOOD, x, y);
            sound(Events.BREAK, x, y);
            scatter(x, y, Drops.rollBarrel(realm.getRandom(), bag, drops, loot));
        }
        else
        {
            sound(Events.HIT, x, y);
        }
    }

    /**
     * Tells what happened at a place, if it is heard from the soldier ({@link Events#isHeard(double, double)}).
     *
     * @param event The event.
     * @param x The horizontal coordinate of the place, in meters.
     * @param y The vertical coordinate of the place, in meters.
     */
    private void sound(int event, double x, double y)
    {
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        if (Events.isHeard(x - soldier.getX(), y - soldier.getY()))
        {
            events |= event;
        }
    }

    /**
     * Tells whether a fire is near enough to the soldier to be heard, as of the last step.
     *
     * @return {@code true} within {@value Tuning#FIRE_HEARD} m of a fire.
     */
    boolean isFireNear()
    {
        return fireNear;
    }

    /**
     * Burns the soldier while it stands in a fire, and lets the fire near it be heard.
     *
     * @param seconds The step, in seconds.
     */
    private void burn(double seconds)
    {
        final long id = realm.getSoldier();
        final Transformable position = realm.getPosition(id);
        scorch = Math.max(0.0, scorch - seconds);
        crackle = Math.max(0.0, crackle - seconds);
        fireNear = field.isFireNear(position.getX(), position.getY(), Tuning.FIRE_HEARD);
        if (crackle <= 0.0 && fireNear)
        {
            crackle = Tuning.FIRE_PERIOD;
            events |= Events.FIRE;
        }
        final boolean inside = scorch <= 0.0 && field.burns(position.getX(), position.getY());
        if (inside && realm.getFighter(id).scorch(Tuning.BURN_DAMAGE))
        {
            scorch = Tuning.BURN_PERIOD;
            effects.add(Effects.BURN, position.getX(), position.getY() + CHEST, 0.0);
            events |= realm.getFighter(id).isDead() ? Events.BURN | Events.DEFEAT : Events.BURN;
        }
    }

    /**
     * Wounds a monster.
     *
     * @param id The monster.
     * @param damage The health taken.
     * @param pushX The horizontal part of the direction of the blow, of length one.
     * @param pushY The vertical part of the direction of the blow, of length one.
     */
    private void wound(long id, int damage, double pushX, double pushY)
    {
        final Fighter fighter = realm.getFighter(id);
        final Monster monster = realm.getMonster(id);
        if (fighter.strike(damage, pushX * Tuning.KNOCK_SPEED, pushY * Tuning.KNOCK_SPEED))
        {
            final Transformable place = realm.getPosition(id);
            splashes.add(monster.getKind().isBony() ? Splashes.BONES : Splashes.BLOOD,
                         place.getX(),
                         place.getY() + CHEST);
            sound(Events.HIT, place.getX(), place.getY());
            if (fighter.isDead())
            {
                monster.die(true);
                realm.bury(id);
                kills = Math.min(target, kills + 1);
                sound(Events.SLAIN, place.getX(), place.getY());
            }
            else if (!monster.getKind().isHeavy() || monster.getMind() == Mind.REST
                     || monster.getMind() == Mind.WANDER)
            {
                monster.ask(Mind.CHASE);
            }
        }
    }

    /**
     * Returns the health a blow of a monster takes from the soldier.
     *
     * @param blow The damage of the blow.
     * @param armor The armor of the soldier.
     * @param block What its shield does to the blow: {@link Soldier#OPEN}, {@link Soldier#GUARDED} or
     *            {@link Soldier#PARRIED}.
     * @return The health taken: {@code blow x 12 / (12 + armor)}, times {@value Tuning#GUARD_KEEP} when guarded, at
     *         least {@code 1}; {@code 0} when parried.
     */
    static int damage(int blow, int armor, int block)
    {
        double kept = Tuning.ARMOR_HALF / (Tuning.ARMOR_HALF + armor);
        if (block == Soldier.GUARDED)
        {
            kept *= Tuning.GUARD_KEEP;
        }
        return block == Soldier.PARRIED ? 0 : (int) Math.max(1L, Math.round(blow * kept));
    }

    /**
     * Takes the blows of the monsters, lets the fallen leave their loot and counts the living.
     *
     * @param guard The soldier, with its shield.
     * @param seconds The step, in seconds.
     */
    private void suffer(Soldier guard, double seconds)
    {
        final long soldier = realm.getSoldier();
        final Query query = realm.getMonsterQuery();
        alive = 0;
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Monster monster = realm.getMonster(id);
            if (monster.getMind() != Mind.DEAD)
            {
                alive++;
            }
            if (monster.takeBlow())
            {
                hurt(guard, soldier, id, monster.getKind());
            }
            if (monster.fall(seconds))
            {
                leave(realm.getPosition(id), monster.getKind());
            }
        }
    }

    /**
     * Hurts the soldier, unless its shield parries the blow.
     *
     * @param guard The soldier, with its shield.
     * @param soldier The soldier.
     * @param id The monster that struck.
     * @param kind Its kind.
     */
    private void hurt(Soldier guard, long soldier, long id, Kind kind)
    {
        final Fighter fighter = realm.getFighter(soldier);
        final Transformable position = realm.getPosition(soldier);
        final Transformable from = realm.getPosition(id);
        final double dx = position.getX() - from.getX();
        final double dy = position.getY() - from.getY();
        final double distance = Math.max(NEAR, Math.hypot(dx, dy));
        final double push = Tuning.KNOCK_SPEED / distance;
        final int block = guard.block(-dx, -dy);
        final int damage = damage(kind.getDamage(), bag.getArmor(), block);
        if (block == Soldier.PARRIED)
        {
            parry(fighter, position, -dx / distance, -dy / distance);
        }
        else if (fighter.strike(damage, dx * push, dy * push))
        {
            fighter.protect(Tuning.SAFE_TIME);
            splashes.add(Splashes.BLOOD, position.getX(), position.getY() + CHEST);
            events |= fighter.isDead() ? Events.HURT | Events.DEFEAT : Events.HURT;
        }
    }

    /**
     * Shows a parry: a spark on the shield, toward the monster that struck.
     *
     * @param fighter The body of the soldier.
     * @param position The position of the soldier.
     * @param toX The horizontal part of the way to the monster, of length one.
     * @param toY The vertical part of the way to the monster, of length one.
     */
    private void parry(Fighter fighter, Transformable position, double toX, double toY)
    {
        if (!fighter.isDead() && !fighter.isSafe())
        {
            effects.add(Effects.SLASH,
                        position.getX() + toX * MUZZLE,
                        position.getY() + toY * MUZZLE + CHEST,
                        Math.toDegrees(Math.atan2(toY, toX)));
            events |= Events.PARRY;
        }
    }

    /**
     * Leaves the loot of a fallen monster around its body.
     *
     * @param place The place of the body.
     * @param kind The kind of the monster.
     */
    private void leave(Transformable place, Kind kind)
    {
        scatter(place.getX(), place.getY(), Drops.roll(kind, realm.getRandom(), bag, drops, loot));
    }

    /**
     * Lays the items drawn around a place, each in a cell a walker can enter.
     *
     * @param centerX The horizontal coordinate of the place, in meters.
     * @param centerY The vertical coordinate of the place, in meters.
     * @param count The count of items drawn.
     */
    private void scatter(double centerX, double centerY, int count)
    {
        final int first = realm.getRandom().nextInt(TURN);
        for (int i = 0; i < count; i++)
        {
            final double angle = Math.toRadians(first + (double) i * TURN / count);
            double x = centerX + Math.cos(angle) * SCATTER;
            double y = centerY + Math.sin(angle) * SCATTER;
            if (!field.isFree((int) Math.floor(x), (int) Math.floor(y)))
            {
                x = centerX;
                y = centerY;
            }
            realm.addLoot(drops[i], x, y, false);
            drops[i] = null;
            sound(Events.DROP, centerX, centerY);
        }
    }

    /**
     * Crumbles the monsters left once the hunt is over.
     */
    private void cleanse()
    {
        final Query query = realm.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Monster monster = realm.getMonster(id);
            if (monster.getMind() != Mind.DEAD)
            {
                realm.getFighter(id).slay();
                monster.die(false);
                realm.bury(id);
            }
        }
        cleansed = true;
        events |= Events.VICTORY;
    }

    /**
     * Lets a monster out of a lair when too few are left; a level without a lair lets none out.
     *
     * @param seconds The step, in seconds.
     */
    private void refill(double seconds)
    {
        respawn -= seconds;
        final List<Level.Place> lairs = level.getLairs();
        final boolean wanted = alive < Math.min(Tuning.MAX_MONSTERS, target - kills) && !lairs.isEmpty();
        if (wanted && respawn <= 0.0)
        {
            respawn = Tuning.RESPAWN_TIME;
            final Transformable position = realm.getPosition(realm.getSoldier());
            final RandomSource random = realm.getRandom();
            final int first = random.nextInt(lairs.size());
            final boolean elite = random.nextInt(Tuning.ELITE_ODDS) == 0;
            Level.Place chosen = null;
            for (int i = 0; i < lairs.size() && chosen == null; i++)
            {
                final Level.Place lair = lairs.get((first + i) % lairs.size());
                if (Math.hypot(lair.x() - position.getX(), lair.y() - position.getY()) > Tuning.RESPAWN_DISTANCE)
                {
                    chosen = lair;
                }
            }
            if (chosen != null)
            {
                realm.addMonster(elite ? chosen.kind().getElite() : chosen.kind(), chosen.x(), chosen.y(), LAIR_REST);
            }
        }
    }

    /**
     * Returns the monsters slain.
     *
     * @return The count.
     */
    int getKills()
    {
        return kills;
    }

    /**
     * Returns the monsters to slay.
     *
     * @return The count.
     */
    int getTarget()
    {
        return target;
    }

    /**
     * Returns the living monsters.
     *
     * @return The count, as of the last step.
     */
    int getAlive()
    {
        return alive;
    }

    /**
     * Tells whether the hollow is cleansed.
     *
     * @return {@code true} once as many monsters were slain as the hunt asked for.
     */
    boolean isCleansed()
    {
        return cleansed;
    }

    /**
     * Returns the arrows and the bolts in flight.
     *
     * @return The pool.
     */
    Shots getShots()
    {
        return shots;
    }
}
