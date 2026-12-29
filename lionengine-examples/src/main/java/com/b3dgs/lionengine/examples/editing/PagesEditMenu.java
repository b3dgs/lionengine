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
package com.b3dgs.lionengine.examples.editing;

import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.edit.live.PagesReloader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.file.Pages;
import com.b3dgs.lionengine.ui.file.PagesContent;
import com.b3dgs.lionengine.ui.file.PagesDefinition;
import com.b3dgs.lionengine.ui.file.PagesLoader;

/**
 * The menu of {@link PagesEditExample}: created from its file, followed by a reloader and exposed to the editor.
 */
final class PagesEditMenu implements UiListener, AutoCloseable
{
    /**
     * Returns the edit format of the files of pages.
     *
     * @return The format, whose check is the reader of the engine.
     */
    static EditFormat createFormat()
    {
        return new EditFormat(PagesDefinition.FORMAT,
                              PagesDefinition.getSchema(),
                              (root, resources, key) -> PagesDefinition.read(root));
    }

    /** What the game exposes: its menu. */
    private final LiveObjects objects = new LiveObjects();
    /** The reloader of the files of pages. */
    private final PagesReloader reloader = new PagesReloader();
    /** The screen of the menu. */
    private final UiScreen screen;
    /** The button dragged. */
    private final Button button;
    /** {@code true} once a button is activated. */
    private boolean activated;

    /**
     * Creates the menu and opens its page.
     *
     * @param resources The resources that hold the file of the menu.
     * @param theme The theme of the menu.
     * @param cache The image cache.
     * @param textures The textures of the render backend.
     */
    PagesEditMenu(Resources resources, UiTheme theme, ImageCache cache, TextureStore textures)
    {
        super();
        screen = new UiScreen(theme, cache, textures);
        // #region pages-live
        final Pages pages = new PagesLoader(resources).load(PagesEditExample.MENU).create(screen, new PagesContent());
        screen.open(pages.getPage(PagesEditExample.TITLE));
        reloader.add(PagesEditExample.MENU, pages);
        objects.setPages(PagesEditExample.MENU, pages);
        // #endregion pages-live
        button = pages.getWidget(PagesEditExample.QUIT, Button.class);
    }

    /**
     * Returns what the game exposes.
     *
     * @return The objects, with the menu.
     */
    LiveObjects getObjects()
    {
        return objects;
    }

    /**
     * Returns the reloader of the files of pages.
     *
     * @return The reloader.
     */
    PagesReloader getReloader()
    {
        return reloader;
    }

    /**
     * Returns the screen of the menu.
     *
     * @return The screen.
     */
    UiScreen getScreen()
    {
        return screen;
    }

    /**
     * Returns the button dragged.
     *
     * @return The button.
     */
    Button getButton()
    {
        return button;
    }

    /**
     * Tells whether a button was activated.
     *
     * @return {@code true} if one was.
     */
    boolean isActivated()
    {
        return activated;
    }

    @Override
    public void onActivated(Widget widget)
    {
        activated = true;
    }

    @Override
    public void close()
    {
        screen.close();
    }
}
