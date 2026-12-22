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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.UiActions;
import com.b3dgs.lionengine.ui.UiInput;

/**
 * The input and the files of {@link MenuDemoScene}: its actions and their bindings for the keys, a gamepad and the
 * Android back key, the filling of the {@link UiInput} of a step from them, its resources and its image cache
 * (REQ-UI-003, REQ-UI-006, REQ-DOC-001, ADR-0222).
 *
 * <p>
 * The images, made for the demonstrator, are in the folder {@code ui/desktop} of the examples, served first, then the
 * proportional font of {@code graphics} ({@code fonts/proportional.fnt}).
 * </p>
 */
final class MenuDemoSetup
{
    /** Up: the up arrow, the D-pad up. */
    static final Action UP = new Action(0, "up", ActionKind.DIGITAL);
    /** Down: the down arrow, the D-pad down. */
    static final Action DOWN = new Action(1, "down", ActionKind.DIGITAL);
    /** Left: the left arrow, the D-pad left. */
    static final Action LEFT = new Action(2, "left", ActionKind.DIGITAL);
    /** Right: the right arrow, the D-pad right. */
    static final Action RIGHT = new Action(3, "right", ActionKind.DIGITAL);
    /** Confirm: enter, space, the gamepad button A. */
    static final Action CONFIRM = new Action(4, "confirm", ActionKind.DIGITAL);
    /** Back: escape, the Android back key, the gamepad buttons B and start. */
    static final Action BACK = new Action(5, "back", ActionKind.DIGITAL);
    /** Primary pointer button: the left mouse button, or a finger. */
    static final Action POINTER = new Action(6, "pointer", ActionKind.DIGITAL);

    /** The actions the menus hear, which fill the {@link UiInput} of each step. */
    static final UiActions MENU = new UiActions(UP, DOWN, LEFT, RIGHT, CONFIRM, BACK, POINTER);

    /** Root of the files of the examples in the class path. */
    private static final String ROOT = "com/b3dgs/lionengine/examples";
    /** Root of the proportional font of the examples in the class path: {@code fonts/proportional.fnt}. */
    private static final String FONTS = ROOT + "/graphics";
    /** Root of the images of the demonstrator in the class path. */
    private static final String IMAGES = ROOT + "/ui/desktop";

    /**
     * Returns the bindings of the menus: the keys, the D-pad and buttons of a gamepad, and the back key of Android.
     *
     * @return The bindings of the seven actions.
     */
    static Bindings bindings()
    {
        return new BindingsBuilder().bind(UP, Key.UP)
                                    .bind(UP, GamepadButton.DPAD_UP)
                                    .bind(DOWN, Key.DOWN)
                                    .bind(DOWN, GamepadButton.DPAD_DOWN)
                                    .bind(LEFT, Key.LEFT)
                                    .bind(LEFT, GamepadButton.DPAD_LEFT)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(RIGHT, GamepadButton.DPAD_RIGHT)
                                    .bind(CONFIRM, Key.ENTER)
                                    .bind(CONFIRM, Key.SPACE)
                                    .bind(CONFIRM, GamepadButton.A)
                                    .bind(BACK, Key.ESCAPE)
                                    .bind(BACK, Key.BACK)
                                    .bind(BACK, GamepadButton.B)
                                    .bind(BACK, GamepadButton.START)
                                    .bind(POINTER, PointerButton.LEFT)
                                    .build();
    }

    /**
     * Returns the resources of the demonstrator: its images first, then the font of the examples.
     *
     * @return The resources holding the images and the font.
     */
    static Resources createResources()
    {
        final ClassLoader loader = MenuDemoSetup.class.getClassLoader();
        return new Resources(new ClassPathProvider(loader, IMAGES),
                             new ClassPathProvider(loader, FONTS));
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
    private MenuDemoSetup()
    {
        throw new UnsupportedOperationException();
    }
}
