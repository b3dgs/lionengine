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
package com.b3dgs.lionengine.showcase.reef;

import java.util.Arrays;

import com.b3dgs.lionengine.Timer;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.CollisionListener;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The rules of a game, without input devices or drawing: the levels, the lives, the scores, the pearls and the sea
 * stars, the catches, and the {@link Cast} of actors run by the systems of its world.
 *
 * <p>
 * Normal mode: one or two players are puffers against the jellies of the computer. A puffer eats the pearls (
 * {@value Tuning#PEARL_POINTS} points) and the sea stars ({@value Tuning#STAR_POINTS}); a sea star scares the jellies
 * for a while, and a puffer eats a scared jelly for {@value Tuning#GULP_POINTS} points, doubled for each next one. A
 * jelly that hunts catches a puffer: the players lose a life (shared), and everyone goes back to the start. A cleared
 * maze gives the next level, faster; no life left ends the game.
 * </p>
 *
 * <p>
 * Reverse mode: the players are jellies, the computer the puffer, with as many lives as chosen. A player jelly that
 * catches it wins {@value Tuning#CATCH_POINTS} points per level; catching all its lives gives the next level, and a
 * maze it clears ends the game.
 * </p>
 *
 * <p>
 * Spectator: the reverse mode without players, the computer playing the puffer and every jelly, which nobody scores.
 * </p>
 *
 * <p>
 * Each update step runs the world, which runs in order: the standard capture of the positions, {@link PilotSystem},
 * {@link HunterSystem}, {@link EaterSystem}, {@link WalkSystem} and the standard collisions ({@link Cast}), whose
 * contacts this round receives ({@link #onEnter(long, long)}) and resolves after the step. The game time counts only
 * while the round plays. {@link #getEvents()} tells the scene what happened at the last step, for the sounds and the
 * effects. Runtime thread only; allocates nothing per step.
 * </p>
 *
 * @since 11.0.0
 */
public final class Round implements CollisionListener
{
    /** Event: a pearl was eaten. */
    public static final int EVENT_PEARL = 1;
    /** Event: a sea star was eaten. */
    public static final int EVENT_STAR = 1 << 1;
    /** Event: a jelly was eaten. */
    public static final int EVENT_GULP = 1 << 2;
    /** Event: a puffer was caught. */
    public static final int EVENT_CAUGHT = 1 << 3;
    /** Event: a level starts. */
    public static final int EVENT_START = 1 << 4;
    /** Event: a level is over. */
    public static final int EVENT_CLEAR = 1 << 5;
    /** Event: the computer ate a player, with the event of the gulp or the catch: the screen flashes and shakes. */
    public static final int EVENT_HIT = 1 << 6;
    /** Most players. */
    public static final int MAX_PLAYERS = 2;

    /** Most contacts per step. */
    private static final int MAX_CONTACTS = 16;

    /** Direction pressed by each player at this step. */
    private final Direction[] intents =
    {
        Direction.NONE, Direction.NONE
    };
    /** Tiles with a pearl. */
    private final boolean[] pearls = new boolean[Maze.SIZE];
    /** Tiles with a sea star. */
    private final boolean[] stars = new boolean[Maze.SIZE];
    /** Score of each player. */
    private final int[] scores = new int[MAX_PLAYERS];
    /** Contacts of the step: puffer then jelly. */
    private final long[] contacts = new long[MAX_CONTACTS * 2];
    /** Points shown where they were won. */
    private final Popups popups = new Popups();
    /** The actors. */
    private Cast cast;
    /** The maze of the level. */
    private Maze maze;
    /** State. */
    private RoundState state = RoundState.READY;
    /** Options of the game. */
    private RoundOptions options;
    /** Number of players, {@code 0} for a spectator. */
    private int players;
    /** Level, from {@code 1}. */
    private int level;
    /** Lives left: of the players, or of the puffer of the computer in the reverse mode. */
    private int lives;
    /** Events of the last step. */
    private int events;
    /** Events raised outside a step, given by the next one. */
    private int pending;
    /** Contacts of the step. */
    private int contactCount;
    /** Time left in the state, in seconds. */
    private final Timer clock = new Timer();
    /** Game time, in seconds. */
    private double time;
    /** Time left of the power of a sea star, in seconds. */
    private final Timer power = new Timer();
    /** Time left in the scatter or chase phase, in seconds. */
    private final Timer phase = new Timer();
    /** {@code true} in the scatter phase. */
    private boolean scatter;
    /** The puffer caught, {@link World#NO_OBJECT} if none. */
    private long caught = World.NO_OBJECT;

    /**
     * Creates the round; {@link #start(RoundOptions, long)} starts a game.
     */
    public Round()
    {
        super();
    }

    /**
     * Starts a game: creates the world and its actors, and the first level.
     *
     * @param options The options of the game.
     * @param seed The seed of the random source of the world.
     */
    public void start(RoundOptions options, long seed)
    {
        this.options = options;
        players = options.side() == Side.SPECTATOR ? 0 : options.players();
        cast = new Cast(seed, this);
        final World world = cast.getWorld();
        world.addSystem(new PilotSystem(this), PilotSystem.SLOT);
        world.addSystem(new HunterSystem(this), HunterSystem.SLOT);
        world.addSystem(new EaterSystem(this), EaterSystem.SLOT);
        world.addSystem(new WalkSystem(this), WalkSystem.SLOT);
        addActors();
        world.flush();
        level = 1;
        lives = options.lives();
        time = 0.0;
        Arrays.fill(scores, 0);
        popups.clear();
        startLevel();
    }

    /**
     * Creates the actors: the puffers of the players against the jellies of the computer, or in the reverse mode the
     * puffer of the computer against the jellies, those of the players first.
     */
    private void addActors()
    {
        if (isReverse())
        {
            cast.addEater(Cast.COMPUTER);
            final int hunters = Math.max(options.hunters(), players);
            for (int index = 0; index < hunters; index++)
            {
                cast.addHunter(index, index < players ? index : Cast.COMPUTER);
            }
        }
        else
        {
            for (int player = 0; player < players; player++)
            {
                cast.addEater(player);
            }
            for (int index = 0; index < options.hunters(); index++)
            {
                cast.addHunter(index, Cast.COMPUTER);
            }
        }
    }

    /**
     * Starts the level: its maze, its pearls and sea stars, the actors at their start.
     */
    private void startLevel()
    {
        if (options.maze() == MazeLayouts.RANDOM)
        {
            maze = MazeGenerator.generate(cast.getWorld().getRandomSource());
        }
        else
        {
            maze = MazeLayouts.create((options.maze() + level - 1) % MazeLayouts.COUNT);
        }
        for (int tile = 0; tile < Maze.SIZE; tile++)
        {
            pearls[tile] = maze.hasPearl(tile);
            stars[tile] = maze.hasStar(tile);
        }
        if (isReverse())
        {
            lives = options.lives();
        }
        restart(Tuning.READY_TIME);
        pending |= EVENT_START;
    }

    /**
     * Puts the actors back at their start and waits before playing.
     *
     * @param wait The wait, in seconds.
     */
    private void restart(double wait)
    {
        power.stop();
        scatter = true;
        phase.start(Tuning.SCATTER_TIME, false);
        caught = World.NO_OBJECT;
        final Difficulty difficulty = options.difficulty();
        final double speed = isReverse() ? Tuning.AI_EATER_SPEED * difficulty.getSpeed() : Tuning.EATER_SPEED;
        cast.reset(maze, speed * getLevelFactor(), Tuning.RELEASE_GAP * difficulty.getRelease());
        enter(RoundState.READY, wait);
    }

    /**
     * Changes the state.
     *
     * @param next The new state.
     * @param duration The time in that state, in seconds.
     */
    private void enter(RoundState next, double duration)
    {
        state = next;
        if (duration > 0.0)
        {
            clock.start(duration, false);
        }
        else
        {
            clock.stop();
        }
        if (next != RoundState.PLAYING)
        {
            cast.freeze();
        }
    }

    /**
     * Runs one update step.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void update(double stepSeconds)
    {
        events = pending;
        pending = 0;
        popups.update(stepSeconds);
        clock.update(stepSeconds);
        if (state == RoundState.PLAYING)
        {
            play(stepSeconds);
        }
        else if (state != RoundState.OVER && !clock.isRunning())
        {
            next();
        }
    }

    /**
     * Leaves a timed state: the ready message starts the game, a catch restarts or ends the level or the game, the end
     * of a level starts the next one.
     */
    private void next()
    {
        switch (state)
        {
            case READY -> enter(RoundState.PLAYING, 0.0);
            case CAUGHT -> afterCatch();
            default ->
            {
                level++;
                startLevel();
            }
        }
    }

    /**
     * Plays a step: the timers, the world, the pearls eaten and the contacts.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void play(double stepSeconds)
    {
        time += stepSeconds;
        if (power.update(stepSeconds) > 0)
        {
            cast.switchHunters(HunterMode.SCARED, HunterMode.ACTIVE);
        }
        if (phase.update(stepSeconds) > 0)
        {
            scatter = !scatter;
            phase.start(scatter ? Tuning.SCATTER_TIME : Tuning.CHASE_TIME, false);
            // The hunting jellies keep their mode: they turn back, and choose their way again.
            cast.switchHunters(HunterMode.ACTIVE, HunterMode.ACTIVE);
        }
        contactCount = 0;
        cast.getWorld().update(stepSeconds);
        eat();
        for (int i = 0; i < contactCount && state == RoundState.PLAYING; i++)
        {
            resolve(contacts[i * 2], contacts[i * 2 + 1]);
        }
        if (state == RoundState.PLAYING && isCleared())
        {
            finish();
        }
    }

    /**
     * Tells whether every pearl and sea star is eaten.
     *
     * @return {@code true} if none is left.
     */
    private boolean isCleared()
    {
        boolean cleared = true;
        for (int tile = 0; tile < Maze.SIZE && cleared; tile++)
        {
            cleared = !pearls[tile] && !stars[tile];
        }
        return cleared;
    }

    /**
     * Ends the level when every pearl and sea star is eaten: cleared by the players, or the end of the game in the
     * reverse mode, where the puffer escaped.
     */
    private void finish()
    {
        if (isReverse())
        {
            endGame();
        }
        else
        {
            clearLevel();
        }
    }

    /**
     * The players won the level: the next one follows.
     */
    private void clearLevel()
    {
        enter(RoundState.CLEARED, Tuning.CLEARED_TIME);
        events |= EVENT_CLEAR;
    }

    /**
     * The players lost: the game is over.
     */
    private void endGame()
    {
        enter(RoundState.OVER, 0.0);
    }

    /**
     * Lets the puffers eat the pearl or the sea star of their tile.
     */
    private void eat()
    {
        for (int i = 0; i < cast.getEaterQuery().getCount(); i++)
        {
            final long id = cast.getEaterQuery().getId(i);
            final int tile = cast.getWalkers().get(id).getOccupied();
            if (pearls[tile])
            {
                pearls[tile] = false;
                score(id, Tuning.PEARL_POINTS);
                events |= EVENT_PEARL;
            }
            else if (stars[tile])
            {
                stars[tile] = false;
                score(id, Tuning.STAR_POINTS);
                powerUp();
                events |= EVENT_STAR;
            }
        }
    }

    /**
     * Starts the power of a sea star: the hunting jellies are scared.
     */
    private void powerUp()
    {
        power.start(Math.max(Tuning.MIN_POWER_TIME, Tuning.POWER_TIME - Tuning.POWER_LOSS * (level - 1)), false);
        for (int i = 0; i < cast.getEaterQuery().getCount(); i++)
        {
            cast.getEaters().get(cast.getEaterQuery().getId(i)).setChain(0);
        }
        cast.switchHunters(HunterMode.ACTIVE, HunterMode.SCARED);
    }

    /**
     * Resolves a contact between a puffer and a jelly.
     *
     * @param eater The puffer.
     * @param hunter The jelly.
     */
    private void resolve(long eater, long hunter)
    {
        final HunterMode mode = cast.getHunters().get(hunter).getMode();
        if (mode == HunterMode.SCARED)
        {
            gulp(eater, hunter);
        }
        else if (mode == HunterMode.ACTIVE || mode == HunterMode.LEAVING)
        {
            catchEater(eater, hunter);
        }
    }

    /**
     * A puffer eats a scared jelly, whose eyes go back home.
     *
     * @param eater The puffer.
     * @param hunter The jelly.
     */
    private void gulp(long eater, long hunter)
    {
        cast.getHunters().get(hunter).ask(HunterMode.RETURNING);
        cast.getCollidables().get(hunter).setLayer(0);
        final Eater trait = cast.getEaters().get(eater);
        trait.setChain(trait.getChain() + 1);
        final int points = Tuning.GULP_POINTS << trait.getChain() - 1;
        score(eater, points);
        popup(hunter, points);
        events |= EVENT_GULP;
        if (cast.getPlayer(hunter) != Cast.COMPUTER && cast.getPlayer(eater) == Cast.COMPUTER)
        {
            events |= EVENT_HIT;
        }
    }

    /**
     * A hunting jelly catches a puffer: a life is lost.
     *
     * @param eater The puffer.
     * @param hunter The jelly.
     */
    private void catchEater(long eater, long hunter)
    {
        caught = eater;
        lives--;
        events |= EVENT_CAUGHT;
        if (isReverse() && cast.getPlayer(hunter) != Cast.COMPUTER)
        {
            score(hunter, Tuning.CATCH_POINTS * level);
            popup(hunter, Tuning.CATCH_POINTS * level);
        }
        else if (!isReverse() && cast.getPlayer(eater) != Cast.COMPUTER)
        {
            events |= EVENT_HIT;
        }
        enter(RoundState.CAUGHT, Tuning.CAUGHT_TIME);
    }

    /**
     * After a catch: the actors go back to their start; without life left, the level is won in the reverse mode, where
     * the lives are those of the puffer, and the game is over otherwise.
     */
    private void afterCatch()
    {
        if (lives > 0)
        {
            restart(Tuning.RESTART_TIME);
        }
        else if (isReverse())
        {
            clearLevel();
        }
        else
        {
            endGame();
        }
    }

    /**
     * Adds points to the player of an actor; nothing for the computer.
     *
     * @param id The actor.
     * @param points The points.
     */
    private void score(long id, int points)
    {
        final int player = cast.getPlayer(id);
        if (player != Cast.COMPUTER)
        {
            scores[player] += points;
        }
    }

    /**
     * Shows points where an actor is.
     *
     * @param id The actor.
     * @param points The points.
     */
    private void popup(long id, int points)
    {
        final Transformable transformable = cast.getTransformables().get(id);
        popups.add(transformable.getX(), transformable.getY(), points);
    }

    @Override
    public void onEnter(long objectA, long objectB)
    {
        if (contactCount < MAX_CONTACTS)
        {
            final boolean eaterFirst = cast.getEaters().has(objectA);
            contacts[contactCount * 2] = eaterFirst ? objectA : objectB;
            contacts[contactCount * 2 + 1] = eaterFirst ? objectB : objectA;
            contactCount++;
        }
    }

    /**
     * Sets the direction a player pressed at this step, before the update.
     *
     * @param player The player.
     * @param direction The direction, {@link Direction#NONE} if none.
     */
    public void setIntent(int player, Direction direction)
    {
        intents[player] = direction;
    }

    /**
     * Returns the direction a player pressed at this step.
     *
     * @param player The player.
     * @return The direction, {@link Direction#NONE} if none.
     */
    public Direction getIntent(int player)
    {
        return intents[player];
    }

    /**
     * Returns the speed factor of the level.
     *
     * @return The factor, from {@code 1}.
     */
    double getLevelFactor()
    {
        return 1.0 + Math.min(Tuning.MAX_LEVEL_GAIN, Tuning.LEVEL_GAIN * (level - 1));
    }

    /**
     * Returns the actors.
     *
     * @return The cast.
     */
    public Cast getCast()
    {
        return cast;
    }

    /**
     * Returns the maze of the level.
     *
     * @return The maze.
     */
    public Maze getMaze()
    {
        return maze;
    }

    /**
     * Returns the tiles with a pearl.
     *
     * @return The pearls, by tile.
     */
    public boolean[] getPearls()
    {
        return pearls;
    }

    /**
     * Returns the tiles with a sea star.
     *
     * @return The stars, by tile.
     */
    public boolean[] getStars()
    {
        return stars;
    }

    /**
     * Returns the skill of the computer.
     *
     * @return The difficulty.
     */
    Difficulty getDifficulty()
    {
        return options.difficulty();
    }

    /**
     * Returns the state.
     *
     * @return The state.
     */
    public RoundState getState()
    {
        return state;
    }

    /**
     * Returns the time left in the state.
     *
     * @return The time, in seconds.
     */
    public double getClock()
    {
        return clock.getRemaining();
    }

    /**
     * Returns the events of the last step.
     *
     * @return The events, a combination of the event flags.
     */
    public int getEvents()
    {
        return events;
    }

    /**
     * Tells whether the game is in the reverse mode.
     *
     * @return {@code true} if the computer plays the puffer: the players are jellies, or watch.
     */
    public boolean isReverse()
    {
        return options.side().isReverse();
    }

    /**
     * Tells whether the computer plays both sides.
     *
     * @return {@code true} if the players watch (no player in the round).
     */
    public boolean isSpectator()
    {
        return players == 0;
    }

    /**
     * Returns the number of players.
     *
     * @return {@code 1} or {@code 2}, {@code 0} for a spectator.
     */
    public int getPlayers()
    {
        return players;
    }

    /**
     * Returns the level.
     *
     * @return The level, from {@code 1}.
     */
    public int getLevel()
    {
        return level;
    }

    /**
     * Returns the lives left.
     *
     * @return The lives of the players, or of the puffer of the computer in the reverse mode.
     */
    public int getLives()
    {
        return lives;
    }

    /**
     * Returns the score of a player.
     *
     * @param player The player.
     * @return The score.
     */
    public int getScore(int player)
    {
        return scores[player];
    }

    /**
     * Returns the game time.
     *
     * @return The time played, in seconds.
     */
    public double getTime()
    {
        return time;
    }

    /**
     * Returns the time left of the power of a sea star.
     *
     * @return The time, in seconds, {@code 0} without power.
     */
    public double getPower()
    {
        return power.getRemaining();
    }

    /**
     * Tells whether the jellies are in the scatter phase.
     *
     * @return {@code true} in the scatter phase.
     */
    boolean isScatter()
    {
        return scatter;
    }

    /**
     * Returns the puffer caught.
     *
     * @return The puffer, {@link World#NO_OBJECT} if none.
     */
    public long getCaught()
    {
        return caught;
    }

    /**
     * Returns the points shown where they were won.
     *
     * @return The popups.
     */
    public Popups getPopups()
    {
        return popups;
    }
}
