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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * A match against the computer (ADR-0272): the player plays side 1 with the faction of its settings, the computer side
 * 2 with the other faction, standing idle with its town hall and its workers until batch 5; a match has no end until
 * batch 4. The scene turns the keys and the pointer into the selection and the orders of the player, scrolls the view,
 * runs the rules, plays the sounds of what happens and draws the match, the cursor over it.
 *
 * <p>
 * Each match takes place on the map of the {@link Settings}: Mire Crossing, Twin Barrows, or a random map made from
 * the seed of the game and the count of matches played, Mire Crossing when no random map passed its checks (the log
 * says so). {@code ESC} leaves a targeting, else empties the selection, else opens the pause page; the key of the pause
 * opens it too (ADR-0283). The chunks of the layers, the shapes and the pause page create and release their textures
 * here, on the runtime thread (ADR-0018).
 * </p>
 */
final class PlayScene implements Scene
{
    /** The side of the player. */
    static final int PLAYER = 1;
    /** The side of the computer. */
    static final int COMPUTER = 2;

    /** The game. */
    private final Game game;
    /** The scroll of the view, with its camera. */
    private final Scroll scroll;
    /** The view of the match. */
    private final View view;
    /** The selection of the player. */
    private final Selection selection = new Selection(PLAYER);
    /** The orders of the player. */
    private final Commands commands = new Commands(PLAYER);
    /** The pause page. */
    private final Pause pause;
    /** The seed of the game. */
    private final long seed;
    /** The camera. */
    private final Camera camera;
    /** The match, once entered. */
    private Match match;
    /** The shapes, while the match is shown. */
    private Shapes shapes;
    /** Matches entered: each one has its own random map. */
    private int matches;
    /** {@code true} while paused. */
    private boolean paused;

    /**
     * Creates the scene.
     *
     * @param game The game.
     * @param seed The seed of the first match.
     */
    PlayScene(Game game, long seed)
    {
        this.game = game;
        this.seed = seed;
        scroll = new Scroll();
        camera = scroll.getCamera();
        view = new View(game.getCommands(), game.getAssets().getSprites());
        pause = new Pause(game);
    }

    /**
     * Returns the map of a new match.
     *
     * @return The map of the settings, Mire Crossing if no random map could be made.
     */
    private Level chooseLevel()
    {
        final Maps maps = game.getAssets().getMaps();
        final Level level;
        switch (game.getSettings().getMap())
        {
            case BARROWS -> level = maps.getBarrows();
            case RANDOM -> level = createMarsh(maps);
            default -> level = maps.getCrossing();
        }
        return level;
    }

    /**
     * Makes the random map of a new match.
     *
     * @param maps The maps.
     * @return The random map, Mire Crossing if none passed its checks (the log says so).
     */
    private Level createMarsh(Maps maps)
    {
        final Level marsh = maps.createMarsh(seed + matches);
        if (marsh == null)
        {
            game.getLog().log(LogLevel.WARNING, "No random map passed its checks; Mire Crossing instead");
        }
        return marsh == null ? maps.getCrossing() : marsh;
    }

    @Override
    public void enter()
    {
        matches++;
        final Level level = chooseLevel();
        final Faction faction = game.getSettings().getFaction();
        match = new Match(level, faction, faction.getOther(), seed + matches);
        selection.clear();
        commands.cancel();
        paused = false;
        view.open(level, game.getTextures());
        shapes = new Shapes(game.getTextures());
        final double middle = Kind.GREAT_HUT.getSize() / 2.0;
        scroll.center(level.getStartX(PLAYER) + middle, level.getStartY(PLAYER) + middle);
        camera.snap();
        camera.capture();
        game.getSounds().playMarch();
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        camera.capture();
        if (paused)
        {
            if (controls.wasPressed(Controls.PAUSE))
            {
                resume();
            }
            else
            {
                pause.update(stepSeconds);
            }
        }
        else
        {
            pause.close();
            play(controls, stepSeconds);
        }
        camera.update(stepSeconds);
        game.getSounds().update(stepSeconds);
    }

    /**
     * Reads the input of a step and runs the rules.
     *
     * @param controls The input.
     * @param stepSeconds The step, in seconds.
     */
    private void play(Controls controls, double stepSeconds)
    {
        if (controls.wasPressed(Controls.BACK))
        {
            back();
        }
        else if (controls.wasPressed(Controls.PAUSE))
        {
            open();
        }
        if (!paused)
        {
            scroll.update(controls.getScrollX(),
                          controls.getScrollY(),
                          controls.getPointerX(),
                          controls.getPointerY(),
                          controls.isPointerInside(),
                          stepSeconds);
            final Lens lens = view.getLens();
            lens.aim(camera, 1.0);
            final boolean targeted = commands.isTargeting();
            final Faction faction = game.getSettings().getFaction();
            if (commands.update(match, selection, controls, lens))
            {
                game.getSounds().playVoice(faction, true);
            }
            selection.update(match, controls, lens, stepSeconds, !targeted);
            final Kind voice = selection.takeVoice();
            if (voice != null)
            {
                game.getSounds().playVoice(voice.getFaction(), false);
            }
            if (selection.takeCenter())
            {
                scroll.center(selection.getCenterX(), selection.getCenterY());
            }
            match.update(stepSeconds);
            match.getLevel().update(stepSeconds);
            hear();
        }
    }

    /**
     * Leaves a targeting, else empties the selection, else opens the pause page.
     */
    private void back()
    {
        if (!commands.cancel())
        {
            if (selection.size() > 0)
            {
                selection.clear();
            }
            else
            {
                open();
            }
        }
    }

    /**
     * Plays the sounds of the events of the step that concern the player.
     */
    private void hear()
    {
        final Events events = match.getEvents();
        for (int i = 0; i < events.getCount(); i++)
        {
            if (events.getKind(i) == Events.REFUSED && events.getSide(i) == PLAYER)
            {
                game.getSounds().play(Soundboard.REFUSED);
            }
        }
    }

    /**
     * Opens the pause page.
     */
    private void open()
    {
        paused = true;
        commands.cancel();
        pause.show();
    }

    /**
     * Resumes the match; the pause page closes at the next step, out of the update of its own screen.
     */
    void resume()
    {
        paused = false;
    }

    /**
     * Returns what is under the pointer, for the cursor.
     *
     * @return One of the hover constants of {@link Pointer}.
     */
    private int getHover()
    {
        final long id = selection.getHovered();
        final Board board = match.getBoard();
        final int hover;
        if (id == Selection.NONE)
        {
            hover = Pointer.HOVER_NONE;
        }
        else if (board.isUnit(id))
        {
            hover = board.getUnit(id).getSide() == PLAYER ? Pointer.HOVER_OWN : Pointer.HOVER_OTHER;
        }
        else if (board.isBuilding(id))
        {
            hover = board.getBuilding(id).getSide() == PLAYER ? Pointer.HOVER_OWN : Pointer.HOVER_OTHER;
        }
        else
        {
            hover = Pointer.HOVER_MINE;
        }
        return hover;
    }

    /**
     * Returns the shape of the cursor.
     *
     * @return The shape, the arrow while paused.
     */
    int getCursor()
    {
        final Controls controls = game.getControls();
        final boolean world = Lens.isInside(controls.getPointerX(), controls.getPointerY());
        final int shape;
        if (paused)
        {
            shape = Pointer.ARROW;
        }
        else
        {
            shape = Pointer.choose(scroll.getDirection(),
                                   world,
                                   commands.isTargeting(),
                                   getHover(),
                                   selection.isCommanding());
        }
        return shape;
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final double factor = paused ? 1.0 : alpha;
        view.getLens().aim(camera, factor);
        view.render(match, selection, shapes, factor);
        final CommandBuffer buffer = game.getCommands();
        if (paused)
        {
            pause.render(buffer, shapes);
        }
        final Controls controls = game.getControls();
        game.getPointer()
            .render(buffer,
                    game.getAssets().getSprites().getCursor(),
                    getCursor(),
                    controls.getPointerX(),
                    controls.getPointerY(),
                    controls.isPointerInside());
    }

    @Override
    public void exit()
    {
        commands.cancel();
    }

    @Override
    public void dispose()
    {
        view.close();
        pause.close();
        if (shapes != null)
        {
            shapes.close();
            shapes = null;
        }
    }

    /**
     * Returns the match.
     *
     * @return The match, {@code null} before the first entry.
     */
    Match getMatch()
    {
        return match;
    }

    /**
     * Returns the selection of the player.
     *
     * @return The selection.
     */
    Selection getSelection()
    {
        return selection;
    }

    /**
     * Returns the orders of the player.
     *
     * @return The commands.
     */
    Commands getCommands()
    {
        return commands;
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the scroll.
     *
     * @return The scroll.
     */
    Scroll getScroll()
    {
        return scroll;
    }

    /**
     * Returns the pause page.
     *
     * @return The page.
     */
    Pause getPause()
    {
        return pause;
    }

    /**
     * Returns the view.
     *
     * @return The view.
     */
    View getView()
    {
        return view;
    }

    /**
     * Tells whether the match is paused.
     *
     * @return {@code true} while the pause page is shown.
     */
    boolean isPaused()
    {
        return paused;
    }
}
