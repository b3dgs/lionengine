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
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A button drawn with an icon and a key hint, the command of a panel (REQ-UI-007, ADR-0272 decision 10, ADR-0276,
 * ADR-0477).
 *
 * <p>
 * Activation, focus and pointer: as a {@link Button}; a button given a page opens it on top of the stack of its screen,
 * unless the page is already in the stack, then its {@link ButtonAction}, if any, is run
 * ({@link #setAction(ButtonAction)}), then the listener hears {@link UiListener#onActivated(Widget)}.
 * </p>
 *
 * <p>
 * Drawing: the fill or the nine-slice image of its state, as every widget, then its {@link Icon}, if any, drawn at the
 * scale of the theme in the middle of its rectangle ({@code x + floorDiv(width - iconWidth * scale, 2)}, likewise
 * vertically), on the layer of the fills; a disabled button draws its icon tinted with the disabled icon tint of the
 * theme ({@link UiTheme#getDisabledIconTint()}, multiplied), the others without tint. Its label and its value text are
 * not drawn: the label names the command for the game (a tooltip tells the player). The key hint, if not empty, is
 * drawn in the bottom-right corner inside the padding, its right edge at {@code x + width - padding} and its bottom at
 * {@code y + height - padding}, in the hint color of the theme ({@link UiTheme#getHintColor()}), at the scale of the
 * theme, on the layer of the texts. The screen acquires the image of the icon when the page of the button opens, so
 * that a missing file fails there and no frame reads one (ADR-0467). The icon may be changed at any time, the panel
 * changing with the selection: the image of a key not seen yet is then acquired the first time it is drawn. The screen
 * releases them all at its close; nothing is allocated once each image was acquired.
 * </p>
 *
 * @since 11.0.0
 */
public final class ImageButton extends Widget
{
    /** Empty hint. */
    private static final String NO_HINT = "";

    /** The page the button opens, {@code null} for none. */
    private final Page targetPage;
    /** The action run at each activation, {@code null} for none. */
    private ButtonAction action;
    /** The icon, {@code null} for none. */
    private Icon icon;
    /** The key hint, read at each frame. */
    private CharSequence hint = NO_HINT;

    /**
     * Creates an enabled, visible button that opens no page, without icon nor hint, at {@code (0, 0)} of size
     * {@code 1} by {@code 1}.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, the name of the command, not drawn (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the label is {@code null}.
     */
    public ImageButton(String id, CharSequence label)
    {
        super(id, label);

        targetPage = null;
    }

    /**
     * Creates an enabled, visible button that opens a page, without icon nor hint, at {@code (0, 0)} of size {@code 1}
     * by {@code 1}.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, the name of the command, not drawn (never {@code null}, may be empty).
     * @param page The page opened on activation, of the screen of the page the button is added to (never
     *            {@code null}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the label or the page is {@code null}.
     */
    public ImageButton(String id, CharSequence label, Page page)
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
     * Returns the icon.
     *
     * @return The icon, {@code null} for none (the default).
     */
    public Icon getIcon()
    {
        return icon;
    }

    /**
     * Sets the icon, drawn from the next frame.
     *
     * @param icon The icon, {@code null} for none.
     */
    public void setIcon(Icon icon)
    {
        this.icon = icon;
    }

    /**
     * Returns the key hint.
     *
     * @return The hint, empty for none (the default).
     */
    public CharSequence getHint()
    {
        return hint;
    }

    /**
     * Sets the key hint, a short text drawn in the bottom-right corner.
     *
     * @param hint The hint, read at each frame and never copied (never {@code null}, empty for none).
     * @throws IllegalArgumentException If the hint is {@code null}.
     */
    public void setHint(CharSequence hint)
    {
        Checks.notNull(hint, "Hint");
        this.hint = hint;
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

    @Override
    void prepare(WidgetCanvas canvas)
    {
        if (icon != null)
        {
            canvas.acquire(icon);
        }
    }

    @Override
    void draw(WidgetCanvas canvas, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        final int scale = theme.getScale();
        if (icon != null)
        {
            int tint = CommandBuffer.NO_TINT;
            if (state == WidgetState.DISABLED)
            {
                tint = theme.getDisabledIconTint();
            }
            final int left = getX() + Math.floorDiv(getWidth() - icon.width() * scale, 2);
            final int top = getY() + Math.floorDiv(getHeight() - icon.height() * scale, 2);
            canvas.drawIcon(icon, left, top, tint);
        }
        if (!isEmpty(hint))
        {
            final int right = getX() + getWidth() - theme.getPadding();
            final int top = getY() + getHeight() - theme.getPadding() - canvas.getTextHeight();
            canvas.drawText(hint, right, top, TextAlign.RIGHT, theme.getHintColor());
        }
    }
}
