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
import com.b3dgs.lionengine.runtime.Scene;

/**
 * A match against the computer (ADR-0272): the player plays side 1 with the faction of its settings, the computer side
 * 2 with the other faction, standing idle with its town hall and its workers until batch 5; a match has no end until
 * batch 4. The scene turns the keys and the pointer into the selection and the orders of the player through the
 * panel, the minimap and the world, scrolls the view, runs the rules, plays the sounds of what happens and draws the
 * match, the minimap and the panel, the cursor over them; the pointer over the panel or the top bar never reaches the
 * world (ADR-0285).
 *
 * <p>
 * Each match takes place on the map of the {@link Settings}: Mire Crossing, Twin Barrows, or a random map made from
 * the seed of the game and the count of matches played, Mire Crossing when no random map passed its checks (the log
 * says so). {@code ESC} leaves a targeting, else acts on the command of the panel bound to it, else empties the
 * selection, else opens the pause page; the key of the pause opens it too (ADR-0283). The chunks of the layers, the
 * overview of the minimap, the screens of the panel, the shapes and the pause page create and release their textures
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
    /** The panel. */
    private final Panel panel;
    /** The seed of the game. */
    private final long seed;
    /** The camera. */
    private final Camera camera;
    /** The match, once entered. */
    private Match match;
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
        view = new View(game.getCommands(), game.getAssets().getSprites(), game.getAssets().getEffects());
        pause = new Pause(game);
        panel = new Panel(game);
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
            case BARROWS -> level = maps.play(maps.getBarrows());
            case RANDOM -> level = createMarsh(maps);
            default -> level = maps.play(maps.getCrossing());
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
        return marsh == null ? maps.play(maps.getCrossing()) : marsh;
    }

    @Override
    public void enter()
    {
        matches++;
        if (match != null)
        {
            match.close();
        }
        final Level level = chooseLevel();
        final Faction faction = game.getSettings().getFaction();
        match = new Match(level, faction, faction.getOther(), seed + matches);
        selection.clear();
        commands.cancel();
        paused = false;
        view.getHud().clear();
        view.getEffects().clear();
        view.open(level, game.getTextures());
        panel.open(faction);
        panel.show(match, selection);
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
            final boolean over = panel.update(match, selection, commands, controls, stepSeconds);
            view.getMinimap().control(controls, scroll, commands, match, selection);
            commands.update(match, selection, controls, lens, !over);
            if (commands.takeGiven())
            {
                game.getSounds().playVoice(game.getSettings().getFaction(), true);
            }
            selection.update(match, controls, lens, stepSeconds, !targeted && !over);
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
            view.getEffects().update(stepSeconds);
            view.getHud().update(stepSeconds);
            view.getMinimap().step(stepSeconds);
            selection.prune(match);
            panel.show(match, selection);
            final Kind placing = commands.getPlacing();
            if (placing != null)
            {
                final double worldX = lens.toWorldX(controls.getPointerX());
                final double worldY = lens.toWorldY(controls.getPointerY());
                view.setPlacing(placing, Commands.footprintX(placing, worldX), Commands.footprintY(placing, worldY));
            }
            else
            {
                view.setPlacing(null, 0, 0);
            }
        }
    }

    /**
     * Leaves a targeting, else acts on the command of the panel bound to {@code ESC} (the back of the build page, the
     * cancel of a site), else empties the selection, else opens the pause page.
     */
    private void back()
    {
        if (!commands.cancel() && !panel.escape())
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
     * Plays the sounds of the events of the step (the refusals of the player, the sounds of the world around the
     * view), sets off their particles and shows the messages of the player.
     */
    private void hear()
    {
        final Events events = match.getEvents();
        final Soundboard sounds = game.getSounds();
        final double half = Lens.VIEW / 2.0;
        sounds.setListener(view.getLens().getPixelX() / (double) Lens.SCALE + half,
                           view.getLens().getPixelY() / (double) Lens.SCALE + Lens.HEIGHT / 2.0 / Lens.SCALE);
        for (int i = 0; i < events.getCount(); i++)
        {
            final int kind = events.getKind(i);
            if (kind == Events.REFUSED && events.getSide(i) == PLAYER)
            {
                sounds.play(Soundboard.REFUSED);
            }
            sounds.ask(kind, events.getX(i), events.getY(i));
        }
        sounds.playWorld();
        view.getEffects().hear(events);
        view.getHud().hear(events, PLAYER, game.getStrings());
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
            hover = isOverTree() ? Pointer.HOVER_TREE : Pointer.HOVER_NONE;
        }
        else if (commands.isOwnSite(board, id))
        {
            hover = Pointer.HOVER_SITE;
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
            shape = Pointer.choose(scroll.getDirection(), world, commands.getMode(), getHover(), getCommand());
        }
        return shape;
    }

    /**
     * Tells whether the pointer is over a tree with wood.
     *
     * @return {@code true} if over a tree.
     */
    private boolean isOverTree()
    {
        final Controls controls = game.getControls();
        final Lens lens = view.getLens();
        final int x = (int) Math.floor(lens.toWorldX(controls.getPointerX()));
        final int y = (int) Math.floor(lens.toWorldY(controls.getPointerY()));
        return match.getRealm().getWoods().isTree(x, y);
    }

    /**
     * Returns what the selection commands, for the cursor.
     *
     * @return {@link Pointer#IDLE}, {@link Pointer#COMMANDING} or {@link Pointer#WORKING}.
     */
    private int getCommand()
    {
        int command = selection.isCommanding() ? Pointer.COMMANDING : Pointer.IDLE;
        for (int i = 0; i < selection.size() && command == Pointer.COMMANDING; i++)
        {
            if (match.getBoard().getUnit(selection.get(i)).getKind().isWorker())
            {
                command = Pointer.WORKING;
            }
        }
        return command;
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final double factor = paused ? 1.0 : alpha;
        view.getLens().aim(camera, factor);
        view.render(match, selection, factor);
        final CommandBuffer buffer = game.getCommands();
        view.getHud().render(game.getText());
        panel.render(buffer);
        if (paused)
        {
            pause.render(buffer, view.getShapes());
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
        if (match != null)
        {
            match.close();
        }
        view.dispose();
        panel.close();
        pause.close();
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
     * Returns the panel.
     *
     * @return The panel.
     */
    Panel getPanel()
    {
        return panel;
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
