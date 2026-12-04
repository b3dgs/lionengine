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
package com.b3dgs.lionengine.inventory.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The screen of the inventory interface: panels in drawing order, the item held by the pointer, pick and place
 * driven by the pointer and the presses the game hands it, and the drawing of the panels, the highlight and the held
 * item (REQ-INV-013, REQ-INV-015, ADR-0171 decisions 5, 6, 7 and 9, ADR-0178).
 *
 * <p>
 * Panels: {@link #add(InventoryPanel)} puts a panel above those added before; {@link #remove(InventoryPanel)} takes it
 * out. One screen serves a backpack, a chest and an open pocket together, so that an item is carried from one to
 * another. The screen owns nothing but its list of panels: the game creates, binds, shows, hides and closes them.
 * </p>
 *
 * <p>
 * Update: {@link #update(double, double, boolean, boolean, boolean, boolean)} once per update step, with the pointer
 * position in pixels of the logical frame (origin top-left, Y down; pointer {@code 0} of the game's input: the mouse,
 * or the first finger), whether it is inside the frame, and three flags the game reads from its own actions: primary
 * pressed in this step, secondary pressed in this step, split held. The topmost visible panel under the pointer takes
 * the press; its areas are searched in the order slots (with an equipment bound), grids (over the cells of their
 * inventory), buttons. A primary press, with nothing held:
 * </p>
 * <ul>
 * <li>on an item of a grid, picks it: it leaves its cells and follows the pointer; with the split flag on a stack of
 * more than one, half of it, rounded up, is picked and the rest stays ({@link Inventory#split(Item, int)});</li>
 * <li>on an item of a slot, picks it out of the slot;</li>
 * <li>on a button area, calls {@link InventoryUiListener#onButtonPressed(InventoryPanel, String)}.</li>
 * </ul>
 *
 * <p>
 * A primary press with an item held aims at the rectangle of its size in cells centered on the pointer, snapped to
 * the nearest cells, in the grid there:
 * </p>
 * <ul>
 * <li>no item in it: the item is placed ({@link Inventory#place(Item, int, int)});</li>
 * <li>one stack of the same stackable definition that is not full: the held stack is poured into it
 * ({@link Inventory#merge(Item, Item)}); what does not fit stays held;</li>
 * <li>one other item: the two are exchanged, the other one becomes held;</li>
 * <li>two items or more, a full stack, cells outside the grid, or a refusal of the model (a filter): nothing
 * changes.</li>
 * </ul>
 *
 * <p>
 * On a slot area, the item held is equipped when the slot accepts it ({@link Equipment#equip(String, Item)}), and
 * the item it replaces becomes held. Outside every visible panel, the pointer inside the frame, the item is offered to
 * {@link InventoryUiListener#onItemOffered(Item)}, and stays held unless the game takes it. A secondary press with
 * nothing held on an item of a grid or a slot calls {@link InventoryUiListener#onItemUsed(InventoryPanel, Item)}; it
 * is ignored with an item held, or in a step whose primary is pressed too. A press with the pointer outside the frame,
 * or over a panel and none of its areas, does nothing. An update with an item held and no visible panel cancels
 * ({@link #cancel()}) and handles no press.
 * </p>
 *
 * <p>
 * Drawing ({@link #render(CommandBuffer, int)}): each panel in order, the panel {@code i} on the layer
 * {@code layer + i}; then, on the layer {@code layer + n} where {@code n} is the number of panels and while an item is
 * held: the highlight of the aimed rectangle, over a grid or a slot area of a visible panel, in the accept color of the
 * style when a primary press would change something there and in the refuse color otherwise; then, while the pointer
 * is inside the frame, the held item at the size of its icon centered on the pointer, and the count of a held stack of
 * more than one at its bottom-right, as in a grid. The highlight is the white-pixel texture of the panel aimed at,
 * scaled to the rectangle and tinted with the color made opaque, the opacity of the color given as the alpha of the
 * command. The held icon is the image of the first panel that acquired it. Updating without a press and drawing a
 * frame allocate nothing (ADR-0019).
 * </p>
 *
 * <p>
 * Runtime thread only; the listener is called inside {@link #update(double, double, boolean, boolean, boolean,
 * boolean)}.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryUi
{
    /** Capacity of the text of a count: the digits of the largest {@code int}. */
    private static final int COUNT_CAPACITY = 10;
    /** Opaque bits of a color. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the alpha of a packed color. */
    private static final int ALPHA_SHIFT = 24;
    /** Largest alpha of a packed color. */
    private static final double ALPHA_MAX = 255.0;
    /** End of the message of a {@code null} argument. */
    private static final String ERROR_NULL = " must not be null";
    /** Name of a panel, for the messages. */
    private static final String NAME_PANEL = "Panel";

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    private static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + ERROR_NULL);
        }
    }

    /** The panels, in drawing order. */
    private final List<InventoryPanel> ordered = new ArrayList<>();
    /** Unmodifiable view of the panels. */
    private final List<InventoryPanel> panels = Collections.unmodifiableList(ordered);
    /** The style of the highlight and of the held item. */
    private final UiStyle style;
    /** The listener. */
    private final InventoryUiListener listener;
    /** The item held and its origin. */
    private final HeldItem held = new HeldItem();
    /** What lies under the pointer. */
    private final PointerTarget target = new PointerTarget();
    /** The text of a count, reused. */
    private final StringBuilder count = new StringBuilder(COUNT_CAPACITY);
    /** The horizontal position of the pointer at the last update, in pixels of the frame. */
    private double pointerX;
    /** The vertical position of the pointer at the last update, in pixels of the frame. */
    private double pointerY;
    /** {@code true} if the pointer was inside the frame at the last update. */
    private boolean pointerInside;

    /**
     * Creates a screen without panels, holding nothing.
     *
     * @param style The style of the highlight and of the count of a held stack (never {@code null}).
     * @param listener The listener of the buttons, the used items and the items offered outside (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public InventoryUi(UiStyle style, InventoryUiListener listener)
    {
        super();

        checkNotNull(style, "Style");
        checkNotNull(listener, "Listener");
        this.style = style;
        this.listener = listener;
    }

    /**
     * Puts a panel above the panels added before: it is drawn after them and takes the presses first.
     *
     * @param panel The panel (never {@code null}, not added yet); it stays owned by the game.
     * @throws IllegalArgumentException If the panel is {@code null} or already added.
     */
    public void add(InventoryPanel panel)
    {
        checkNotNull(panel, NAME_PANEL);
        if (indexOf(panel) >= 0)
        {
            throw new IllegalArgumentException("Panel already added");
        }
        ordered.add(panel);
    }

    /**
     * Takes a panel out of the screen. An item held stays held.
     *
     * @param panel The panel, added before (never {@code null}); it is neither hidden nor closed.
     * @throws IllegalArgumentException If the panel is {@code null} or not added.
     */
    public void remove(InventoryPanel panel)
    {
        checkNotNull(panel, NAME_PANEL);
        final int index = indexOf(panel);
        if (index < 0)
        {
            throw new IllegalArgumentException("Panel not added");
        }
        ordered.remove(index);
        target.forget(panel);
    }

    /**
     * Returns the panels.
     *
     * @return A live unmodifiable view of the panels, in drawing order, the topmost last.
     */
    public List<InventoryPanel> getPanels()
    {
        return panels;
    }

    /**
     * Returns the style.
     *
     * @return The style of the highlight and of the count of a held stack.
     */
    public UiStyle getStyle()
    {
        return style;
    }

    /**
     * Returns the item held by the pointer.
     *
     * @return The item, in no inventory and no slot, {@code null} if nothing is held.
     */
    public Item getHeld()
    {
        return held.get();
    }

    /**
     * Updates the screen with the pointer of the step and handles its presses, as described in the class
     * documentation. Allocates nothing without a press.
     *
     * @param x The horizontal position of the pointer, in pixels of the logical frame relative to the viewport.
     * @param y The vertical position of the pointer, in pixels of the logical frame relative to the viewport, Y down.
     * @param inside {@code true} if the pointer is inside the frame.
     * @param primaryPressed {@code true} if the primary action was pressed in this step.
     * @param secondaryPressed {@code true} if the secondary action was pressed in this step.
     * @param splitHeld {@code true} while the split action is held: a primary press on a stack picks half of it.
     * @return {@code true} if the pointer was over a visible panel when the step began, or an item is held afterwards,
     *         so that the game ignores the press for its world.
     */
    public boolean update(double x,
                          double y,
                          boolean inside,
                          boolean primaryPressed,
                          boolean secondaryPressed,
                          boolean splitHeld)
    {
        pointerX = x;
        pointerY = y;
        pointerInside = inside;
        boolean over = false;
        if (held.get() != null && !hasVisiblePanel())
        {
            held.cancel();
        }
        else
        {
            target.locate(ordered, x, y, inside, held.get());
            over = target.getPanel() != null;
            if (primaryPressed)
            {
                pressPrimary(splitHeld);
            }
            else if (secondaryPressed)
            {
                pressSecondary();
            }
        }
        target.locate(ordered, x, y, inside, held.get());
        return over || held.get() != null;
    }

    /**
     * Puts the item held back where it came from: its cell, else anywhere in its inventory
     * ({@link Inventory#add(Item)}, which pours a stack into the stacks of its definition first), else its slot if
     * that slot is empty and accepts it.
     *
     * @return {@code true} if nothing is held afterwards (also when nothing was held), {@code false} if the item, or
     *         the part of its stack that found no room, stays held.
     */
    public boolean cancel()
    {
        return held.cancel();
    }

    /**
     * Adds the render commands of the screen: the panels, then the highlight and the held item, on the layers given in
     * the class documentation. Allocates nothing.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param layer The layer of the first panel; a game draws the screen on layers above its own.
     * @throws IllegalArgumentException If the buffer is {@code null}.
     * @throws IllegalStateException If a panel is closed, the font of a style is released, or an item to draw has an
     *             icon no panel acquired; the held item is checked before anything is added.
     */
    public void render(CommandBuffer commands, int layer)
    {
        checkNotNull(commands, "Commands");
        final Item item = held.get();
        Image icon = null;
        if (item != null && pointerInside)
        {
            icon = findIcon(item.getDefinition());
        }
        final int panelCount = ordered.size();
        for (int i = 0; i < panelCount; i++)
        {
            ordered.get(i).render(commands, layer + i);
        }
        final int top = layer + panelCount;
        if (item != null)
        {
            renderHighlight(commands, top);
            if (icon != null)
            {
                renderHeld(commands, item, icon, top);
            }
        }
    }

    /**
     * Returns the index of a panel.
     *
     * @param panel The panel.
     * @return The index in the drawing order, {@code -1} if not added.
     */
    private int indexOf(InventoryPanel panel)
    {
        int index = -1;
        final int panelCount = ordered.size();
        for (int i = 0; i < panelCount && index < 0; i++)
        {
            if (ordered.get(i) == panel)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Tells whether a panel is visible.
     *
     * @return {@code true} if at least one panel is visible.
     */
    private boolean hasVisiblePanel()
    {
        boolean visible = false;
        final int panelCount = ordered.size();
        for (int i = 0; i < panelCount && !visible; i++)
        {
            visible = ordered.get(i).isVisible();
        }
        return visible;
    }

    /**
     * Handles a primary press.
     *
     * @param split {@code true} while the split action is held.
     */
    private void pressPrimary(boolean split)
    {
        if (held.get() == null)
        {
            pick(split);
        }
        else if (target.getPanel() == null)
        {
            if (pointerInside && listener.onItemOffered(held.get()))
            {
                held.clear();
            }
        }
        else
        {
            drop();
        }
    }

    /**
     * Picks the item under the pointer, or presses the button there.
     *
     * @param split {@code true} while the split action is held.
     */
    private void pick(boolean split)
    {
        final Item item = target.getItem();
        final int kind = target.getKind();
        if (kind == PointerTarget.GRID && item != null)
        {
            final Inventory inventory = target.getInventory();
            final int column = item.getColumn();
            final int row = item.getRow();
            if (split && item.getCount() > 1)
            {
                held.hold(inventory.split(item, (item.getCount() + 1) / 2), inventory, column, row);
            }
            else
            {
                inventory.remove(item);
                held.hold(item, inventory, column, row);
            }
        }
        else if (kind == PointerTarget.SLOT && item != null)
        {
            final Equipment equipment = target.getEquipment();
            equipment.unequip(target.getId());
            held.hold(item, equipment, target.getId());
        }
        else if (kind == PointerTarget.BUTTON)
        {
            listener.onButtonPressed(target.getPanel(), target.getId());
        }
    }

    /**
     * Places, pours, exchanges or equips the item held at the aimed rectangle, as its action says.
     */
    private void drop()
    {
        final Item item = held.get();
        final int action = target.getAction();
        if (action == PointerTarget.PLACE)
        {
            if (target.getInventory().place(item, target.getColumn(), target.getRow()))
            {
                held.clear();
            }
        }
        else if (action == PointerTarget.POUR)
        {
            target.getInventory().merge(item, target.getAimedItem());
            if (item.getCount() == 0)
            {
                held.clear();
            }
        }
        else if (action == PointerTarget.EXCHANGE)
        {
            exchange(item, target.getInventory(), target.getAimedItem());
        }
        else if (action == PointerTarget.EQUIP)
        {
            final Item replaced = target.getEquipment().equip(target.getId(), item);
            if (replaced == null)
            {
                held.clear();
            }
            else
            {
                held.hold(replaced, target.getEquipment(), target.getId());
            }
        }
    }

    /**
     * Exchanges the item held with the item of the aimed cells: the other item is removed, the held item placed, and
     * the other item becomes held; if the model refuses the placement, the other item is put back at its cell.
     *
     * @param item The item held.
     * @param inventory The inventory of the aimed cells.
     * @param other The item of the aimed cells.
     */
    private void exchange(Item item, Inventory inventory, Item other)
    {
        final int column = other.getColumn();
        final int row = other.getRow();
        inventory.remove(other);
        if (inventory.place(item, target.getColumn(), target.getRow()))
        {
            held.hold(other, inventory, column, row);
        }
        else
        {
            inventory.place(other, column, row);
        }
    }

    /**
     * Handles a secondary press with nothing held: an item of a grid or a slot is used.
     */
    private void pressSecondary()
    {
        final Item item = target.getItem();
        if (held.get() == null && item != null)
        {
            listener.onItemUsed(target.getPanel(), item);
        }
    }

    /**
     * Returns the icon image of a definition, acquired by a panel.
     *
     * @param definition The definition.
     * @return The image of the first panel that acquired it.
     * @throws IllegalStateException If no panel acquired it.
     */
    private Image findIcon(ItemDefinition definition)
    {
        Image icon = null;
        final int panelCount = ordered.size();
        for (int i = 0; i < panelCount && icon == null; i++)
        {
            icon = ordered.get(i).getImage(definition.getIcon());
        }
        if (icon == null)
        {
            throw new IllegalStateException("Icon not acquired by a panel: "
                                            + definition.getIcon()
                                            + " of item "
                                            + definition.getId());
        }
        return icon;
    }

    /**
     * Adds the highlight of the aimed rectangle, over a visible panel.
     *
     * @param commands The command buffer.
     * @param layer The layer.
     */
    private void renderHighlight(CommandBuffer commands, int layer)
    {
        final InventoryPanel panel = target.getPanel();
        if (target.isAimed() && panel.isVisible())
        {
            final int color;
            if (target.getAction() == PointerTarget.REFUSE)
            {
                color = style.getRefuseColor();
            }
            else
            {
                color = style.getAcceptColor();
            }
            final double alpha = (color >>> ALPHA_SHIFT) / ALPHA_MAX;
            commands.add(panel.getWhiteTexture(), 0, 0, 1, 1)
                    .position((float) target.getLeft(), (float) target.getTop())
                    .scale((float) target.getWidth(), (float) target.getHeight())
                    .tint(color | OPAQUE)
                    .alpha((float) alpha)
                    .layer(layer);
        }
    }

    /**
     * Adds the held item at the size of its icon centered on the pointer, and the count of a stack of more than one.
     *
     * @param commands The command buffer.
     * @param item The item held.
     * @param icon The icon image.
     * @param layer The layer.
     */
    private void renderHeld(CommandBuffer commands, Item item, Image icon, int layer)
    {
        final ItemDefinition definition = item.getDefinition();
        final int width = InventoryPanel.sourceWidth(definition, icon);
        final int height = InventoryPanel.sourceHeight(definition, icon);
        final int left = (int) Math.floor(pointerX) - Math.floorDiv(width, 2);
        final int top = (int) Math.floor(pointerY) - Math.floorDiv(height, 2);
        InventoryPanel.addIcon(commands, definition, icon).position((float) left, (float) top).layer(layer);
        if (item.getCount() > 1)
        {
            final BitmapFont font = style.getFont();
            final int scale = style.getScale();
            final int previous = font.getLayer();
            font.setLayer(layer);
            count.setLength(0);
            count.append(item.getCount());
            final int right = left + width;
            final int countTop = top + height - font.getLineHeight() * scale;
            font.draw(commands, count, right, countTop, TextAlign.RIGHT, scale, CommandBuffer.NO_TINT);
            font.setLayer(previous);
        }
    }
}
