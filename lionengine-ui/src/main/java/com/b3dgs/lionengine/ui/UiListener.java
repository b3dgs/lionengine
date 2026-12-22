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
package com.b3dgs.lionengine.ui;

/**
 * Hears what the player does in a {@link UiScreen}: a focus move, an activation, a value change and a back on the last
 * page (REQ-UI-003, REQ-UI-005, ADR-0198 decision 7, ADR-0207).
 *
 * <p>
 * One listener per screen, set by {@link UiScreen#setListener(UiListener)}; called synchronously during
 * {@link UiScreen#update(UiInput, double)}, on the runtime thread. A method may change the widgets, open or close
 * pages, or close the screen: the screen reads its pages again after the call, and an update stops at once when its
 * screen was closed. Widgets are told apart by their id ({@link Widget#getId()}) or by reference; a button given a
 * {@link ButtonAction} needs no such choice (ADR-0477), and the listener hears it too, for what every button does, such
 * as a sound. Each method does nothing by default, so that a game overrides only those it needs.
 * </p>
 *
 * @since 11.0.0
 */
public interface UiListener
{
    /**
     * The focus moved to another widget by a direction, a link or a hovering mouse entering it: the game plays its move
     * sound. The focus a page takes when it opens, gets back when the page above it closes, receives from a widget made
     * disabled or hidden, or that a press gives is not told.
     *
     * @param widget The widget now focused.
     */
    default void onFocused(Widget widget)
    {
        // Nothing by default
    }

    /**
     * A widget was activated: a {@link Button} confirmed while focused, or pressed and released by the pointer, after
     * the page it opens, if any, was opened and its {@link ButtonAction}, if any, was run; the selected row of a
     * {@link ListBox}; a {@link CustomWidget} of the game. Not told when the action of the button closed the screen.
     *
     * @param widget The widget activated.
     */
    default void onActivated(Widget widget)
    {
        // Nothing by default
    }

    /**
     * The player changed the value of a value widget, once per change: a {@link Toggle} flipped, a {@link Choice} on
     * another value, a {@link Slider} on another number, by a direction, {@code confirm} or the pointer (a move of the
     * pointer that keeps the value of a slider tells nothing). A value set by the game ({@link Toggle#setOn(boolean)},
     * {@link Choice#setIndex(int)}, {@link Slider#setValue(int)}) is not told. The game applies the value here, such as
     * the volume of a mixer group, and plays its sound.
     *
     * @param widget The widget whose value changed.
     */
    default void onChanged(Widget widget)
    {
        // Nothing by default
    }

    /**
     * The player went to the next or the previous value of a {@link Choice}, once per step: the direction a game needs
     * when it steps the value itself ({@link ChoiceValues#UNCOUNTED}, ADR-0467). Calls {@link #onChanged(Widget)} by
     * default, so that a game that reads the index of its choices overrides that method only; a game that overrides
     * this one hears the steps of its choices here only.
     *
     * @param widget The choice.
     * @param direction {@code 1} for the next value ({@link Direction#RIGHT}, {@code confirm}, the pointer or a
     *            shortcut code), {@code -1} for the previous one ({@link Direction#LEFT}).
     */
    default void onStepped(Widget widget, int direction)
    {
        onChanged(widget);
    }

    /**
     * Back was pressed on the only page of the stack: the game resumes, quits or opens a dialog.
     *
     * @param page The only page of the stack, which stays open.
     */
    default void onBack(Page page)
    {
        // Nothing by default
    }
}
