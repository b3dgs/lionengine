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
 */
final class Battle
{
    /** Distance under which a monster is struck whatever the aim, in meters. */
    private static final double CLOSE = 0.6;
    /** Height of the middle of a body above its feet, in meters. */
    private static final double CHEST = 0.45;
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
    /** Monsters to slay. */
    private final int target;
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
    }

    /**
     * Resolves the blows of a step.
     *
     * @param soldier The soldier.
     * @param seconds The step, in seconds.
     * @return The events: {@link Events#HIT}, {@link Events#SLAIN}, {@link Events#HURT}, {@link Events#DROP},
     *         {@link Events#VICTORY}, {@link Events#DEFEAT}.
     */
    int update(Soldier soldier, double seconds)
    {
        events = 0;
        if (soldier.takeBlow())
        {
            swing(soldier);
        }
        suffer(seconds);
        if (!cleansed && kills >= target)
        {
            cleanse();
        }
        refill(seconds);
        return events;
    }

    /**
     * Strikes the monsters in front of the soldier.
     *
     * @param soldier The soldier.
     */
    private void swing(Soldier soldier)
    {
        final Transformable position = realm.getPosition(realm.getSoldier());
        final double aimX = soldier.getAimX();
        final double aimY = soldier.getAimY();
        effects.add(Effects.SLASH,
                    position.getX() + aimX * TRAIL,
                    position.getY() + aimY * TRAIL + CHEST,
                    Math.toDegrees(Math.atan2(aimY, aimX)));
        final Query query = realm.getMonsterQuery();
        final int damage = bag.getDamage();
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
            effects.add(monster.getKind().isBony() ? Effects.BONES : Effects.BLOOD,
                        place.getX(),
                        place.getY() + CHEST,
                        0.0);
            events |= Events.HIT;
            if (fighter.isDead())
            {
                monster.die(true);
                realm.bury(id);
                kills++;
                events |= Events.SLAIN;
            }
            else
            {
                monster.think(Mind.CHASE, 0.0);
            }
        }
    }

    /**
     * Takes the blows of the monsters, lets the fallen leave their loot and counts the living.
     *
     * @param seconds The step, in seconds.
     */
    private void suffer(double seconds)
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
                hurt(soldier, id, monster.getKind());
            }
            if (monster.fall(seconds))
            {
                leave(realm.getPosition(id), monster.getKind());
            }
        }
    }

    /**
     * Hurts the soldier.
     *
     * @param soldier The soldier.
     * @param id The monster that struck.
     * @param kind Its kind.
     */
    private void hurt(long soldier, long id, Kind kind)
    {
        final Fighter fighter = realm.getFighter(soldier);
        final Transformable position = realm.getPosition(soldier);
        final Transformable from = realm.getPosition(id);
        final double dx = position.getX() - from.getX();
        final double dy = position.getY() - from.getY();
        final double distance = Math.max(NEAR, Math.hypot(dx, dy));
        final double push = Tuning.KNOCK_SPEED / distance;
        final double kept = Tuning.ARMOR_HALF / (Tuning.ARMOR_HALF + bag.getArmor());
        final int damage = (int) Math.max(1L, Math.round(kind.getDamage() * kept));
        if (fighter.strike(damage, dx * push, dy * push))
        {
            fighter.protect(Tuning.SAFE_TIME);
            effects.add(Effects.BLOOD, position.getX(), position.getY() + CHEST, 0.0);
            events |= fighter.isDead() ? Events.HURT | Events.DEFEAT : Events.HURT;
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
        final RandomSource random = realm.getRandom();
        final int count = Drops.roll(kind, random, bag, drops);
        final int first = random.nextInt(TURN);
        for (int i = 0; i < count; i++)
        {
            final double angle = Math.toRadians(first + (double) i * TURN / count);
            double x = place.getX() + Math.cos(angle) * SCATTER;
            double y = place.getY() + Math.sin(angle) * SCATTER;
            if (!level.isFree((int) Math.floor(x), (int) Math.floor(y)))
            {
                x = place.getX();
                y = place.getY();
            }
            realm.addLoot(drops[i], x, y, false);
            drops[i] = null;
            events |= Events.DROP;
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
}
