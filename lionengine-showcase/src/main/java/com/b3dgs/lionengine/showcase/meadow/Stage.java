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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.ContactSide;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MoverSide;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The rules of a game: one level, played life after life, from the start to the den.
 *
 * <p>
 * Each update step runs the world of the {@link Actors} once, then the rules read what happened: a fox falling onto a
 * monster stomps it and bounces, higher while the jump key is held, and a chain of stomps before landing doubles the
 * points; any other contact with a monster hurts the fox, knocks it back and makes it safe for a while; a coin touched
 * is taken; a bonus block hit from below gives its coin or its heart, a brick only bumps; the den clears the level.
 * A fox running fast enough round a loop goes round upside down and runs on, a slower one falls off its wall or slides
 * back; a stomp, a hit or a lost life throws it off the loop (ADR-0312).
 * The fox loses a life when its health is gone or when it falls into a pit: the level starts again from the beginning,
 * with full health, the score and the coins kept; with no life left the game is over. The time counts while the fox
 * runs. The events of a step tell the scene what to play and show.
 * </p>
 *
 * @since 11.0.0
 */
public final class Stage
{
    /** Event: the fox jumped. */
    public static final int EVENT_JUMP = 1;
    /** Event: a coin was taken. */
    public static final int EVENT_COIN = 1 << 1;
    /** Event: a monster was stomped. */
    public static final int EVENT_STOMP = 1 << 2;
    /** Event: the fox was hurt. */
    public static final int EVENT_HURT = 1 << 3;
    /** Event: a block was hit from below. */
    public static final int EVENT_BUMP = 1 << 4;
    /** Event: a heart was taken. */
    public static final int EVENT_HEART = 1 << 5;
    /** Event: an extra life. */
    public static final int EVENT_LIFE = 1 << 6;
    /** Event: the fox lost a life. */
    public static final int EVENT_DIE = 1 << 7;
    /** Event: the level is cleared. */
    public static final int EVENT_CLEAR = 1 << 8;
    /** Event: the game is over. */
    public static final int EVENT_OVER = 1 << 9;
    /** Event: something entered the water. */
    public static final int EVENT_SPLASH = 1 << 11;

    /** Slot of the rules of the contacts, after the collision (4000) and before the lifetime (5000). */
    private static final int CONTACT_SLOT = 4500;
    /** Center of a tile, from its corner, in meters. */
    private static final double CENTER = 0.5;
    /** Most coins kept by step for the sparkles: more than the fox can touch at once and a block. */
    private static final int MOST_TAKEN = 8;

    /** The level. */
    private final Level level;
    /** The map of the level, its tiles changed by the blocks hit. */
    private final TileMap map;
    /** The coins left, by tile {@code y * width + x}. */
    private final boolean[] coinGrid;
    /** The effects. */
    private final Effects effects = new Effects();
    /** Height of the surface of the water at rest, in meters from the bottom of the level. */
    private double waterHeight = Tuning.WATER_HEIGHT;
    /** Horizontal center of each coin taken in the last step, in meters. */
    private final double[] takenX = new double[MOST_TAKEN];
    /** Vertical center of each coin taken in the last step, in meters. */
    private final double[] takenY = new double[MOST_TAKEN];
    /** Coins taken in the last step. */
    private int taken;
    /** The objects of the current life. */
    private Actors actors;
    /** State. */
    private StageState state = StageState.READY;
    /** Time left of the state, in seconds. */
    private double clock;
    /** Health at the start of a life. */
    private int maxHealth = Tuning.DEFAULT_HEALTH;
    /** Health. */
    private int health;
    /** Lives left, the current one included. */
    private int lives;
    /** Score. */
    private int score;
    /** Coins taken. */
    private int coins;
    /** Time played, in seconds. */
    private double time;
    /** Events of the last step. */
    private int events;
    /** Vertical velocity of the fox at the end of the previous step. */
    private double fall;
    /** Tile of the block bumping, negative if none. */
    private int bumpTile = -1;
    /** Tile the bumping block becomes. */
    private int bumpNext;
    /** Time left of the bump, in seconds. */
    private double bumpTime;

    /**
     * Creates the stage of a level.
     *
     * @param level The level, with its map.
     */
    public Stage(Level level)
    {
        this.level = level;
        map = level.getMap();
        coinGrid = new boolean[level.getWidth() * level.getHeight()];
    }

    /**
     * Sets the height of the surface of the water at rest, where the splash starts: derived from the {@code line} of
     * the water file, so that it follows a surface moved in the editor. Drawn and heard only.
     *
     * @param height The height, in meters from the bottom of the level.
     */
    public void setWaterHeight(double height)
    {
        waterHeight = height;
    }

    /**
     * Returns the height of the surface of the water at rest.
     *
     * @return The height, in meters from the bottom of the level.
     */
    public double getWaterHeight()
    {
        return waterHeight;
    }

    /**
     * Starts a new game.
     *
     * @param startLives The lives.
     * @param startHealth The health of each life.
     */
    public void start(int startLives, int startHealth)
    {
        lives = startLives;
        maxHealth = startHealth;
        score = 0;
        coins = 0;
        time = 0.0;
        restart();
    }

    /**
     * Starts the level again from the beginning, with full health.
     */
    private void restart()
    {
        level.restore();
        final int width = level.getWidth();
        for (int tile = 0; tile < coinGrid.length; tile++)
        {
            coinGrid[tile] = level.hasCoin(tile % width, tile / width);
        }
        actors = new Actors(map, level.getStart().x(), level.getStart().y());
        actors.addSystem(new HeroSystem(actors, width), HeroSystem.SLOT);
        actors.addSystem(new MonsterSystem(actors, level), MonsterSystem.SLOT);
        actors.addSystem(new PropSystem(actors), PropSystem.SLOT);
        actors.addSystem(stepSeconds -> resolve(), CONTACT_SLOT);
        actors.getCollision().addTileContactListener(this::onTileContact);
        final Physics physics = actors.getPhysics();
        physics.setLevelIds(level.build(actors.getWorld(),
                                        physics.getRegistry(),
                                        LevelKinds.create(actors::addMonster)));
        for (final Level.Placement place : level.getPlacements())
        {
            actors.addProp(place);
        }
        for (final Level.Loop loop : level.getLoops())
        {
            actors.addLoop(loop);
        }
        actors.addGoal(level.getDen().getCenterX(), level.getDen().y());
        actors.getWorld().flush();
        health = maxHealth;
        bumpTile = -1;
        fall = 0.0;
        effects.clear();
        state = StageState.READY;
        clock = Tuning.READY_TIME;
    }

    /**
     * Plays one step.
     *
     * @param move The direction asked: {@code -1} left, {@code 1} right, {@code 0} none.
     * @param jump {@code true} while the jump key is held.
     * @param seconds The time of the step, in seconds.
     */
    public void update(int move, boolean jump, double seconds)
    {
        events = 0;
        taken = 0;
        effects.update(seconds);
        updateBump(seconds);
        clock = Math.max(0.0, clock - seconds);
        switch (state)
        {
            case READY -> state = clock > 0.0 ? StageState.READY : StageState.PLAYING;
            case PLAYING -> play(move, jump, seconds);
            case DYING -> die(seconds);
            default -> actors.getWorld().update(seconds);
        }
        splash();
    }

    /**
     * Starts the splash of the fox and of each monster whose feet crossed the surface of the water downward during the
     * step. Drawn and heard only: no rule reads the water (ADR-0303), which is the line at rest, whatever the tide.
     */
    private void splash()
    {
        final long hero = actors.getHero();
        splash(actors.getTransformables().get(hero));
        final Query query = actors.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            splash(actors.getTransformables().get(query.getId(i)));
        }
    }

    /**
     * Starts the splash of an object whose feet crossed the surface of the water downward during the step.
     *
     * @param object The object.
     */
    private void splash(Transformable object)
    {
        final double half = object.getHeight() / 2.0;
        if (object.getPreviousY() - half >= waterHeight && object.getY() - half < waterHeight)
        {
            effects.add(Effects.SPLASH, object.getX(), waterHeight, 0);
            events |= EVENT_SPLASH;
        }
    }

    /**
     * Plays a step of the running fox.
     *
     * @param move The direction asked.
     * @param jump {@code true} while the jump key is held.
     * @param seconds The time of the step.
     */
    private void play(int move, boolean jump, double seconds)
    {
        final long id = actors.getHero();
        actors.getHeroes().get(id).setIntent(move, jump);
        actors.getWorld().update(seconds);
        time += seconds;
        if (state == StageState.PLAYING)
        {
            final Movable movable = actors.getMovables().get(id);
            final boolean bounced = (events & (EVENT_STOMP | EVENT_HURT)) != 0 || actors.getRider().isRiding();
            if (fall <= 0.0 && movable.getVelocityY() > 0.0 && !bounced)
            {
                events |= EVENT_JUMP;
            }
            fall = movable.getVelocityY();
            takeCoins();
            if (actors.getTransformables().get(id).getY() < Tuning.PIT_DEPTH)
            {
                loseLife(false);
            }
        }
    }

    /**
     * Plays a step of the fox leaving the screen, then starts the next life or ends the game.
     *
     * @param seconds The time of the step.
     */
    private void die(double seconds)
    {
        actors.getWorld().update(seconds);
        if (clock <= 0.0)
        {
            if (lives > 0)
            {
                restart();
            }
            else
            {
                state = StageState.OVER;
                events |= EVENT_OVER;
            }
        }
    }

    /**
     * Applies the contacts of the fox found by the collision of this step.
     */
    private void resolve()
    {
        final long hero = actors.getHero();
        final CollisionSystem collision = actors.getCollision();
        for (int pair = 0; pair < collision.getPairCount() && state == StageState.PLAYING; pair++)
        {
            final long a = collision.getObjectA(pair);
            final long b = collision.getObjectB(pair);
            if (a == hero || b == hero)
            {
                touch(a == hero ? b : a);
            }
        }
    }

    /**
     * Applies the contact of the fox with an object.
     *
     * @param other The object.
     */
    private void touch(long other)
    {
        if (actors.getMonsters().has(other))
        {
            if (!actors.getMonsters().get(other).isDefeated())
            {
                meet(other);
            }
        }
        else if (actors.getItems().get(other).isGoal())
        {
            state = StageState.CLEARED;
            clock = Tuning.GOAL_TIME;
            score += Tuning.GOAL_POINTS + health * Tuning.HEALTH_POINTS;
            events |= EVENT_CLEAR;
            actors.getHeroes().get(actors.getHero()).setIntent(0, false);
            final Movable movable = actors.getMovables().get(actors.getHero());
            movable.setVelocity(0.0, movable.getVelocityY());
        }
        else
        {
            health = Math.min(maxHealth, health + 1);
            score += Tuning.HEART_POINTS;
            events |= EVENT_HEART;
            actors.getWorld().remove(other);
        }
    }

    /**
     * Applies the contact of the fox with a monster: a stomp when the fox falls onto it, else a hit.
     *
     * @param monster The monster.
     */
    private void meet(long monster)
    {
        final long id = actors.getHero();
        final Transformable fox = actors.getTransformables().get(id);
        final Transformable other = actors.getTransformables().get(monster);
        final ContactSide side = ContactSide.of(fox,
                                                actors.getCollidables().get(id),
                                                other,
                                                actors.getCollidables().get(monster),
                                                Tuning.STOMP_MARGIN);
        final boolean falling = fox.getY() < fox.getPreviousY();
        if (falling && side == ContactSide.ABOVE)
        {
            stomp(monster, other);
        }
        else if (actors.getHeroes().get(id).getSafe() <= 0.0)
        {
            hurt(fox, other);
        }
    }

    /**
     * Stomps a monster: it is defeated, the fox bounces and scores.
     *
     * @param monster The monster.
     * @param position Its position.
     */
    private void stomp(long monster, Transformable position)
    {
        final Hero hero = actors.getHeroes().get(actors.getHero());
        final Movable fox = actors.getMovables().get(actors.getHero());
        actors.getRider().leave();
        fox.setVelocity(fox.getVelocityX(), hero.isJump() ? Tuning.STOMP_HIGH_BOUNCE : Tuning.STOMP_BOUNCE);
        final int points = Math.min(Tuning.MAX_STOMP_POINTS, Tuning.STOMP_POINTS << Math.min(hero.getChain(), 3));
        hero.setChain(hero.getChain() + 1);
        score += points;
        events |= EVENT_STOMP;
        final double top = position.getY() + position.getHeight() / 2.0;
        effects.add(Effects.MARK, position.getX(), top, 0);
        effects.add(Effects.POINTS, position.getX(), top, points);
        defeat(monster);
    }

    /**
     * Defeats a monster: a walker stays flat for a moment, a flyer falls out of the screen; neither meets the fox
     * again.
     *
     * @param monster The monster.
     */
    private void defeat(long monster)
    {
        final Monster trait = actors.getMonsters().get(monster);
        trait.defeat();
        final Collidable collidable = actors.getCollidables().get(monster);
        collidable.setMask(0);
        final Movable movable = actors.getMovables().get(monster);
        if (trait.getKind().isWalker())
        {
            movable.setVelocity(0.0, movable.getVelocityY());
            actors.expire(monster, Tuning.SQUASH_TIME);
        }
        else
        {
            collidable.setTrigger(true);
            movable.setVelocity(0.0, Tuning.FALL_LIFT);
            actors.addGravity(monster);
            actors.expire(monster, Tuning.FALL_TIME);
        }
    }

    /**
     * Hurts the fox: it loses a health, is knocked back away from the monster and is safe for a while; without health,
     * it loses a life.
     *
     * @param fox The position of the fox.
     * @param monster The position of the monster.
     */
    private void hurt(Transformable fox, Transformable monster)
    {
        health--;
        events |= EVENT_HURT;
        actors.getRider().leave();
        effects.add(Effects.MARK, (fox.getX() + monster.getX()) / 2.0, (fox.getY() + monster.getY()) / 2.0, 0);
        if (health <= 0)
        {
            loseLife(true);
        }
        else
        {
            final double away = fox.getX() < monster.getX() ? -1.0 : 1.0;
            actors.getMovables().get(actors.getHero()).setVelocity(away * Tuning.KNOCK_SPEED, Tuning.KNOCK_LIFT);
            actors.getHeroes().get(actors.getHero()).hit(Tuning.KNOCK_TIME, Tuning.SAFE_TIME);
        }
    }

    /**
     * Loses a life: the fox stops meeting anything and leaves the screen, thrown up when hit, falling from a pit.
     *
     * @param thrown {@code true} to throw the fox up.
     */
    private void loseLife(boolean thrown)
    {
        final long id = actors.getHero();
        health = 0;
        lives--;
        state = StageState.DYING;
        clock = Tuning.DEATH_TIME;
        events |= EVENT_DIE;
        actors.getRider().leave();
        final Collidable collidable = actors.getCollidables().get(id);
        collidable.setTrigger(true);
        collidable.setMask(0);
        actors.getHeroes().get(id).hit(Tuning.DEATH_TIME, Tuning.DEATH_TIME);
        actors.getMovables().get(id).setVelocity(0.0, thrown ? Tuning.DEATH_LIFT : 0.0);
    }

    /**
     * Takes the coins the fox touches.
     */
    private void takeCoins()
    {
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        final int left = (int) Math.floor(fox.getX() - fox.getWidth() / 2.0);
        final int right = (int) Math.floor(fox.getX() + fox.getWidth() / 2.0);
        final int bottom = (int) Math.floor(fox.getY() - fox.getHeight() / 2.0);
        final int top = (int) Math.floor(fox.getY() + fox.getHeight() / 2.0);
        for (int y = Math.max(0, bottom); y <= Math.min(level.getHeight() - 1, top); y++)
        {
            for (int x = Math.max(0, left); x <= Math.min(level.getWidth() - 1, right); x++)
            {
                final int tile = y * level.getWidth() + x;
                if (coinGrid[tile])
                {
                    coinGrid[tile] = false;
                    addCoin(x + CENTER, y + CENTER);
                }
            }
        }
    }

    /**
     * Counts a coin taken, and an extra life every {@value Tuning#COINS_PER_LIFE} coins, and keeps where it was for the
     * sparkles of the step.
     *
     * @param x The horizontal center of the coin, in meters.
     * @param y The vertical center of the coin, in meters.
     */
    private void addCoin(double x, double y)
    {
        if (taken < MOST_TAKEN)
        {
            takenX[taken] = x;
            takenY[taken] = y;
            taken++;
        }
        coins++;
        score += Tuning.COIN_POINTS;
        events |= EVENT_COIN;
        if (coins % Tuning.COINS_PER_LIFE == 0 && lives < Tuning.MAX_LIVES)
        {
            lives++;
            events |= EVENT_LIFE;
        }
    }

    /**
     * Receives the tile contacts of the collision: the cell the head of the fox hits from below is bumped (ADR-0136).
     *
     * @param object The object stopped.
     * @param side The side of the object.
     * @param shape The cell that stopped it.
     */
    private void onTileContact(long object, MoverSide side, Box shape)
    {
        if (object == actors.getHero() && side == MoverSide.CEILING && state == StageState.PLAYING)
        {
            bump((int) Math.floor(shape.getX()), (int) Math.floor(shape.getY()));
        }
    }

    /**
     * Hits a block from below: a bonus block gives its coin or its heart and is used, a brick bumps.
     *
     * @param x The column of the cell hit.
     * @param y The row of the cell hit.
     */
    private void bump(int x, int y)
    {
        if (isBlock(x, y) && bumpTile < 0)
        {
            final int tile = map.get(x, y);
            bumpTile = y * level.getWidth() + x;
            bumpNext = tile == Tiles.BONUS ? Tiles.USED : tile;
            bumpTime = Tuning.BUMP_TIME;
            map.set(x, y, Tiles.HIDDEN);
            events |= EVENT_BUMP;
            if (tile == Tiles.BONUS)
            {
                give(x, y);
            }
        }
    }

    /**
     * Tells whether a tile is a block the fox can hit.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} for a brick, a bonus block or a used block.
     */
    private boolean isBlock(int x, int y)
    {
        if (x < 0 || x >= level.getWidth() || y < 0 || y >= level.getHeight())
        {
            return false;
        }
        final int tile = map.get(x, y);
        return tile == Tiles.BRICK || tile == Tiles.BONUS || tile == Tiles.USED;
    }

    /**
     * Gives what a bonus block holds: a coin rising out of it, or a heart on top of it.
     *
     * @param x The column of the block.
     * @param y The row of the block.
     */
    private void give(int x, int y)
    {
        if (level.isHeart(x, y))
        {
            actors.addHeart(x + CENTER, y + 1.0);
        }
        else
        {
            effects.add(Effects.COIN, x + CENTER, y + 1.0, 0);
            addCoin(x + CENTER, y + 1.0 + CENTER);
        }
    }

    /**
     * Ends the bump of a block once its time is over.
     *
     * @param seconds The time of the step.
     */
    private void updateBump(double seconds)
    {
        if (bumpTile >= 0)
        {
            bumpTime -= seconds;
            if (bumpTime <= 0.0)
            {
                map.set(bumpTile % level.getWidth(), bumpTile / level.getWidth(), bumpNext);
                bumpTile = -1;
            }
        }
    }

    /**
     * Returns the level.
     *
     * @return The level.
     */
    public Level getLevel()
    {
        return level;
    }

    /**
     * Returns the objects of the current life.
     *
     * @return The actors.
     */
    public Actors getActors()
    {
        return actors;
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
     * Returns the number of coins taken in the last step, out of the tiles or out of a block, up to eight.
     *
     * @return The coins taken in the last step.
     */
    public int getTakenCount()
    {
        return taken;
    }

    /**
     * Returns the horizontal center of a coin taken in the last step.
     *
     * @param index The coin, from {@code 0} to {@link #getTakenCount()} excluded.
     * @return The center, in meters.
     */
    public double getTakenX(int index)
    {
        return takenX[index];
    }

    /**
     * Returns the vertical center of a coin taken in the last step: the middle of its tile, or of the tile over the
     * block it came out of.
     *
     * @param index The coin, from {@code 0} to {@link #getTakenCount()} excluded.
     * @return The center, in meters.
     */
    public double getTakenY(int index)
    {
        return takenY[index];
    }

    /**
     * Tells whether a coin is left on a tile.
     *
     * @param x The column, inside the level.
     * @param y The row, inside the level.
     * @return {@code true} if a coin is left.
     */
    public boolean hasCoin(int x, int y)
    {
        return coinGrid[y * level.getWidth() + x];
    }

    /**
     * Returns the tile of the block bumping.
     *
     * @return The tile, {@code y * width + x}, negative if none.
     */
    public int getBumpTile()
    {
        return bumpTile;
    }

    /**
     * Returns the tile drawn for the block bumping: a bonus block hit is drawn spent, never with its acorn again.
     *
     * @return The tile of the tileset.
     */
    public int getBumpCell()
    {
        return bumpNext;
    }

    /**
     * Returns the progress of the bump.
     *
     * @return From {@code 0} at its start to {@code 1} at its end.
     */
    public double getBumpProgress()
    {
        return 1.0 - Math.max(0.0, bumpTime) / Tuning.BUMP_TIME;
    }

    /**
     * Returns the state.
     *
     * @return The state.
     */
    public StageState getState()
    {
        return state;
    }

    /**
     * Returns the time left of the state.
     *
     * @return The time, in seconds.
     */
    public double getClock()
    {
        return clock;
    }

    /**
     * Returns the events of the last step.
     *
     * @return A combination of the event flags.
     */
    public int getEvents()
    {
        return events;
    }

    /**
     * Returns the health.
     *
     * @return The health.
     */
    public int getHealth()
    {
        return health;
    }

    /**
     * Returns the health of a life.
     *
     * @return The health.
     */
    public int getMaxHealth()
    {
        return maxHealth;
    }

    /**
     * Returns the lives left.
     *
     * @return The lives, the current one included.
     */
    public int getLives()
    {
        return lives;
    }

    /**
     * Returns the score.
     *
     * @return The score.
     */
    public int getScore()
    {
        return score;
    }

    /**
     * Returns the coins taken.
     *
     * @return The coins.
     */
    public int getCoins()
    {
        return coins;
    }

    /**
     * Returns the time played.
     *
     * @return The time, in seconds.
     */
    public double getTime()
    {
        return time;
    }
}
