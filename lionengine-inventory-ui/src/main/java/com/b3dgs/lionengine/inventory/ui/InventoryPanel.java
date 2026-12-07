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

import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A {@link PanelLayout} placed on the frame, showing the inventories bound to its grid areas and the equipment bound to
 * its slot areas, drawn as render commands (REQ-INV-011, REQ-INV-012, ADR-0171 decisions 4 and 7, ADR-0177, ADR-0178).
 *
 * <p>
 * Position: the top-left corner of the panel, in pixels of the logical frame relative to the viewport, Y down,
 * {@code (0, 0)} until {@link #setPosition(int, int)}; every area is drawn relative to it. A grid area shows the
 * inventory bound to it with {@link #bind(String, Inventory)}, whose columns and rows must fit in the panel, and an
 * unbound grid area draws nothing; the slot areas show the items of the equipment bound with {@link #bind(Equipment)},
 * whose slot of each slot area's id must exist. A panel is visible when created; a hidden one draws nothing (and, from
 * the screen of the interface, takes no press). How a panel opens (a shortcut, a button of another panel, always
 * visible) is the game's choice.
 * </p>
 *
 * <p>
 * Drawing ({@link #render(CommandBuffer, int)}): every command of the panel goes to the layer given, in this order,
 * which the backend keeps within a layer: the background image over the whole panel; the cell image in each cell of
 * each bound grid area, row by row; the icon of each item of each bound grid area, in the order of the items, over its
 * rectangle of cells; the count of each stack of more than one, in the font of the style, its right edge on the right
 * edge of the rectangle of cells and its bottom on its bottom edge; then the icon of each equipped item, at its own
 * size, centered in its slot area (the left and top edges rounded down). A background or cell image is scaled to its
 * rectangle when its size differs, and so is an icon in a grid: its source rectangle is the one of its definition
 * ({@link ItemDefinition#hasIconArea()}), or the whole image. The counts take the colors of the glyphs of the font.
 * Drawing a frame allocates nothing (ADR-0019) once the command buffer fits it.
 * </p>
 *
 * <p>
 * Images: the panel acquires from the {@link ImageCache}, when it is created, the background, the cell images, the
 * icon of each item definition given, each key once, and an image of one opaque white pixel, which the highlight of
 * the {@link InventoryUi} scales and tints (ADR-0178); it releases them at {@link #close()}, called by the scene that
 * created it (twice is harmless). The white pixel is an image the panel adds to the cache, derived from the key
 * {@code lionengine/inventory-ui/white-pixel} with the discriminator {@code white} (no resource is read), or acquires
 * when another panel of the cache added it. It draws only items whose icon it acquired. The font of the style stays
 * owned by the game. Runtime thread only, the thread of the cache.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryPanel implements AutoCloseable
{
    /** Capacity of the text of a count: the digits of the largest {@code int}. */
    private static final int COUNT_CAPACITY = 10;
    /** Message of a use after the close. */
    private static final String ERROR_CLOSED = "Inventory panel is closed";
    /** End of the message of a {@code null} argument. */
    private static final String ERROR_NULL = " must not be null";
    /** Start of the message of an unknown grid area. */
    private static final String ERROR_GRID = "No grid area: ";
    /** Name of the commands, for the messages. */
    private static final String NAME_COMMANDS = "Commands";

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

    /**
     * Checks that a list and its elements are not {@code null}.
     *
     * @param definitions The list.
     * @throws IllegalArgumentException If the list or one of its elements is {@code null}.
     */
    private static void checkDefinitions(List<ItemDefinition> definitions)
    {
        checkNotNull(definitions, "Definitions");
        final int count = definitions.size();
        for (int i = 0; i < count; i++)
        {
            checkNotNull(definitions.get(i), "Definition");
        }
    }

    /**
     * Returns the width of the source rectangle of an icon.
     *
     * @param definition The definition of the item.
     * @param image The icon image.
     * @return The width, in pixels.
     */
    static int sourceWidth(ItemDefinition definition, Image image)
    {
        final int width;
        if (definition.hasIconArea())
        {
            width = definition.getIconWidth();
        }
        else
        {
            width = image.getWidth();
        }
        return width;
    }

    /**
     * Returns the height of the source rectangle of an icon.
     *
     * @param definition The definition of the item.
     * @param image The icon image.
     * @return The height, in pixels.
     */
    static int sourceHeight(ItemDefinition definition, Image image)
    {
        final int height;
        if (definition.hasIconArea())
        {
            height = definition.getIconHeight();
        }
        else
        {
            height = image.getHeight();
        }
        return height;
    }

    /**
     * Adds the command of an icon with its source rectangle, to be completed by the caller.
     *
     * @param commands The command buffer.
     * @param definition The definition of the item.
     * @param image The icon image.
     * @return The command buffer, its last entry the icon.
     */
    static CommandBuffer addIcon(CommandBuffer commands, ItemDefinition definition, Image image)
    {
        final CommandBuffer entry;
        if (definition.hasIconArea())
        {
            entry = commands.add(image.getTexture(),
                                 image.getTextureX() + definition.getIconX(),
                                 image.getTextureY() + definition.getIconY(),
                                 definition.getIconWidth(),
                                 definition.getIconHeight());
        }
        else
        {
            entry = commands.add(image.getTexture(),
                                 image.getTextureX(),
                                 image.getTextureY(),
                                 image.getWidth(),
                                 image.getHeight());
        }
        return entry;
    }

    /**
     * Adds the command of a whole image scaled to a rectangle.
     *
     * @param commands The command buffer.
     * @param image The image.
     * @param left The left edge of the rectangle, in pixels of the frame.
     * @param top The top edge of the rectangle, in pixels of the frame.
     * @param width The width of the rectangle, in pixels.
     * @param height The height of the rectangle, in pixels.
     * @param layer The layer.
     */
    private static void addStretched(CommandBuffer commands,
                                     Image image,
                                     int left,
                                     int top,
                                     int width,
                                     int height,
                                     int layer)
    {
        final int sourceWidth = image.getWidth();
        final int sourceHeight = image.getHeight();
        final double scaleX = (double) width / sourceWidth;
        final double scaleY = (double) height / sourceHeight;
        commands.add(image.getTexture(), image.getTextureX(), image.getTextureY(), sourceWidth, sourceHeight)
                .position((float) left, (float) top)
                .scale((float) scaleX, (float) scaleY)
                .layer(layer);
    }

    /** The layout. */
    private final PanelLayout layout;
    /** The style. */
    private final UiStyle style;
    /** The images acquired, released at the close. */
    private final PanelImages images;
    /** The inventory bound to each grid area, by index of the area, {@code null} if none. */
    private final Inventory[] inventories;
    /** The text of a count, reused. */
    private final StringBuilder count = new StringBuilder(COUNT_CAPACITY);
    /** The equipment bound to the slot areas, {@code null} if none. */
    private Equipment equipment;
    /** The left edge of the panel, in pixels of the frame. */
    private int x;
    /** The top edge of the panel, in pixels of the frame. */
    private int y;
    /** {@code true} while visible. */
    private boolean visible = true;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a visible panel at {@code (0, 0)} with nothing bound, and acquires its images: the background, the cell
     * images and the icon of each item definition given.
     *
     * @param layout The layout (never {@code null}).
     * @param style The style, giving the font of the counts (never {@code null}).
     * @param definitions The definitions of the items the panel may show, usually those of the catalog of the game
     *            ({@link com.b3dgs.lionengine.inventory.ItemCatalog#getDefinitions()}); their icons are acquired (never
     *            {@code null}, no element {@code null}).
     * @param cache The cache the images are acquired from (never {@code null}).
     * @throws IllegalArgumentException If an argument or a definition is {@code null}, or an image key is not a valid
     *             resource key.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     * @throws IllegalStateException If an image would exceed the limit of the cache, or if called on another thread
     *             than the owner of the cache. On every failure the images already acquired are released.
     */
    public InventoryPanel(PanelLayout layout, UiStyle style, List<ItemDefinition> definitions, ImageCache cache)
    {
        super();

        checkNotNull(layout, "Layout");
        checkNotNull(style, "Style");
        checkDefinitions(definitions);
        checkNotNull(cache, "Cache");
        this.layout = layout;
        this.style = style;
        inventories = new Inventory[layout.grids().size()];
        images = new PanelImages(cache, layout, definitions);
    }

    /**
     * Returns the layout.
     *
     * @return The layout.
     */
    public PanelLayout getLayout()
    {
        return layout;
    }

    /**
     * Returns the style.
     *
     * @return The style.
     */
    public UiStyle getStyle()
    {
        return style;
    }

    /**
     * Returns the left edge of the panel.
     *
     * @return The left edge, in pixels of the logical frame relative to the viewport, {@code 0} by default.
     */
    public int getX()
    {
        return x;
    }

    /**
     * Returns the top edge of the panel.
     *
     * @return The top edge, in pixels of the logical frame relative to the viewport, Y down, {@code 0} by default.
     */
    public int getY()
    {
        return y;
    }

    /**
     * Places the top-left corner of the panel; a panel partly outside the frame is drawn clipped.
     *
     * @param x The left edge, in pixels of the logical frame relative to the viewport.
     * @param y The top edge, in pixels of the logical frame relative to the viewport, Y down.
     */
    public void setPosition(int x, int y)
    {
        this.x = x;
        this.y = y;
    }

    /**
     * Tells whether the panel is visible.
     *
     * @return {@code true} if visible, the state of a new panel.
     */
    public boolean isVisible()
    {
        return visible;
    }

    /**
     * Shows or hides the panel: a hidden panel draws nothing.
     *
     * @param visible {@code true} to show it, {@code false} to hide it.
     */
    public void setVisible(boolean visible)
    {
        this.visible = visible;
    }

    /**
     * Binds an inventory to a grid area, replacing the one bound before.
     *
     * @param gridId The id of a grid area of the layout (never {@code null}).
     * @param inventory The inventory, whose columns and rows of cells must fit in the panel from the first cell of the
     *            area (never {@code null}); it stays owned by the game.
     * @throws IllegalArgumentException If an argument is {@code null}, the layout has no grid area of that id, or the
     *             grid does not fit in the panel; nothing changes then.
     * @throws IllegalStateException If the panel is closed.
     */
    public void bind(String gridId, Inventory inventory)
    {
        checkOpen();
        checkNotNull(inventory, "Inventory");
        final int index = indexOf(gridId);
        final GridArea grid = layout.grids().get(index);
        final boolean fits = (long) inventory.getColumns() * grid.cellWidth() <= layout.width() - grid.x()
                             && (long) inventory.getRows() * grid.cellHeight() <= layout.height() - grid.y();
        if (!fits)
        {
            throw new IllegalArgumentException("Grid does not fit in the panel: "
                                               + gridId
                                               + ", "
                                               + inventory.getColumns()
                                               + " by "
                                               + inventory.getRows()
                                               + " cells");
        }
        inventories[index] = inventory;
    }

    /**
     * Returns the inventory bound to a grid area.
     *
     * @param gridId The id of a grid area of the layout (never {@code null}).
     * @return The inventory, {@code null} if none is bound.
     * @throws IllegalArgumentException If the id is {@code null} or the layout has no grid area of that id.
     */
    public Inventory getInventory(String gridId)
    {
        return inventories[indexOf(gridId)];
    }

    /**
     * Binds an equipment to the slot areas, replacing the one bound before: each slot area shows the item of the slot
     * of its id. The equipment may have other slots, not shown by this panel.
     *
     * @param equipment The equipment, with a slot named like each slot area (never {@code null}); it stays owned by
     *            the game.
     * @throws IllegalArgumentException If the equipment is {@code null} or lacks the slot of a slot area; nothing
     *             changes then.
     * @throws IllegalStateException If the panel is closed.
     */
    public void bind(Equipment equipment)
    {
        checkOpen();
        checkNotNull(equipment, "Equipment");
        final List<PanelArea> slots = layout.slots();
        final int slotCount = slots.size();
        for (int i = 0; i < slotCount; i++)
        {
            final String id = slots.get(i).id();
            if (!equipment.getSlots().contains(id))
            {
                throw new IllegalArgumentException("No equipment slot for the slot area: " + id);
            }
        }
        this.equipment = equipment;
    }

    /**
     * Returns the equipment bound to the slot areas.
     *
     * @return The equipment, {@code null} if none is bound.
     */
    public Equipment getEquipment()
    {
        return equipment;
    }

    /**
     * Adds the render commands of the panel, all on one layer, in the order of the class documentation; nothing for a
     * hidden panel. Allocates nothing.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param layer The layer of every command of the panel; a game draws its panels on layers above its own.
     * @throws IllegalArgumentException If the buffer is {@code null}.
     * @throws IllegalStateException If the panel is closed, the font of the style is released, or an item to draw has
     *             an icon the panel did not acquire (its definition was not given at the creation); nothing is added
     *             then.
     */
    public void render(CommandBuffer commands, int layer)
    {
        checkOpen();
        checkNotNull(commands, NAME_COMMANDS);
        if (visible)
        {
            checkDrawable();
            if (layout.hasBackground())
            {
                addStretched(commands,
                             images.get(layout.background()),
                             x,
                             y,
                             layout.width(),
                             layout.height(),
                             layer);
            }
            final List<GridArea> grids = layout.grids();
            final int gridCount = grids.size();
            for (int i = 0; i < gridCount; i++)
            {
                renderCells(commands, grids.get(i), inventories[i], layer);
            }
            for (int i = 0; i < gridCount; i++)
            {
                renderIcons(commands, grids.get(i), inventories[i], layer);
            }
            renderCounts(commands, layer);
            renderSlots(commands, layer);
        }
    }

    /**
     * Returns the inventory bound to a grid area, for the screen.
     *
     * @param index The index of the grid area in the layout.
     * @return The inventory, {@code null} if none is bound.
     */
    Inventory getInventory(int index)
    {
        return inventories[index];
    }

    /**
     * Returns an image the panel acquired, for the held item of the screen. Allocates nothing.
     *
     * @param key The resource key of the image.
     * @return The image, {@code null} if the panel did not acquire it or is closed.
     */
    Image getImage(String key)
    {
        return images.get(key);
    }

    /**
     * Returns the white-pixel texture of the panel, for the highlight of the screen.
     *
     * @return The texture of one opaque white pixel.
     * @throws IllegalStateException If the panel is closed.
     */
    int getWhiteTexture()
    {
        checkOpen();
        return images.getWhite().getTexture();
    }

    /**
     * Releases the images of the panel. Idempotent; the panel cannot be drawn or bound afterwards.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            images.release();
            closed = true;
        }
    }

    /**
     * Returns the index of a grid area.
     *
     * @param gridId The id of the area.
     * @return The index in the grid areas of the layout.
     * @throws IllegalArgumentException If the id is {@code null} or the layout has no grid area of that id.
     */
    private int indexOf(String gridId)
    {
        checkNotNull(gridId, "Grid id");
        final List<GridArea> grids = layout.grids();
        final int gridCount = grids.size();
        int index = -1;
        for (int i = 0; i < gridCount && index < 0; i++)
        {
            if (grids.get(i).id().equals(gridId))
            {
                index = i;
            }
        }
        if (index < 0)
        {
            throw new IllegalArgumentException(ERROR_GRID + gridId);
        }
        return index;
    }

    /**
     * Checks that the font can be drawn and that the panel acquired the icon of every item it draws.
     *
     * @throws IllegalStateException If the image of the font is released or an item has an icon the panel did not
     *             acquire.
     */
    private void checkDrawable()
    {
        if (style.getFont().getSheet().getImage().isReleased())
        {
            throw new IllegalStateException("Font image released: " + style.getFont().getSheet().getId());
        }
        for (int i = 0; i < inventories.length; i++)
        {
            if (inventories[i] != null)
            {
                final List<Item> items = inventories[i].getItems();
                final int itemCount = items.size();
                for (int j = 0; j < itemCount; j++)
                {
                    checkIcon(items.get(j));
                }
            }
        }
        if (equipment != null)
        {
            final List<PanelArea> slots = layout.slots();
            final int slotCount = slots.size();
            for (int i = 0; i < slotCount; i++)
            {
                checkIcon(equipment.getItem(slots.get(i).id()));
            }
        }
    }

    /**
     * Checks that the panel acquired the icon of an item.
     *
     * @param item The item, {@code null} for none.
     * @throws IllegalStateException If the item has an icon the panel did not acquire.
     */
    private void checkIcon(Item item)
    {
        if (item != null && images.get(item.getDefinition().getIcon()) == null)
        {
            throw new IllegalStateException("Icon not acquired by the panel: "
                                            + item.getDefinition().getIcon()
                                            + " of item "
                                            + item.getDefinition().getId());
        }
    }

    /**
     * Adds the cell images of a grid area.
     *
     * @param commands The command buffer.
     * @param grid The grid area.
     * @param inventory The inventory bound to it, {@code null} for none.
     * @param layer The layer.
     */
    private void renderCells(CommandBuffer commands, GridArea grid, Inventory inventory, int layer)
    {
        if (inventory != null && grid.hasCell())
        {
            final Image cell = images.get(grid.cell());
            final int columns = inventory.getColumns();
            final int rows = inventory.getRows();
            for (int row = 0; row < rows; row++)
            {
                final int top = y + grid.y() + row * grid.cellHeight();
                for (int column = 0; column < columns; column++)
                {
                    final int left = x + grid.x() + column * grid.cellWidth();
                    addStretched(commands, cell, left, top, grid.cellWidth(), grid.cellHeight(), layer);
                }
            }
        }
    }

    /**
     * Adds the icons of the items of a grid area, each scaled to its rectangle of cells.
     *
     * @param commands The command buffer.
     * @param grid The grid area.
     * @param inventory The inventory bound to it, {@code null} for none.
     * @param layer The layer.
     */
    private void renderIcons(CommandBuffer commands, GridArea grid, Inventory inventory, int layer)
    {
        if (inventory != null)
        {
            final List<Item> items = inventory.getItems();
            final int itemCount = items.size();
            for (int i = 0; i < itemCount; i++)
            {
                final Item item = items.get(i);
                final ItemDefinition definition = item.getDefinition();
                final Image icon = images.get(definition.getIcon());
                final int left = x + grid.x() + item.getColumn() * grid.cellWidth();
                final int top = y + grid.y() + item.getRow() * grid.cellHeight();
                final int width = definition.getWidth() * grid.cellWidth();
                final int height = definition.getHeight() * grid.cellHeight();
                final double scaleX = (double) width / sourceWidth(definition, icon);
                final double scaleY = (double) height / sourceHeight(definition, icon);
                addIcon(commands, definition, icon).position((float) left, (float) top)
                                                   .scale((float) scaleX, (float) scaleY)
                                                   .layer(layer);
            }
        }
    }

    /**
     * Adds the counts of the stacks of more than one of every bound grid area, with the font of the style on the layer
     * given; the layer of the font is restored afterwards.
     *
     * @param commands The command buffer.
     * @param layer The layer.
     */
    private void renderCounts(CommandBuffer commands, int layer)
    {
        final BitmapFont font = style.getFont();
        final int previous = font.getLayer();
        font.setLayer(layer);
        final List<GridArea> grids = layout.grids();
        for (int i = 0; i < inventories.length; i++)
        {
            if (inventories[i] != null)
            {
                renderCounts(commands, font, grids.get(i), inventories[i]);
            }
        }
        font.setLayer(previous);
    }

    /**
     * Adds the counts of the stacks of more than one of a grid area.
     *
     * @param commands The command buffer.
     * @param font The font, on the layer of the panel.
     * @param grid The grid area.
     * @param inventory The inventory bound to it.
     */
    private void renderCounts(CommandBuffer commands, BitmapFont font, GridArea grid, Inventory inventory)
    {
        final int scale = style.getScale();
        final int lineHeight = font.getLineHeight() * scale;
        final List<Item> items = inventory.getItems();
        final int itemCount = items.size();
        for (int i = 0; i < itemCount; i++)
        {
            final Item item = items.get(i);
            if (item.getCount() > 1)
            {
                final ItemDefinition definition = item.getDefinition();
                final int right = x + grid.x() + (item.getColumn() + definition.getWidth()) * grid.cellWidth();
                final int bottom = y + grid.y() + (item.getRow() + definition.getHeight()) * grid.cellHeight();
                final int top = bottom - lineHeight;
                count.setLength(0);
                count.append(item.getCount());
                font.draw(commands, count, right, top, TextAlign.RIGHT, scale, CommandBuffer.NO_TINT);
            }
        }
    }

    /**
     * Adds the icons of the equipped items, each at its own size centered in its slot area.
     *
     * @param commands The command buffer.
     * @param layer The layer.
     */
    private void renderSlots(CommandBuffer commands, int layer)
    {
        if (equipment != null)
        {
            final List<PanelArea> slots = layout.slots();
            final int slotCount = slots.size();
            for (int i = 0; i < slotCount; i++)
            {
                final PanelArea slot = slots.get(i);
                final Item item = equipment.getItem(slot.id());
                if (item != null)
                {
                    final ItemDefinition definition = item.getDefinition();
                    final Image icon = images.get(definition.getIcon());
                    final int left = x + slot.x() + Math.floorDiv(slot.width() - sourceWidth(definition, icon), 2);
                    final int top = y + slot.y() + Math.floorDiv(slot.height() - sourceHeight(definition, icon), 2);
                    addIcon(commands, definition, icon).position((float) left, (float) top).layer(layer);
                }
            }
        }
    }

    /**
     * Checks that the panel is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
