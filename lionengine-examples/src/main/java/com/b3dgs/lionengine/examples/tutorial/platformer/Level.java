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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * The level being played: its world with the fox and the hedgehogs, its coins, its den, its camera, and the rules
 * played at each step.
 *
 * <p>
 * Everything is placed from the object layer of the Tiled level: the start of the fox (a point of type
 * {@value #START}), the coins ({@value Coins#TYPE}), the paths of the hedgehogs ({@value Hedgehogs#TYPE}) and the den
 * ({@value #GOAL}). After the world has moved everything, {@link #update(double)} plays the rules: a jump sounds, a
 * coin touched is taken with a sound, a hedgehog touched or a fall into a pit puts the fox back at the start with a
 * sound, and the den reached clears the level: the fox stops, hides in its den, and the level sound plays. The coins
 * taken stay taken when the fox goes back to the start.
 * </p>
 *
 * @since 11.0.0
 */
public final class Level
{
    /** The type of the start of the fox in the Tiled level. */
    public static final String START = "start";
    /** The type of the den, the goal, in the Tiled level. */
    public static final String GOAL = "goal";
    /** Height under which the fox is lost in a pit, in meters: one meter under the bottom of the map. */
    public static final double PIT = -1.0;

    /** The world. */
    private final LevelWorld world = new LevelWorld();
    /** The sounds. */
    private final PlatformerSounds sounds;
    /** The horizontal center of the fox at the start, in meters. */
    private final double startX;
    /** The feet of the fox at the start, in meters. */
    private final double startBottom;
    /** The fox. */
    private final Fox fox;
    /** The hedgehogs. */
    private final Hedgehogs hedgehogs;
    /** The coins. */
    private final Coins coins;
    /** The den. */
    private final Area goalArea;
    /** The camera. */
    private final PlatformerCamera camera;
    /** The time since the start, in seconds, for the animations. */
    private double time;
    /** {@code true} once the den is reached. */
    private boolean cleared;
    /** The returns of the fox to the start. */
    private int restarts;

    // #region level-create
    /**
     * Creates the level from its Tiled objects: the fox at its start, the hedgehogs, the coins and the den, then the
     * camera centered on the fox.
     *
     * @param level The Tiled level, its map placed at the origin with tiles of 1 meter.
     * @param input The input state of the player.
     * @param sounds The sounds of the game.
     */
    public Level(TiledLayers level, InputState input, PlatformerSounds sounds)
    {
        super();

        this.sounds = sounds;
        final TiledObject start = level.getObjects(START).get(0);
        startX = start.x();
        startBottom = start.y();
        fox = new Fox(world, input, startX, startBottom);
        hedgehogs = new Hedgehogs(world, level.getObjects(Hedgehogs.TYPE));
        world.getWorld().addSystem(hedgehogs, Hedgehogs.SLOT);
        coins = new Coins(level.getObjects(Coins.TYPE));
        goalArea = Area.of(level.getObjects(GOAL).get(0));
        world.getWorld().flush();
        camera = new PlatformerCamera(world, fox.getId(), level.layers().getMap(PlatformerAssets.TILES));
    }
    // #endregion level-create

    // #region level-rules
    /**
     * Plays the rules of a step, after the world has moved the fox and the hedgehogs and pushed the fox out of the
     * solid tiles, before the camera follows. Once the level is cleared only the time of the animations goes on.
     *
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        time += stepSeconds;
        if (!cleared)
        {
            play();
        }
    }

    /**
     * Plays the rules: the jump sound, the coins, the den, then the hedgehogs and the pits.
     */
    private void play()
    {
        if (fox.react())
        {
            sounds.playJump();
        }
        final double left = fox.getLeft();
        final double bottom = fox.getBottom();
        if (coins.collect(left, bottom, Fox.WIDTH, Fox.HEIGHT) > 0)
        {
            sounds.playCoin();
        }
        if (goalArea.contains(fox.getX(), bottom + Fox.HEIGHT / 2.0))
        {
            clear();
        }
        else if (bottom < PIT || hedgehogs.touches(left, bottom, Fox.WIDTH, Fox.HEIGHT))
        {
            restart();
        }
    }
    // #endregion level-rules

    // #region level-restart
    /**
     * Puts the fox back at the start, moves the camera there at once, and plays the hurt sound.
     */
    private void restart()
    {
        restarts++;
        fox.respawn(startX, startBottom);
        camera.getCamera().snap();
        sounds.playHurt();
    }
    // #endregion level-restart

    // #region level-goal
    /**
     * Clears the level: the fox stops and the level sound plays.
     */
    private void clear()
    {
        cleared = true;
        fox.stop();
        sounds.playClear();
    }
    // #endregion level-goal

    /**
     * Returns the world.
     *
     * @return The world.
     */
    public LevelWorld getWorld()
    {
        return world;
    }

    /**
     * Returns the fox.
     *
     * @return The fox.
     */
    public Fox getFox()
    {
        return fox;
    }

    /**
     * Returns the hedgehogs.
     *
     * @return The hedgehogs.
     */
    public Hedgehogs getHedgehogs()
    {
        return hedgehogs;
    }

    /**
     * Returns the coins.
     *
     * @return The coins.
     */
    public Coins getCoins()
    {
        return coins;
    }

    /**
     * Returns the den.
     *
     * @return The area of the den.
     */
    public Area getGoal()
    {
        return goalArea;
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    public PlatformerCamera getCamera()
    {
        return camera;
    }

    /**
     * Returns the time since the start, for the animations.
     *
     * @return The time, in seconds.
     */
    public double getTime()
    {
        return time;
    }

    /**
     * Tells whether the level is cleared.
     *
     * @return {@code true} once the fox has reached its den.
     */
    public boolean isCleared()
    {
        return cleared;
    }

    /**
     * Returns the returns of the fox to the start.
     *
     * @return The times a hedgehog or a pit sent the fox back to the start.
     */
    public int getRestarts()
    {
        return restarts;
    }
}
