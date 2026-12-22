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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * Scene of menus played with the keys, a gamepad or the mouse, in a frame of {@value #WIDTH} by {@value #HEIGHT}
 * pixels: a title menu, an options page with every kind of widget, a load page with a list of save slots, and a pause
 * dialog over a game that scrolls its backdrop, every widget framed by the nine-slice images of its theme (REQ-UI-001
 * to REQ-UI-006, REQ-DOC-001, ADR-0198, ADR-0222).
 *
 * <p>
 * The scene reads actions only ({@link MenuDemoSetup}): each step, it advances its input state and fills one reusable
 * {@link UiInput} from the actions, then hands it to the screen in use. The menus are one {@link UiScreen} with its
 * pages ({@link MenuDemoPages}); play (the play button or a save slot) leaves the menus for the game, where
 * {@code back} (escape, the back key of Android, the gamepad buttons B or start) opens the pause dialog, a second
 * screen with its own theme drawn over the game ({@link PauseDialog}); resume or {@code back} goes back to the game,
 * the title menu button to the title page. The quit button runs the quit action given by the game (stopping the loop).
 * The font, the backdrop and the images of the two themes are acquired when the scene enters and released when it
 * exits, on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuDemoScene implements Scene
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 180;
    /** Layer of the menus; their texts are drawn on the layer above. */
    public static final int MENU_LAYER = 10;
    /** Layer of the pause dialog; its texts are drawn on the layer above. */
    public static final int DIALOG_LAYER = 20;

    /** Speed of the backdrop while playing, in pixels per second. */
    private static final double SCROLL_SPEED = 24.0;
    /** Layer of the texts drawn by the scene over the game and the dialog. */
    private static final int TEXT_LAYER = 30;
    /** Top edge of the texts of the game. */
    private static final int HINT_Y = 166;
    /** Horizontal center of the frame, where the texts are centered. */
    private static final int CENTER_X = WIDTH / 2;
    /** Text drawn while playing. */
    private static final String HINT = "Playing. Escape or B: pause";
    /** Heading of the pause dialog. */
    private static final String PAUSED = "Paused";
    /** Top edge of the heading of the dialog. */
    private static final int PAUSED_Y = PauseDialog.Y + 10;

    /** What the scene shows. */
    private enum Mode
    {
        /** The menus. */
        MENUS,
        /** The game. */
        PLAYING,
        /** The game paused, under the dialog. */
        PAUSED
    }

    /** Input of the scene. */
    private final InputState input;
    /** Resources holding the images and the font. */
    private final Resources resources;
    /** Image cache of the game. */
    private final ImageCache cache;
    /** Texture store of the render backend, for the fills of the screens. */
    private final TextureStore textures;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Input of the screens, filled at each step. */
    private final UiInput ui = new UiInput();
    /** Action run by the quit button. */
    private Runnable quit = () ->
    {
        // Nothing to stop before the game gives its action
    };
    /** {@code true} for a mouse, {@code false} for a touch screen. */
    private boolean hover = true;
    /** What the scene shows. */
    private Mode mode = Mode.MENUS;
    /** Horizontal offset of the backdrop, in pixels. */
    private double scroll;
    /** Sheets of the font, acquired while the scene is active. */
    private SheetGroup sheets;
    /** The font. */
    private BitmapFont font;
    /** The backdrop image, acquired while the scene is active. */
    private Image backdrop;
    /** The screen of the menus. */
    private UiScreen menus;
    /** The pages and the listener of the menus. */
    private MenuDemoPages pages;
    /** The title page. */
    private Page titlePage;
    /** The screen of the pause dialog. */
    private UiScreen dialog;
    /** The listener of the pause dialog. */
    private PauseDialog pause;
    /** The page of the pause dialog. */
    private Page pausePage;

    /**
     * Creates the scene; its images are acquired when it enters.
     *
     * @param input The input of the scene, with the bindings of {@code MenuDemoSetup}, advanced by the scene.
     * @param resources The resources holding the images and the font.
     * @param cache The image cache of the game, reading the images from the same resources.
     * @param textures The texture store of the render backend of the cache, for the fills of the screens.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     */
    public MenuDemoScene(InputState input,
                         Resources resources,
                         ImageCache cache,
                         TextureStore textures,
                         CommandBuffer commands)
    {
        super();

        this.input = input;
        this.resources = resources;
        this.cache = cache;
        this.textures = textures;
        this.commands = commands;
    }

    /**
     * Sets the action of the quit button.
     *
     * @param action The action, such as stopping the game loop.
     */
    public void setQuit(Runnable action)
    {
        quit = action;
    }

    /**
     * Sets the kind of pointer: a mouse hovers, a finger is seen only while it touches.
     *
     * @param mouse {@code true} for a mouse (the default), {@code false} for a touch screen.
     */
    public void setHover(boolean mouse)
    {
        hover = mouse;
    }

    /**
     * Returns the screen of the menus.
     *
     * @return The screen, {@code null} before the scene enters.
     */
    public UiScreen getMenus()
    {
        return menus;
    }

    /**
     * Returns the screen of the pause dialog.
     *
     * @return The screen, {@code null} before the scene enters.
     */
    public UiScreen getDialog()
    {
        return dialog;
    }

    /**
     * Tells whether the game is shown, paused or not.
     *
     * @return {@code true} while playing or paused, {@code false} in the menus.
     */
    public boolean isPlaying()
    {
        return mode != Mode.MENUS;
    }

    /**
     * Tells whether the pause dialog is shown.
     *
     * @return {@code true} while paused.
     */
    public boolean isPaused()
    {
        return mode == Mode.PAUSED;
    }

    /**
     * Returns the pages of the menus, for the values of the settings.
     *
     * @return The pages, {@code null} before the scene enters.
     */
    MenuDemoPages getPages()
    {
        return pages;
    }

    @Override
    public void enter()
    {
        sheets = new SheetGroup(cache);
        font = new FontLoader(resources).load(sheets, MenuDemoThemes.FONT);
        backdrop = cache.load(MenuDemoThemes.BACKDROP);
        menus = new UiScreen(MenuDemoThemes.createTheme(font), cache, textures);
        pages = new MenuDemoPages(menus);
        menus.setListener(pages);
        titlePage = pages.createPages();
        menus.open(titlePage);
        dialog = new UiScreen(MenuDemoThemes.createDialogTheme(font), cache, textures);
        pause = new PauseDialog();
        dialog.setListener(pause);
        dialog.open(new Page(dialog));
        pausePage = PauseDialog.createPage(dialog);
    }

    @Override
    public void update(double stepSeconds)
    {
        input.advance();
        MenuDemoSetup.fill(input, ui, hover);
        switch (mode)
        {
            case MENUS -> updateMenus(stepSeconds);
            case PLAYING -> updatePlay(stepSeconds);
            default -> updatePause(stepSeconds);
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final float left = (float) -scroll;
        commands.add(backdrop.getTexture(), 0, 0, WIDTH, HEIGHT).position(left, 0.0F).layer(0);
        if (scroll > 0.0)
        {
            final float right = (float) (WIDTH - scroll);
            commands.add(backdrop.getTexture(), 0, 0, WIDTH, HEIGHT).position(right, 0.0F).layer(0);
        }
        final int previous = font.getLayer();
        font.setLayer(TEXT_LAYER);
        if (mode == Mode.MENUS)
        {
            menus.render(commands, MENU_LAYER);
        }
        else
        {
            font.draw(commands, HINT, CENTER_X, HINT_Y, TextAlign.CENTER, 1, CommandBuffer.NO_TINT);
        }
        if (mode == Mode.PAUSED)
        {
            dialog.render(commands, DIALOG_LAYER);
            font.draw(commands, PAUSED, CENTER_X, PAUSED_Y, TextAlign.CENTER, 1, CommandBuffer.NO_TINT);
        }
        font.setLayer(previous);
    }

    @Override
    public void exit()
    {
        if (dialog != null)
        {
            dialog.close();
        }
        if (menus != null)
        {
            menus.close();
        }
        if (backdrop != null)
        {
            backdrop.release();
        }
        if (sheets != null)
        {
            sheets.release();
        }
    }

    /**
     * Updates the game: the backdrop scrolls and {@code back} pauses it under the dialog.
     *
     * @param stepSeconds The duration of the step.
     */
    private void updatePlay(double stepSeconds)
    {
        scroll = (scroll + SCROLL_SPEED * stepSeconds) % WIDTH;
        if (input.wasPressed(MenuDemoSetup.BACK))
        {
            dialog.open(pausePage);
            mode = Mode.PAUSED;
        }
    }

    /**
     * Updates the menus: play leaves them for the game, quit runs the quit action.
     *
     * @param stepSeconds The duration of the step.
     */
    private void updateMenus(double stepSeconds)
    {
        menus.update(ui, stepSeconds);
        if (pages.takePlay())
        {
            mode = Mode.PLAYING;
            scroll = 0.0;
        }
        else if (pages.isQuit())
        {
            quit.run();
        }
    }

    /**
     * Updates the pause dialog: resume, or {@code back} which closed its page, goes back to the game; the title menu
     * button closes the pages of the menus down to the title page.
     *
     * @param stepSeconds The duration of the step.
     */
    private void updatePause(double stepSeconds)
    {
        dialog.update(ui, stepSeconds);
        if (pause.takeTitle())
        {
            dialog.closePage();
            while (menus.getPage() != titlePage)
            {
                menus.closePage();
            }
            mode = Mode.MENUS;
            scroll = 0.0;
        }
        else if (pause.takeResume())
        {
            dialog.closePage();
            mode = Mode.PLAYING;
        }
        else if (dialog.getPage() != pausePage)
        {
            mode = Mode.PLAYING;
        }
    }
}
