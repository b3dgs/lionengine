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
 * A widget made by a game: a stat bar with its icon, a row of color swatches, a key-binding row, added to a page beside
 * the widgets of the module and driven by the same screen (REQ-UI-005, ADR-0467).
 *
 * <p>
 * The game extends this class and overrides only what its widget does differently:
 * </p>
 * <ul>
 * <li>{@link #draw(WidgetCanvas, WidgetState)}: what it draws over the image or the fill of its state, which the screen
 * draws first as for every widget; by default its label and its value text, as a {@link Button};</li>
 * <li>{@link #canFocus()}: whether it takes the focus and the pointer, {@code true} by default;</li>
 * <li>{@link #onActivate()}: {@code confirm} while focused, a press and a release of the pointer over it, or its
 * shortcut code; by default it tells the listener ({@link UiListener#onActivated(Widget)});</li>
 * <li>{@link #onShift(Direction, boolean)}: a direction across the axis of the page ({@link Page}), without a link for
 * it; nothing by default;</li>
 * <li>{@link #onDrag(double, double, boolean)}: the pointer that pressed it, from the press to the release; nothing by
 * default;</li>
 * <li>{@link #prepare(WidgetCanvas)}: the icons to acquire when its page opens; none by default.</li>
 * </ul>
 *
 * <p>
 * On a mirrored screen ({@link UiScreen#setMirror(int)}), nothing changes for the widget: the canvas, the direction and
 * the pointer it is given are those of the page as it is written, and the screen turns them.
 * </p>
 *
 * <p>
 * The id, the rectangle, the texts, the tooltip, the shortcut code, the links and the two flags work as for any widget.
 * The methods above are called by the screen only, during its update, its drawing or the opening of the page, on the
 * runtime thread; they allocate nothing in a game that follows the rule of the engine for each step and each frame.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class CustomWidget extends Widget
{
    /** {@code true} from a press of the pointer to the first call of {@link #onDrag(double, double, boolean)}. */
    private boolean pressing;

    /**
     * Creates an enabled, visible widget at {@code (0, 0)} of size {@code 1} by {@code 1}, without value text.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the label is {@code null}.
     */
    protected CustomWidget(String id, CharSequence label)
    {
        super(id, label);
    }

    /**
     * Tells whether a widget of this kind takes the focus, when it is enabled and visible: only such a widget is
     * pressed by the pointer. The answer does not change.
     *
     * @return {@code true} if it does, the default; {@code false} for a widget that only shows something.
     */
    @Override
    protected boolean canFocus()
    {
        return true;
    }

    /**
     * Called when the player activates the widget: {@code confirm} while it is focused, a press and a release of the
     * pointer over it, or its shortcut code. By default tells the listener ({@link #tellActivated()}). A widget that
     * changes its value here calls {@link #tellChanged()} instead; one that follows the pointer in
     * {@link #onDrag(double, double, boolean)}, as a slider, does nothing.
     */
    protected void onActivate()
    {
        tellActivated();
    }

    /**
     * Called when a direction goes to the focused widget: across the axis of its page, without a link of the widget for
     * it, once at the press then at each repeat while it is held.
     *
     * @param direction The direction (never {@code null}).
     * @param pressed {@code true} for the press of the direction, {@code false} for a repeat.
     * @return {@code true} if the value changed: the screen then tells the listener
     *         ({@link UiListener#onChanged(Widget)}); {@code false} by default, which ends the repeat.
     */
    protected boolean onShift(Direction direction, boolean pressed)
    {
        return false;
    }

    /**
     * Called while the pointer that pressed the widget is held: at the press, then at each step until its release, the
     * step of the release included, even when the pointer slides off the widget; not while it is outside the frame.
     *
     * @param px The horizontal position of the pointer, in pixels of the page.
     * @param py The vertical position of the pointer, in pixels of the logical frame, Y down.
     * @param pressed {@code true} for the step of the press, {@code false} for the next ones.
     * @return {@code true} if the value changed: the screen then tells the listener
     *         ({@link UiListener#onChanged(Widget)}); {@code false} by default.
     */
    protected boolean onDrag(double px, double py, boolean pressed)
    {
        return false;
    }

    /**
     * Acquires the images the widget draws when its page opens ({@link WidgetCanvas#acquire(Icon)}), so that no frame
     * reads a file. Nothing by default; nothing may be drawn here. An exception it throws leaves the page closed.
     *
     * @param canvas The canvas of the screen (never {@code null}).
     */
    @Override
    protected void prepare(WidgetCanvas canvas)
    {
        // No icon by default
    }

    /**
     * Draws the widget at each frame it is visible on the top page, over the image or the fill of its state. By default
     * draws its label at the left and its value text at the right, in the text color of the state.
     *
     * @param canvas The canvas of the screen, valid during the call only (never {@code null}).
     * @param state The state of the widget (never {@code null}).
     */
    @Override
    protected void draw(WidgetCanvas canvas, WidgetState state)
    {
        super.draw(canvas, state);
    }

    /**
     * Tells the listener of the screen that the player activated the widget ({@link UiListener#onActivated(Widget)}).
     * From {@link #onActivate()} only.
     *
     * @throws IllegalStateException If the widget is in no page.
     */
    protected final void tellActivated()
    {
        getOwner().activated(this);
    }

    /**
     * Tells the listener of the screen that the player changed the value of the widget
     * ({@link UiListener#onChanged(Widget)}). From {@link #onActivate()} only: {@link #onShift(Direction, boolean)} and
     * {@link #onDrag(double, double, boolean)} answer whether the value changed instead.
     *
     * @throws IllegalStateException If the widget is in no page.
     */
    protected final void tellChanged()
    {
        getOwner().changed(this);
    }

    /**
     * Returns the screen of the page of the widget.
     *
     * @return The screen.
     * @throws IllegalStateException If the widget is in no page.
     */
    private UiScreen getOwner()
    {
        final Page page = getPage();
        if (page == null)
        {
            throw new IllegalStateException("Widget in no page: " + getId());
        }
        return page.getScreen();
    }

    @Override
    final void activate(UiScreen screen)
    {
        onActivate();
    }

    @Override
    final boolean shift(Direction direction, boolean pressed)
    {
        return onShift(direction, pressed);
    }

    @Override
    final void pressAt(double px, double py)
    {
        pressing = true;
    }

    @Override
    final boolean drag(double px, double py, UiTheme theme)
    {
        final boolean pressed = pressing;
        pressing = false;
        return onDrag(px, py, pressed);
    }
}
