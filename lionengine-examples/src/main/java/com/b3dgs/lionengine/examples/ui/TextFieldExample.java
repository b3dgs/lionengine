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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.TextField;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * A page to join an online game: a player name and a port typed in text fields, with the caret, the selection and the
 * clipboard of the system (REQ-UI-009, REQ-DOC-001, ADR-0593).
 *
 * <p>
 * The screen is given the platform once ({@link UiScreen#setPlatform(Platform)}): it starts the text entry, which shows
 * the on-screen keyboard of a phone, and copies to the clipboard. The {@link com.b3dgs.lionengine.ui.UiActions} of the
 * menus gives the text of each step, so the scene does nothing for the fields: space, bound to {@code confirm}, types a
 * space while one is edited. The name is edited as soon as the page opens, enter goes on to the port, which takes
 * digits only, and enter again to the button.
 * </p>
 *
 * @since 11.0.0
 */
public final class TextFieldExample implements Scene, UiListener
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 180;
    /** Id of the name. */
    public static final String NAME = "name";
    /** Id of the port. */
    public static final String PORT = "port";
    /** Id of the button. */
    public static final String JOIN = "join";
    /** Most characters of a name, more than its area shows. */
    public static final int NAME_LENGTH = 32;
    /** Most digits of a port. */
    public static final int PORT_LENGTH = 5;

    /** Layer of the page. */
    private static final int LAYER = 10;
    /** Left edge of the page, in pixels. */
    private static final int LEFT = 60;
    /** Top edge of the page, in pixels. */
    private static final int TOP = 60;
    /** Width of the page, in pixels. */
    private static final int COLUMN = 200;
    /** Height of a widget, in pixels. */
    private static final int ROW = 18;
    /** Space between two widgets, in pixels. */
    private static final int SPACING = 4;

    /** The platform. */
    private final Platform platform;
    /** Input of the scene. */
    private final InputState input;
    /** Resources holding the font and the images. */
    private final Resources resources;
    /** Image cache of the game. */
    private final ImageCache cache;
    /** Texture store of the render backend. */
    private final TextureStore textures;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Input of the screen, filled at each step. */
    private final UiInput ui = new UiInput();
    /** The name. */
    private final TextField nameField = new TextField(NAME, "Name", NAME_LENGTH);
    /** The port. */
    private final TextField portField = new TextField(PORT, "Port", PORT_LENGTH);
    /** Sheets of the font, acquired while the scene is active. */
    private SheetGroup sheets;
    /** The screen, created when the scene enters. */
    private UiScreen screen;

    /**
     * Creates the scene; its images are acquired when it enters.
     *
     * @param platform The platform, asked for its text entry and its clipboard (never {@code null}).
     * @param input The input of the scene, with {@link #bindings()}, advanced by the scene.
     * @param resources The resources holding the font and the images.
     * @param cache The image cache of the game, reading the images from the same resources.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     * @param textures The texture store of the render backend of the cache.
     */
    public TextFieldExample(Platform platform,
                            InputState input,
                            Resources resources,
                            ImageCache cache,
                            CommandBuffer commands,
                            TextureStore textures)
    {
        super();

        this.platform = Checks.notNull(platform, "Platform");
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
     * Returns the name typed.
     *
     * @return The name.
     */
    public String getName()
    {
        return nameField.getText();
    }

    /**
     * Returns the port typed.
     *
     * @return The digits, empty for none.
     */
    public String getPort()
    {
        return portField.getText();
    }

    /**
     * Returns the field the player edits.
     *
     * @return The id of the field, empty for none.
     */
    public String getEdited()
    {
        final TextField edited = screen.getEditedField();
        return edited == null ? "" : edited.getId();
    }

    @Override
    public void enter()
    {
        sheets = new SheetGroup(cache);
        final FontLoader fonts = new FontLoader(resources);
        screen = new UiScreen(MenuDemoThemes.createTheme(fonts.load(sheets, MenuDemoThemes.FONT)), cache, textures);
        screen.setPlatform(platform);
        screen.setListener(this);
        portField.setFilter(Character::isDigit);
        final Page page = new Page(screen);
        page.add(nameField);
        page.add(portField);
        page.add(new Button(JOIN, "Join"));
        page.column(LEFT, TOP, COLUMN, ROW, SPACING);
        screen.open(page);
        screen.edit(nameField);
    }

    @Override
    public void onActivated(Widget widget)
    {
        if (widget == nameField)
        {
            screen.edit(portField);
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
