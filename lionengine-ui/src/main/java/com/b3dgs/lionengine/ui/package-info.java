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
/**
 * Interface widgets (ADR-0198): menus played with the keys, a gamepad, the mouse or a finger, the same game code on the
 * desktop and on Android. A {@link com.b3dgs.lionengine.ui.UiScreen} holds a stack of {@link
 * com.b3dgs.lionengine.ui.Page}s of widgets ({@link com.b3dgs.lionengine.ui.Label}, {@link
 * com.b3dgs.lionengine.ui.Button}, and the value widgets {@link com.b3dgs.lionengine.ui.Toggle}, {@link
 * com.b3dgs.lionengine.ui.Choice}, {@link com.b3dgs.lionengine.ui.Slider} and {@link com.b3dgs.lionengine.ui.Stepper});
 * the game fills one {@link com.b3dgs.lionengine.ui.UiInput} per update from its own actions, by itself or with {@link
 * com.b3dgs.lionengine.ui.UiActions} (the four {@link com.b3dgs.lionengine.ui.Direction}s held, {@code confirm} and
 * {@code back} pressed, the pointer and its primary button), and the screen moves the focus along the axis of the top
 * page, repeats a held direction, activates the focused button or the button pressed and released by the pointer, opens
 * the page of a button and goes back, changes the value of the focused value widget across the axis or under the
 * pointer, running the {@link com.b3dgs.lionengine.ui.ButtonAction} of a button and telling a {@link
 * com.b3dgs.lionengine.ui.UiListener}. It draws the top page as render commands with the font and colors of a {@link
 * com.b3dgs.lionengine.ui.UiTheme}, by {@link com.b3dgs.lionengine.ui.WidgetState}. Positions and sizes are whole
 * pixels of the logical frame, origin at the top-left, Y downward; times are seconds given to the update. Runtime
 * thread only; updating and drawing allocate nothing. No input device: the game hands the input to the screen, and the
 * module sees the actions of {@code input-api} only (ADR-0467). Command panels (ADR-0276): an {@link
 * com.b3dgs.lionengine.ui.ImageButton} draws an {@link com.b3dgs.lionengine.ui.Icon} and a key hint, every widget may
 * have a tooltip shown after a hover delay or a long press, and a shortcut code the game puts in the input to activate
 * it; a {@link com.b3dgs.lionengine.ui.Gauge} shows a fraction as a bar, and a page placed in a grid moves its focus in
 * two dimensions (ADR-0281). The {@link com.b3dgs.lionengine.ui.TooltipBox} of the tooltips serves the inventory
 * interface and a game that shows its own (ADR-0477). A game adds its own kind of widget by extending {@link
 * com.b3dgs.lionengine.ui.CustomWidget}, drawn on a {@link com.b3dgs.lionengine.ui.WidgetCanvas} (ADR-0467). {@link
 * com.b3dgs.lionengine.ui.TouchControls} draws the buttons and the sticks of a touch screen (ADR-0551).
 */
package com.b3dgs.lionengine.ui;
