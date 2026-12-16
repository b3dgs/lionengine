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

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;

/**
 * The play of the meadow stepped by a script instead of a player (playtest-bots.md batch 3, ADR-0422): the play scene
 * as the game starts it after its menu, with the lives and health of the default settings, updated one fixed step of
 * {@code 1/60} s at a time with the actions of a recorded frame, read through its values, drawn on demand. The editor
 * of Fox Hop gives it to the command {@code playtest} as its playtest hook.
 *
 * <p>
 * The rules of the meadow draw no random number: the same frames give the same values. Its particles have their own
 * fixed seeds and are drawn only.
 * </p>
 *
 * <p>
 * Called on one thread; {@link #close()} releases the images, the sounds and the map.
 * </p>
 */
public final class ScriptedPlay implements AutoCloseable
{
    /** The level the meadow plays. */
    public static final ResourceKey LEVEL = Level.MEADOW;
    /** The names of the events, in the order of {@link #hasEvent(String)}. */
    public static final List<String> EVENTS = List.of("jump",
                                                      "coin",
                                                      "stomp",
                                                      "hurt",
                                                      "bump",
                                                      "heart",
                                                      "life",
                                                      "die",
                                                      "clear",
                                                      "over",
                                                      "splash");
    /** The step of the game, in seconds. */
    public static final double STEP_TIME = 1.0 / 60.0;
    /** The bits of the events, in the order of {@link #EVENTS}. */
    private static final int[] BITS =
    {
        Stage.EVENT_JUMP,
        Stage.EVENT_COIN,
        Stage.EVENT_STOMP,
        Stage.EVENT_HURT,
        Stage.EVENT_BUMP,
        Stage.EVENT_HEART,
        Stage.EVENT_LIFE,
        Stage.EVENT_DIE,
        Stage.EVENT_CLEAR,
        Stage.EVENT_OVER,
        Stage.EVENT_SPLASH
    };

    /**
     * Starts the play of a level.
     *
     * @param platform The platform the game is drawn on (never {@code null}).
     * @param renderer The render backend attached to it (never {@code null}).
     * @param resources The resources of the project of the game, its level and its files read through them first, the
     *            files shared by the games of the showcase ({@link PackagedResources#COMMON}) from the class path
     *            after them, as the game reads them (never {@code null}).
     * @param level The level: {@link #LEVEL}, the only level of the meadow (never {@code null}).
     * @param log The log (never {@code null}).
     * @return The play, ready for its first step.
     * @throws IllegalArgumentException If the level is not {@link #LEVEL}.
     * @throws com.b3dgs.lionengine.DefinitionException If a file of the game is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file of the game cannot be read.
     */
    public static ScriptedPlay start(Platform platform,
                                     RenderBackend renderer,
                                     Resources resources,
                                     ResourceKey level,
                                     Log log)
    {
        if (!LEVEL.equals(level))
        {
            throw new IllegalArgumentException("Fox Hop plays " + LEVEL.path() + " only: " + level.path());
        }
        final Resources files = new Resources(new ProjectFiles(resources),
                                              new ClassPathProvider(ScriptedPlay.class.getClassLoader(),
                                                                    PackagedResources.COMMON));
        return new ScriptedPlay(Game.create(platform, renderer, files, () -> 0L, log), renderer);
    }

    /** The game, its images, sounds and controls. */
    private final Game game;
    /** The render backend. */
    private final RenderBackend renderer;
    /** The play scene. */
    private final PlayScene scene;
    /** The rules. */
    private final Stage stage;

    /**
     * Creates the play.
     *
     * @param game The game, not started.
     * @param renderer The render backend of the game.
     */
    private ScriptedPlay(Game game, RenderBackend renderer)
    {
        this.game = game;
        this.renderer = renderer;
        scene = new PlayScene(game);
        scene.enter();
        stage = scene.getStage();
    }

    /**
     * Plays one step with the actions of a frame.
     *
     * @param input The actions of the game for this step, those of {@link Game#getActions()} (never {@code null}).
     * @throws IllegalArgumentException If the frame declares other actions.
     */
    public void step(ActionFrame input)
    {
        game.getControls().advance(input);
        scene.update(STEP_TIME);
    }

    /**
     * Returns the horizontal position of the fox.
     *
     * @return The center of the fox, in meters.
     */
    public double getX()
    {
        final Actors actors = stage.getActors();
        return actors.getTransformables().get(actors.getHero()).getX();
    }

    /**
     * Returns the vertical position of the fox.
     *
     * @return The center of the fox, in meters from the bottom of the level.
     */
    public double getY()
    {
        final Actors actors = stage.getActors();
        return actors.getTransformables().get(actors.getHero()).getY();
    }

    /**
     * Tells whether the fox stands on the ground.
     *
     * @return {@code true} if grounded.
     */
    public boolean isGrounded()
    {
        final Actors actors = stage.getActors();
        return actors.getJumpables().get(actors.getHero()).isGrounded();
    }

    /**
     * Returns the state of the play.
     *
     * @return {@code READY}, {@code PLAYING}, {@code DYING}, {@code CLEARED} or {@code OVER}.
     */
    public String getState()
    {
        return stage.getState().name();
    }

    /**
     * Tells whether the play ended: the den reached or no life left.
     *
     * @return {@code true} once {@code CLEARED} or {@code OVER}.
     */
    public boolean isEnded()
    {
        return stage.getState() == StageState.CLEARED || stage.getState() == StageState.OVER;
    }

    /**
     * Returns the lives left.
     *
     * @return The lives, the current one included.
     */
    public int getLives()
    {
        return stage.getLives();
    }

    /**
     * Returns the health of the fox.
     *
     * @return The health.
     */
    public int getHealth()
    {
        return stage.getHealth();
    }

    /**
     * Returns the coins taken.
     *
     * @return The coins.
     */
    public int getCoins()
    {
        return stage.getCoins();
    }

    /**
     * Returns the score.
     *
     * @return The score.
     */
    public int getScore()
    {
        return stage.getScore();
    }

    /**
     * Returns the time played.
     *
     * @return The time the fox ran, in seconds.
     */
    public double getTime()
    {
        return stage.getTime();
    }

    /**
     * Tells whether an event happened in the last step.
     *
     * @param event One of {@link #EVENTS}.
     * @return {@code true} if it happened.
     * @throws IllegalArgumentException If the event is not one of {@link #EVENTS}.
     */
    public boolean hasEvent(String event)
    {
        final int index = EVENTS.indexOf(event);
        if (index < 0)
        {
            throw new IllegalArgumentException("Not an event of the meadow: " + event);
        }
        return (stage.getEvents() & BITS[index]) != 0;
    }

    /**
     * Draws the play as the game draws it, and presents it to the render backend.
     */
    public void draw()
    {
        game.getCommands().clear();
        scene.render(1.0, STEP_TIME);
        renderer.present(game.getCommands());
    }

    @Override
    public void close()
    {
        game.close();
    }

    /**
     * The files of the project, read only.
     */
    private static final class ProjectFiles implements ResourceProvider
    {
        /** The resources of the project. */
        private final Resources resources;

        /**
         * Creates the provider.
         *
         * @param resources The resources of the project.
         */
        ProjectFiles(Resources resources)
        {
            this.resources = resources;
        }

        @Override
        public boolean has(ResourceKey key)
        {
            return resources.exists(key);
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            return resources.open(key);
        }

        @Override
        public boolean isWritable()
        {
            return false;
        }

        @Override
        public OutputStream openWrite(ResourceKey key)
        {
            throw new IllegalStateException("A play never writes the files of the project: " + key.path());
        }
    }
}
