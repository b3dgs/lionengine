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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemDescriber;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.ui.UiInput;

/**
 * The screen of the inventory interface: panels in drawing order, the item held by the pointer, pick and place
 * driven by the pointer and the presses the game hands it, the tooltip, and the drawing of the panels, the highlight,
 * the held item and the tooltip (REQ-INV-013, REQ-INV-014, REQ-INV-015, ADR-0171 decisions 5 to 9, ADR-0178,
 * ADR-0179, ADR-0477).
 *
 * <p>
 * Panels: {@link #add(InventoryPanel)} puts a panel above those added before; {@link #remove(InventoryPanel)} takes it
 * out. One screen serves a backpack, a chest and an open pocket together, so that an item is carried from one to
 * another. The game creates, binds, shows, hides and closes its panels: the screen owns none.
 * </p>
 *
 * <p>
 * Update: {@link #update(UiInput, boolean)} once per update step, with the {@link UiInput} the game fills from its own
 * actions, as for a menu ({@link com.b3dgs.lionengine.ui.UiActions} does it): the pointer (pointer {@code 0} of the
 * game's input: the mouse, or the first finger) and whether it is inside the frame, the primary button pressed in this
 * step ({@link UiInput#setPrimary(boolean, boolean, boolean)}) and the secondary one ({@link
 * UiInput#setSecondaryPressed(boolean)}); and whether the split action is held. The directions, the keys and the codes
 * of the input are not read. The topmost visible panel under the pointer takes the press; its areas are searched in the
 * order slots (with an equipment bound), grids (over the cells of their inventory), buttons. A primary press, with
 * nothing held:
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
 * <li>one other item: the two are exchanged, the other one becomes held, when the filter of the inventory accepts
 * the held definition ({@link Inventory#accepts(ItemDefinition)}); otherwise nothing changes, and the inventory sees
 * no removal or addition;</li>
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
 * Tooltip: with nothing held, the inspect mode off and the pointer over an item of a grid or a slot of the topmost
 * visible panel, the screen shows the description lines of that item ({@link ItemDescriber#describe(Item)}), each in
 * its color. The describer is the default one of the catalog given at the creation
 * ({@link ItemDescriber#createDefault(ItemCatalog)}) unless the game gives its own
 * ({@link #setDescriber(ItemDescriber)}). The lines are described when the item under the pointer changes, when its
 * content changes (its count or the value of an attribute), or when the describer changes, never at each step. In
 * the inspect mode ({@link #setInspect(boolean)}, off by default), for a touch screen without hover, no description
 * follows the pointer: a primary press with nothing held on an item shows its description, beside the place pressed,
 * in place of picking it, until the next press. That next press hides it and is handled as usual (a press on another
 * item shows that item's description, a press on the same item only hides it, a press on a button presses it). The
 * description shown is also hidden when its item leaves the inventory or the slot it was in, when its panel is hidden
 * or removed, and when the mode changes.
 * </p>
 *
 * <p>
 * Drawing ({@link #render(CommandBuffer, int, int, int)}): each panel in order, the panel {@code i} on the layer {@code
 * layer + i}; then, on the layer {@code layer + n} where {@code n} is the number of panels and while an item is held:
 * the highlight of the aimed rectangle, over a grid or a slot area of a visible panel, in the accept color of the style
 * when a primary press would change something there and in the refuse color otherwise; then, while the pointer is
 * inside the frame, the held item at the size of its icon centered on the pointer, and the count of a held stack of
 * more than one at its bottom-right, as in a grid; then the tooltip: the {@link com.b3dgs.lionengine.ui.TooltipBox} of
 * the theme of the style, its box and its lines on that layer, its left edge {@value #TOOLTIP_GAP} pixels right of the
 * pointer and its top edge on the pointer, put left of the pointer when it would cross the right edge of the frame and
 * moved inside the frame. The highlight is a filled rectangle of the {@link com.b3dgs.lionengine.render.Shapes} of the
 * screen. The held icon is the image of the first panel that acquired it. Updating without a press and drawing a frame
 * allocate nothing (ADR-0019); describing an item allocates what the describer allocates.
 * </p>
 *
 * <p>
 * Resources: the screen creates its {@link com.b3dgs.lionengine.render.Shapes} in the {@link TextureStore} given at its
 * creation, the store of the render backend, and acquires the tooltip image of the theme, if any, from the {@link
 * ImageCache} given; it closes the shapes and releases the image at {@link #close()}, called by the scene that created
 * the screen (twice is harmless).
 * </p>
 *
 * <p>
 * Runtime thread only; the listener is called inside {@link #update(UiInput, boolean)}.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryUi implements AutoCloseable
{
    /** Horizontal gap between the pointer and the tooltip, in pixels. */
    public static final int TOOLTIP_GAP = Tooltip.GAP;

    /** Message of a use after the close. */
    private static final String ERROR_CLOSED = "Inventory screen is closed";
    /** Name of a panel, for the messages. */
    private static final String NAME_PANEL = "Panel";

    /** The panels, in drawing order. */
    private final List<InventoryPanel> ordered = new ArrayList<>();
    /** Unmodifiable view of the panels. */
    private final List<InventoryPanel> panels = Collections.unmodifiableList(ordered);
    /** The style of the highlight, of the held item and of the tooltip. */
    private final InventoryStyle style;
    /** The listener. */
    private final InventoryUiListener listener;
    /** What is drawn above the panels, closed at the close. */
    private final InventoryCanvas canvas;
    /** The item held and its origin. */
    private final HeldItem held = new HeldItem();
    /** What lies under the pointer. */
    private final PointerTarget target = new PointerTarget();
    /** The tooltip. */
    private final Tooltip tooltip = new Tooltip();
    /** The describer of the tooltip. */
    private ItemDescriber describer;
    /** {@code true} in the inspect mode. */
    private boolean inspect;
    /** {@code true} while the description of an item pressed in the inspect mode is shown. */
    private boolean inspected;
    /** The inventory of the item inspected when it was pressed, {@code null} for none. */
    private Inventory inspectedInventory;
    /** The equipment of the item inspected when it was pressed, {@code null} for none. */
    private Equipment inspectedEquipment;
    /** The horizontal position of the pointer at the last update, in pixels of the frame. */
    private double pointerX;
    /** The vertical position of the pointer at the last update, in pixels of the frame. */
    private double pointerY;
    /** {@code true} if the pointer was inside the frame at the last update. */
    private boolean pointerInside;
    /** Width of the frame of a mirrored screen, {@code 0} without a mirror. */
    private int mirrorWidth;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a screen without panels, holding nothing, the inspect mode off, creates its shapes and acquires the
     * tooltip image of the theme.
     *
     * @param style The style of the highlight, of the count of a held stack and of the tooltip (never {@code null}).
     * @param catalog The catalog of the items, whose default describer gives the tooltip lines
     *            ({@link ItemDescriber#createDefault(ItemCatalog)}) until the game gives its own (never {@code null}).
     * @param listener The listener of the buttons, the used items and the items offered outside (never {@code null}).
     * @param cache The image cache of the game, from which the tooltip image is acquired (never {@code null}).
     * @param textures The texture store of the render backend (never {@code null}), in which the shapes create their
     *            texture: the store of the cache.
     * @throws IllegalArgumentException If an argument is {@code null}, or if the borders of the tooltip image leave no
     *             center pixel.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the tooltip image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the tooltip image cannot be decoded.
     * @throws IllegalStateException If the tooltip image would exceed the limit of the cache, or if called on another
     *             thread than the owner of the cache. On any of these failures, the shapes are closed.
     */
    public InventoryUi(InventoryStyle style,
                       ItemCatalog catalog,
                       InventoryUiListener listener,
                       ImageCache cache,
                       TextureStore textures)
    {
        super();

        Checks.notNull(style, "Style");
        Checks.notNull(catalog, "Catalog");
        Checks.notNull(listener, "Listener");
        Checks.notNull(cache, "Cache");
        Checks.notNull(textures, "Textures");
        this.style = style;
        this.listener = listener;
        describer = ItemDescriber.createDefault(catalog);
        canvas = new InventoryCanvas(style, cache, textures);
    }

    /**
     * Puts a panel above the panels added before: it is drawn after them and takes the presses first.
     *
     * @param panel The panel (never {@code null}, not added yet); it stays owned by the game.
     * @throws IllegalArgumentException If the panel is {@code null} or already added.
     */
    public void add(InventoryPanel panel)
    {
        Checks.notNull(panel, NAME_PANEL);
        if (indexOf(panel) >= 0)
        {
            throw new IllegalArgumentException("Panel already added");
        }
        ordered.add(panel);
        panel.setMirrorWidth(mirrorWidth);
    }

    /**
     * Takes a panel out of the screen. An item held stays held.
     *
     * @param panel The panel, added before (never {@code null}); it is neither hidden nor closed.
     * @throws IllegalArgumentException If the panel is {@code null} or not added.
     */
    public void remove(InventoryPanel panel)
    {
        Checks.notNull(panel, NAME_PANEL);
        final int index = indexOf(panel);
        if (index < 0)
        {
            throw new IllegalArgumentException("Panel not added");
        }
        ordered.remove(index);
        panel.setMirrorWidth(0);
        target.forget(panel);
        if (tooltip.getPanel() == panel)
        {
            hideTooltip();
        }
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
    public InventoryStyle getStyle()
    {
        return style;
    }

    /**
     * Returns the describer of the tooltip.
     *
     * @return The default describer of the catalog, or the one the game gave.
     */
    public ItemDescriber getDescriber()
    {
        return describer;
    }

    /**
     * Gives the describer of the tooltip, in place of the default one of the catalog: the lines of the item shown are
     * described again at the next update.
     *
     * @param describer The describer (never {@code null}); called on the runtime thread, during
     *            {@link #update(UiInput, boolean)}.
     * @throws IllegalArgumentException If the describer is {@code null}.
     */
    public void setDescriber(ItemDescriber describer)
    {
        Checks.notNull(describer, "Describer");
        this.describer = describer;
    }

    /**
     * Tells whether the inspect mode is on.
     *
     * @return {@code true} if a primary press on an item shows its description in place of picking it.
     */
    public boolean isInspect()
    {
        return inspect;
    }

    /**
     * Mirrors the screen for a language read from right to left, as {@link com.b3dgs.lionengine.ui.UiScreen#setMirror}
     * does for a menu (REQ-UI-011, ADR-0626): the panels, those added later too, are at the same distance of the other
     * side of the frame, and the description opens at the left of the pointer, its lines aligned to the right. The
     * inside of a panel, which its background draws, stays as its layout gives it. The pointer is the one of the frame,
     * and {@link InventoryPanel#getX()} still returns what the game set.
     *
     * @param frameWidth The width of the logical frame, in pixels (at least {@code 1}).
     * @throws IllegalArgumentException If the width is below {@code 1}; nothing changes then.
     * @throws IllegalStateException If the screen is closed.
     * @since 11.0.0
     */
    public void setMirror(int frameWidth)
    {
        checkOpen();
        Checks.positive(frameWidth, "Frame width");
        applyMirror(frameWidth);
    }

    /**
     * Puts the panels back where the game placed them, the default.
     *
     * @throws IllegalStateException If the screen is closed.
     * @since 11.0.0
     */
    public void removeMirror()
    {
        checkOpen();
        applyMirror(0);
    }

    /**
     * Tells whether the screen is mirrored.
     *
     * @return {@code true} after {@link #setMirror(int)}, {@code false} by default.
     * @since 11.0.0
     */
    public boolean isMirrored()
    {
        return mirrorWidth > 0;
    }

    /**
     * Gives the mirror to the panels and to the tooltip.
     *
     * @param width The width of the frame, {@code 0} for no mirror.
     */
    private void applyMirror(int width)
    {
        mirrorWidth = width;
        canvas.setMirrored(width > 0);
        final int panelCount = ordered.size();
        for (int i = 0; i < panelCount; i++)
        {
            ordered.get(i).setMirrorWidth(width);
        }
    }

    /**
     * Switches the inspect mode, for a touch screen: on, a primary press with nothing held on an item shows its
     * description until the next press, in place of picking it, and no description follows the pointer. The
     * description shown is hidden; the next update shows the one of the new mode.
     *
     * @param inspect {@code true} for the inspect mode, {@code false} (the default) for the description under the
     *            pointer.
     */
    public void setInspect(boolean inspect)
    {
        this.inspect = inspect;
        hideTooltip();
    }

    /**
     * Returns the item whose description is shown.
     *
     * @return The item of the tooltip, under the pointer or inspected, {@code null} if no description is shown.
     */
    public Item getTooltipItem()
    {
        return tooltip.getItem();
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
     * Updates the screen with the pointer of the step, handles its presses and updates the tooltip, as described in
     * the class documentation. Allocates nothing without a press, unless the item of the tooltip or its content
     * changed.
     *
     * @param input The input of the step, filled by the game (never {@code null}); read, not kept.
     * @param splitHeld {@code true} while the split action is held: a primary press on a stack picks half of it.
     * @return {@code true} if the pointer was over a visible panel when the step began, or an item is held afterwards,
     *         so that the game ignores the press for its world.
     * @throws IllegalArgumentException If the input is {@code null}, or if the describer cannot describe the item of
     *             the tooltip; no description is shown then.
     * @throws IllegalStateException If the screen is closed.
     */
    public boolean update(UiInput input, boolean splitHeld)
    {
        checkOpen();
        Checks.notNull(input, "Input");
        pointerX = input.getPointerX();
        pointerY = input.getPointerY();
        pointerInside = input.isPointerInside();
        boolean over = false;
        if (held.get() != null && !hasVisiblePanel())
        {
            held.cancel();
        }
        else
        {
            target.locate(ordered, pointerX, pointerY, pointerInside, held.get());
            over = target.getPanel() != null;
            if (input.isPrimaryPressed())
            {
                pressPrimary(splitHeld);
            }
            else if (input.isSecondaryPressed())
            {
                pressSecondary();
            }
        }
        target.locate(ordered, pointerX, pointerY, pointerInside, held.get());
        updateTooltip();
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
     * Adds the render commands of the screen: the panels, then the highlight, the held item and the tooltip, on the
     * layers given in the class documentation. Allocates nothing.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param width The width of the frame the screen is drawn in, in pixels (positive): the tooltip stays inside it.
     * @param height The height of the frame the screen is drawn in, in pixels (positive).
     * @param layer The layer of the first panel; a game draws the screen on layers above its own.
     * @throws IllegalArgumentException If the buffer is {@code null} or a size is not positive.
     * @throws IllegalStateException If the screen or a panel is closed, the font of a style is released, or an item to
     *             draw has an icon no panel acquired; the held item is checked before anything is added.
     */
    public void render(CommandBuffer commands, int width, int height, int layer)
    {
        checkOpen();
        Checks.notNull(commands, "Commands");
        Checks.positive(width, height, "Frame size");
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
            canvas.drawHighlight(commands, target, top);
            if (icon != null)
            {
                canvas.drawHeld(commands, item, icon, pointerX, pointerY, top);
            }
        }
        canvas.drawTooltip(commands, tooltip, width, height, top);
    }

    /**
     * Closes the shapes, releasing their texture, and releases the tooltip image. Idempotent; the screen cannot be
     * updated or drawn afterwards. The panels stay as they are, and an item held stays held: {@link #cancel()} puts it
     * back.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            canvas.close();
            closed = true;
        }
    }

    /**
     * Checks that the screen is not closed.
     *
     * @throws IllegalStateException If the screen is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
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
        if (held.get() == null && inspect)
        {
            inspectPress();
        }
        else if (held.get() == null)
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
     * Exchanges the item held with the item of the aimed cells, in one change of the inventory: the other item becomes
     * held, its cell being where a cancel puts it back.
     *
     * @param item The item held.
     * @param inventory The inventory of the aimed cells.
     * @param other The item of the aimed cells.
     */
    private void exchange(Item item, Inventory inventory, Item other)
    {
        final int column = other.getColumn();
        final int row = other.getRow();
        if (inventory.exchange(item, target.getColumn(), target.getRow()) == other)
        {
            held.hold(other, inventory, column, row);
        }
    }

    /**
     * Handles a secondary press with nothing held: an item of a grid or a slot is used.
     */
    private void pressSecondary()
    {
        if (inspected)
        {
            hideTooltip();
        }
        final Item item = target.getItem();
        if (held.get() == null && item != null)
        {
            listener.onItemUsed(target.getPanel(), item);
        }
    }

    /**
     * Handles a primary press with nothing held in the inspect mode: hides the description shown, then shows the one
     * of the item pressed if it is another item, or presses the button there.
     */
    private void inspectPress()
    {
        Item shown = null;
        if (inspected)
        {
            shown = tooltip.getItem();
            hideTooltip();
        }
        final Item item = target.getItem();
        if (item != null && item != shown)
        {
            tooltip.show(target.getPanel(), item, describer, pointerX, pointerY);
            inspected = true;
            inspectedInventory = item.getInventory();
            inspectedEquipment = item.getEquipment();
        }
        else if (target.getKind() == PointerTarget.BUTTON)
        {
            listener.onButtonPressed(target.getPanel(), target.getId());
        }
    }

    /**
     * Updates the tooltip after a step: keeps the description inspected while its item stays where it was and its
     * panel visible, else shows the description of the item under the pointer when nothing is held and the inspect
     * mode is off.
     */
    private void updateTooltip()
    {
        if (inspected)
        {
            final Item item = tooltip.getItem();
            final InventoryPanel panel = tooltip.getPanel();
            if (isInPlace(item) && panel.isVisible() && indexOf(panel) >= 0)
            {
                tooltip.show(panel, item, describer, tooltip.getX(), tooltip.getY());
            }
            else
            {
                hideTooltip();
            }
        }
        else if (!inspect && held.get() == null && target.getItem() != null)
        {
            tooltip.show(target.getPanel(), target.getItem(), describer, pointerX, pointerY);
        }
        else
        {
            tooltip.hide();
        }
    }

    /**
     * Tells whether the item inspected is where it was pressed.
     *
     * @param item The item inspected.
     * @return {@code true} if it is in the same inventory, or in the same equipment, as when it was pressed.
     */
    private boolean isInPlace(Item item)
    {
        return item.getInventory() == inspectedInventory && item.getEquipment() == inspectedEquipment;
    }

    /**
     * Hides the tooltip and ends the inspection.
     */
    private void hideTooltip()
    {
        tooltip.hide();
        inspected = false;
        inspectedInventory = null;
        inspectedEquipment = null;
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
            icon = ordered.get(i).getImage(definition);
        }
        if (icon == null)
        {
            throw new IllegalStateException("Icon not acquired by a panel: "
                                            + definition.getIcon().key()
                                            + " of item "
                                            + definition.getId());
        }
        return icon;
    }
}
