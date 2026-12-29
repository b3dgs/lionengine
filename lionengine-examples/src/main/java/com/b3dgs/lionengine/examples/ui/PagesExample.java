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
package com.b3dgs.lionengine.examples.ui;

import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.file.Pages;

/**
 * A title page and a page of settings written in a file, which the desktop editor lays out with the mouse (REQ-UI-010,
 * REQ-DOC-001, ADR-0594).
 *
 * <p>
 * The file holds the widgets, their places and the page a button opens; the game gives the strings of the language and
 * the rows of the list, sets the values, and hears the widgets by their id as it does for pages written in code.
 * </p>
 *
 * @since 11.0.0
 */
public final class PagesExample implements Scene, UiListener
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 180;
    /** Id of the first page. */
    public static final String TITLE = "title";
    /** Id of the button that starts the game. */
    public static final String PLAY = "play";
    /** Id of the volume of the music. */
    public static final String MUSIC = "music";
    /** The volume at the start. */
    public static final int VOLUME = 70;

    /** Layer of the pages. */
    private static final int LAYER = 10;

    /** Input of the scene. */
    private final InputState input;
    /** Resources holding the pages, the font and the images. */
    private final Resources resources;
    /** Image cache of the game. */
    private final ImageCache cache;
    /** Texture store of the render backend. */
    private final TextureStore textures;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Input of the screen, filled at each step. */
    private final UiInput ui = new UiInput();
    /** Sheets of the font, acquired while the scene is active. */
    private SheetGroup sheets;
    /** The screen, created when the scene enters. */
    private UiScreen screen;
    /** The pages of the file. */
    private Pages pages;
    /** {@code true} once the player started the game. */
    private boolean played;

    /**
     * Creates the scene; its images are acquired when it enters.
     *
     * @param input The input of the scene, with {@link #bindings()}, advanced by the scene.
     * @param resources The resources holding the pages, the font and the images.
     * @param cache The image cache of the game, reading the images from the same resources.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     * @param textures The texture store of the render backend of the cache.
     */
    public PagesExample(InputState input,
                        Resources resources,
                        ImageCache cache,
                        CommandBuffer commands,
                        TextureStore textures)
    {
        super();

        this.input = input;
        this.resources = resources;
        this.cache = cache;
        this.commands = commands;
        this.textures = textures;
    }

    /**
     * Returns the bindings the scene reads.
     *
     * @return The bindings of the menus: arrows, enter and space, escape, the mouse, a gamepad.
     */
    public static Bindings bindings()
    {
        return MenuDemoSetup.bindings();
    }

    /**
     * Tells whether the player started the game.
     *
     * @return {@code true} once the button of the title is activated.
     */
    public boolean isPlayed()
    {
        return played;
    }

    /**
     * Returns the volume of the music.
     *
     * @return The value of the slider.
     */
    public int getVolume()
    {
        return pages.getWidget(MUSIC, Slider.class).getValue();
    }

    @Override
    public void enter()
    {
        sheets = new SheetGroup(cache);
        final FontLoader fonts = new FontLoader(resources);
        screen = new UiScreen(MenuDemoThemes.createTheme(fonts.load(sheets, MenuDemoThemes.FONT)), cache, textures);
        screen.setListener(this);
        pages = MenuPages.create(screen, resources);
        pages.getWidget(MUSIC, Slider.class).setValue(VOLUME);
        screen.open(pages.getPage(TITLE));
    }

    @Override
    public void onActivated(Widget widget)
    {
        if (PLAY.equals(widget.getId()))
        {
            played = true;
        }
    }

    @Override
    public void update(double stepSeconds)
    {
        input.advance();
        MenuDemoSetup.MENU.fill(input, ui, true);
        screen.update(ui, stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        screen.render(commands, LAYER);
    }

    @Override
    public void exit()
    {
        if (screen != null)
        {
            screen.close();
        }
        if (sheets != null)
        {
            sheets.release();
        }
    }
}
