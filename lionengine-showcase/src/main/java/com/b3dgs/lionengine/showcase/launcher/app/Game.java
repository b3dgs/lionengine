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
package com.b3dgs.lionengine.showcase.launcher.app;

import java.util.List;
import java.util.function.Consumer;

import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;
import com.b3dgs.lionengine.showcase.launcher.Shelf;

/**
 * The launcher of the showcase, itself run as a game of the showcase: one scene where the player chooses a game. Its
 * loop ends with the choice, and the program that ran it reads {@link #getChosen()} and starts the game, in the next
 * window on the desktop, in the next page in a browser (ADR-0634). It has no sound.
 *
 * @since 11.0.0
 */
public final class Game extends ShowcaseGame
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 640;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 360;
    /** Title of the window. */
    public static final String TITLE = "LionEngine Showcase";

    /** Page of the project, which the mark of the header opens. */
    public static final String PAGE = "https://github.com/b3dgs/lionengine";

    /** Name of the launcher: its package, the folder of its settings file. */
    private static final String NAME = "launcher";

    /**
     * Creates the launcher over the files packaged with its classes.
     *
     * @param context What the program gives the launcher, its wiring not started.
     * @param games The games offered, in order (at least one).
     * @return The launcher.
     */
    public static Game create(GameContext context, List<CatalogGame> games)
    {
        return create(context, PackagedResources.create(Game.class), games);
    }

    /**
     * Creates the launcher.
     *
     * @param context What the program gives the launcher, its wiring not started.
     * @param resources The files of the launcher, then the common ones.
     * @param games The games offered, in order (at least one).
     * @return The launcher.
     */
    public static Game create(GameContext context, Resources resources, List<CatalogGame> games)
    {
        final Game game = new Game(context, resources, games);
        final ShelfScene scene = new ShelfScene(game);
        game.open(game.controls.getInput()::advance, scene, scene);
        return game;
    }

    /** The games offered. */
    private final Shelf shelf;
    /** The settings. */
    private final Settings settings;
    /** The input. */
    private final Controls controls = new Controls();
    /** The images. */
    private final Assets assets;
    /** The pixels of the frame for each one of the layout. */
    private final FrameScale scale;
    /** The game chosen, {@code null} while none is. */
    private CatalogGame chosen;
    /** Opens a page in the browser of the player, nothing until the program gives it. */
    private Consumer<String> browser = page ->
    {
        // A program without a browser opens nothing.
    };
    /** {@code true} on a touch screen. */
    private boolean touch;

    /**
     * Creates the launcher.
     *
     * @param context What the program gives the launcher.
     * @param resources The files of the launcher.
     * @param games The games offered.
     */
    private Game(GameContext context, Resources resources, List<CatalogGame> games)
    {
        super(context, resources);
        shelf = new Shelf(games, Assets.THUMB_WIDTH, ShelfScene.GAP, WIDTH - 2 * ShelfScene.MARGIN);
        settings = new Settings(shelf);
        assets = new Assets(resources, getTextures(), games);
        scale = new FrameScale(context.getPlatform());
        setFont(assets.getFont(), ShelfScene.LAYER_TEXT);
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        keep(store, NAME, settings);
    }

    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        for (final InputDevice slot : slots)
        {
            slot.attach(getInput());
        }
    }

    @Override
    public void attach(AudioBackend backend)
    {
        // The launcher has no sound.
    }

    @Override
    public void enableTouch()
    {
        touch = true;
    }

    @Override
    protected void release()
    {
        assets.release();
    }

    /**
     * Returns the game chosen by the player, once the loop ended.
     *
     * @return The game, {@code null} if the player left the launcher.
     */
    public CatalogGame getChosen()
    {
        return chosen;
    }

    /**
     * Gives the launcher what opens a page, before the start: each program has its own way to reach a browser.
     *
     * @param browser Opens the page of an address, called on the runtime thread.
     */
    public void setBrowser(Consumer<String> browser)
    {
        this.browser = browser;
    }

    /**
     * Opens the page of the project, the launcher staying open.
     */
    void openPage()
    {
        browser.accept(PAGE);
    }

    /**
     * Ends the launcher with the game chosen on the shelf.
     */
    void play()
    {
        chosen = shelf.getGame();
        leave();
    }

    /**
     * Ends the launcher, its settings saved.
     */
    void leave()
    {
        saveSettings();
        quit();
    }

    /**
     * Returns the key of the line of help: a finger has no arrows.
     *
     * @return The key.
     */
    String getHelpKey()
    {
        return touch ? "launcher.help.touch" : "launcher.help";
    }

    /**
     * Returns the shelf.
     *
     * @return The shelf.
     */
    Shelf getShelf()
    {
        return shelf;
    }

    /**
     * Returns the controls.
     *
     * @return The controls.
     */
    Controls getControls()
    {
        return controls;
    }

    /**
     * Returns the scale of the frame.
     *
     * @return The scale.
     */
    FrameScale getScale()
    {
        return scale;
    }

    /**
     * Returns the images.
     *
     * @return The images.
     */
    Assets getAssets()
    {
        return assets;
    }
}
