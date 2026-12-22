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
package com.b3dgs.lionengine.examples.inventory;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.UiActions;

/**
 * The input and the files of {@link InventoryScene}: its actions and bindings, its resources and its image cache
 * (REQ-INV-014, REQ-DOC-001, ADR-0179).
 *
 * <p>
 * The files are packaged with the classes: the images made for the demonstrator in the folder
 * {@code inventory/desktop} of the examples, served first, then the other files of the examples (the catalog and the
 * panel layouts), so that every key keeps the name the catalog and the layouts give it ({@code inventory/arrow.png}).
 * </p>
 */
final class InventorySetup
{
    /** Primary action: picks, places, presses a button (the left mouse button, or a touch). */
    static final Action PRIMARY = new Action(0, "primary", ActionKind.DIGITAL);
    /** Secondary action: uses an item (the right mouse button). */
    static final Action SECONDARY = new Action(1, "secondary", ActionKind.DIGITAL);
    /** Split action, held: a primary press on a stack picks half of it (either shift key). */
    static final Action SPLIT = new Action(2, "split", ActionKind.DIGITAL);
    /** Toggle action: opens and closes the backpack (the key {@code I}). */
    static final Action TOGGLE = new Action(3, "toggle", ActionKind.DIGITAL);

    /** The actions the screen reads as its input: the pointer with its primary button, no key. */
    static final UiActions SCREEN = UiActions.pointer(PRIMARY);

    /** Root of the files of the examples in the class path. */
    private static final String ROOT = "com/b3dgs/lionengine/examples";
    /** Root of the images of the demonstrator in the class path. */
    private static final String IMAGES = ROOT + "/inventory/desktop";

    /**
     * Returns the bindings of the scene.
     *
     * @return The left mouse button for {@link #PRIMARY}, the right one for {@link #SECONDARY}, the shift keys for
     *         {@link #SPLIT} and the key {@code I} for {@link #TOGGLE}.
     */
    static Bindings bindings()
    {
        return new BindingsBuilder().bind(PRIMARY, PointerButton.LEFT)
                                    .bind(SECONDARY, PointerButton.RIGHT)
                                    .bind(SPLIT, Key.SHIFT_LEFT)
                                    .bind(SPLIT, Key.SHIFT_RIGHT)
                                    .bind(TOGGLE, Key.I)
                                    .build();
    }

    /**
     * Returns the resources of the demonstrator: its images first, then the other files of the examples.
     *
     * @return The resources holding the catalog, the panel layouts, the images and the font.
     */
    static Resources createResources()
    {
        final ClassLoader loader = InventorySetup.class.getClassLoader();
        return new Resources(new ClassPathProvider(loader, IMAGES), new ClassPathProvider(loader, ROOT));
    }

    /**
     * Creates the image cache of the demonstrator.
     *
     * @param resources The resources of {@link #createResources()}.
     * @param textures The texture store of the render backend.
     * @return The image cache, PNG images only.
     */
    static ImageCache createCache(Resources resources, TextureStore textures)
    {
        return new ImageCache(resources, textures);
    }

    /**
     * Private constructor.
     */
    private InventorySetup()
    {
        throw new UnsupportedOperationException();
    }
}
