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

import com.b3dgs.lionengine.Checks;

/**
 * A widget activated by {@code confirm} while it is focused, which may open a page (REQ-UI-003, REQ-UI-005, ADR-0198
 * decisions 6 and 8, ADR-0477).
 *
 * <p>
 * Activation: a button given a page opens it on top of the stack of its screen, the page taking the focus of its first
 * focusable widget, unless the page is already in the stack; then its {@link ButtonAction}, if the game gave one, is
 * run ({@link #setAction(ButtonAction)}); then the listener hears {@link UiListener#onActivated(Widget)}. A direction
 * across the axis of its page does nothing to a button. A button shows a value text when the game sets one, such as the
 * name of the key bound to an action.
 * </p>
 *
 * @since 11.0.0
 */
public final class Button extends Widget
{
    /** The page the button opens, {@code null} for none. */
    private final Page targetPage;
    /** The action run at each activation, {@code null} for none. */
    private ButtonAction action;

    /**
     * Creates an enabled, visible button that opens no page, at {@code (0, 0)} of size {@code 1} by {@code 1}, without
     * value text.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the label is {@code null}.
     */
    public Button(String id, CharSequence label)
    {
        super(id, label);

        targetPage = null;
    }

    /**
     * Creates an enabled, visible button that opens a page, at {@code (0, 0)} of size {@code 1} by {@code 1}, without
     * value text.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @param page The page opened on activation, of the screen of the page the button is added to (never
     *            {@code null}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the label or the page is {@code null}.
     */
    public Button(String id, CharSequence label, Page page)
    {
        super(id, label);

        Checks.notNull(page, "Page");
        targetPage = page;
    }

    /**
     * Tells whether the button opens a page.
     *
     * @return {@code true} if it was given a page.
     */
    public boolean hasTargetPage()
    {
        return targetPage != null;
    }

    /**
     * Returns the page the button opens.
     *
     * @return The page, {@code null} if the button opens none ({@link #hasTargetPage()}).
     */
    public Page getTargetPage()
    {
        return targetPage;
    }

    /**
     * Returns the action of the button.
     *
     * @return The action, {@code null} for none (the default).
     */
    public ButtonAction getAction()
    {
        return action;
    }

    /**
     * Sets the action run at each activation of the button, after its page, if any, was opened and before the listener
     * of the screen is told. It replaces the previous one.
     *
     * @param action The action, {@code null} for none.
     */
    public void setAction(ButtonAction action)
    {
        this.action = action;
    }

    @Override
    boolean canFocus()
    {
        return true;
    }

    @Override
    Page target()
    {
        return targetPage;
    }

    @Override
    void activate(UiScreen screen)
    {
        ButtonActivation.activate(screen, this, action);
    }
}
