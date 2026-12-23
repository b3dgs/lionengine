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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ui.InventoryPanel;
import com.b3dgs.lionengine.inventory.ui.InventoryStyle;
import com.b3dgs.lionengine.inventory.ui.InventoryUi;
import com.b3dgs.lionengine.inventory.ui.PanelLayoutLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.ui.UiInput;

/**
 * Scene of an inventory screen played with the mouse: the reference content of {@code features/inventory.md} in a
 * frame of {@value #WIDTH} by {@value #HEIGHT} pixels (REQ-INV-013, REQ-INV-014, REQ-INV-015, REQ-DOC-001, ADR-0171,
 * ADR-0179, ADR-0477).
 *
 * <p>
 * A heads-up panel at the top-left has one button, {@value #BACKPACK_BUTTON}, that opens and closes the backpack
 * panel, as the key {@code I} does. The backpack panel ({@code inventory/backpack_panel.json}) has the 10 by 4 grid of
 * the reference backpack, the three equipment slots and the buttons {@value #SORT_BUTTON} and
 * {@value #CLOSE_BUTTON}. Using the belt pouch (a right click on it) opens its 4 by 2 content in a panel beside the
 * backpack, and closes it when used again. An item pressed outside the panels is thrown away: it is removed, and the
 * number of items thrown is written at the bottom-left. The description of the item under the pointer is shown in a
 * tooltip, with the default describer of the catalog. Closing the backpack puts the item held back where it came
 * from.
 * </p>
 *
 * <p>
 * The scene reads actions only (left button, right button, shift held for half a stack, the key {@code I}): the same
 * code runs with a touch screen, whose first finger is pointer {@code 0}. It advances its input state at each step,
 * fills one reusable {@link UiInput} from the actions with a {@link com.b3dgs.lionengine.ui.UiActions}, as a menu does,
 * adds the secondary press, then hands it to the {@link InventoryUi} of the screen. Its images are acquired when it
 * enters and released when it exits, on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryScene implements Scene
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 180;
    /** Layer of the first panel; the text of the thrown items is drawn below, on the layer {@code 0}. */
    public static final int LAYER = 1;
    /** Left edge of the heads-up panel. */
    public static final int HUD_X = 4;
    /** Top edge of the heads-up panel. */
    public static final int HUD_Y = 4;
    /** Left edge of the backpack panel. */
    public static final int BACKPACK_X = 36;
    /** Top edge of the backpack panel. */
    public static final int BACKPACK_Y = 14;
    /** Left edge of the pouch panel, beside the backpack. */
    public static final int POUCH_X = 220;
    /** Top edge of the pouch panel. */
    public static final int POUCH_Y = 14;
    /** Id of the button of the heads-up panel. */
    public static final String BACKPACK_BUTTON = "backpack";
    /** Id of the sort button of the backpack panel. */
    public static final String SORT_BUTTON = "sort";
    /** Id of the close button of the backpack panel. */
    public static final String CLOSE_BUTTON = "close";

    /** Id of the grid area of the backpack. */
    private static final String BACKPACK_GRID = InventoryPanelExample.BACKPACK;
    /** Label of the number of items thrown away. */
    private static final String THROWN = "Thrown: ";
    /** Capacity of the text of the thrown items. */
    private static final int TEXT_CAPACITY = 24;
    /** Left edge of the text of the thrown items. */
    private static final int TEXT_X = 4;
    /** Top edge of the text of the thrown items. */
    private static final int TEXT_Y = 170;

    /** Input of the scene. */
    private final InputState input;
    /** Resources holding the catalog and the layouts. */
    private final Resources resources;
    /** Image cache of the game. */
    private final ImageCache cache;
    /** Texture store of the render backend, for the fills of the screen. */
    private final TextureStore textures;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Input of the screen, filled at each step. */
    private final UiInput uiInput = new UiInput();
    /** Text of the thrown items, reused. */
    private final StringBuilder text = new StringBuilder(TEXT_CAPACITY);
    /** Style of the text: the default one, from its left edge in the colors of the font. */
    private final TextStyle textStyle = new TextStyle();
    /** Sheets of the font, acquired while the scene is active. */
    private SheetGroup sheets;
    /** The backpack. */
    private Inventory backpack;
    /** The equipment, bound to the slots of the backpack panel. */
    private Equipment equipment;
    /** The heads-up panel. */
    private InventoryPanel hud;
    /** The backpack panel. */
    private InventoryPanel backpackPanel;
    /** The pouch panel. */
    private InventoryPanel pouchPanel;
    /** The screen. */
    private InventoryUi ui;
    /** The actions of the screen, its listener. */
    private InventoryActions actions;

    /**
     * Creates the scene; its images are acquired when it enters.
     *
     * @param input The input of the scene, with the bindings of the demonstrator, advanced by the scene.
     * @param resources The resources holding the catalog, the panel layouts, the images and the font.
     * @param cache The image cache of the game, reading the images from the same resources.
     * @param textures The texture store of the render backend of the cache, for the fills of the screen.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     */
    public InventoryScene(InputState input,
                          Resources resources,
                          ImageCache cache,
                          TextureStore textures,
                          CommandBuffer commands)
    {
        super();

        this.input = input;
        this.resources = resources;
        this.cache = cache;
        this.textures = textures;
        this.commands = commands;
    }

    /**
     * Returns the backpack.
     *
     * @return The backpack, {@code null} before the scene enters.
     */
    public Inventory getBackpack()
    {
        return backpack;
    }

    /**
     * Returns the equipment.
     *
     * @return The equipment of the slots {@code weapon}, {@code shield} and {@code armor}.
     */
    public Equipment getEquipment()
    {
        return equipment;
    }

    /**
     * Returns the screen.
     *
     * @return The screen of the panels, {@code null} before the scene enters.
     */
    public InventoryUi getUi()
    {
        return ui;
    }

    /**
     * Tells whether the backpack panel is open.
     *
     * @return {@code true} if it is visible.
     */
    public boolean isBackpackOpen()
    {
        return backpackPanel.isVisible();
    }

    /**
     * Returns the pouch whose content is shown.
     *
     * @return The pouch, {@code null} while the pouch panel is closed.
     */
    public Item getOpenPouch()
    {
        return actions.getPouch();
    }

    /**
     * Returns the number of items thrown away.
     *
     * @return The number of items pressed outside the panels.
     */
    public int getThrown()
    {
        return actions.getCount();
    }

    /**
     * Loads the catalog and the layouts, fills the backpack and creates the panels: the heads-up panel and the
     * backpack panel visible, the pouch panel hidden.
     */
    @Override
    public void enter()
    {
        final ItemCatalog catalog = ItemCatalogExample.load(resources);
        final PanelLayoutLoader layouts = new PanelLayoutLoader(resources);
        sheets = new SheetGroup(cache);
        final InventoryStyle style = InventoryContent.createStyle(resources, sheets);
        backpack = InventoryContent.fill(catalog);
        equipment = PocketExample.createEquipment();
        hud = new InventoryPanel(layouts.load(InventoryContent.HUD_LAYOUT), style, catalog.getDefinitions(), cache);
        hud.setPosition(HUD_X, HUD_Y);
        backpackPanel = new InventoryPanel(layouts.load(InventoryPanelExample.LAYOUT),
                                           style,
                                           catalog.getDefinitions(),
                                           cache);
        backpackPanel.setPosition(BACKPACK_X, BACKPACK_Y);
        backpackPanel.bind(BACKPACK_GRID, backpack);
        backpackPanel.bind(equipment);
        pouchPanel = new InventoryPanel(layouts.load(InventoryContent.POUCH_LAYOUT),
                                        style,
                                        catalog.getDefinitions(),
                                        cache);
        pouchPanel.setPosition(POUCH_X, POUCH_Y);
        pouchPanel.setVisible(false);
        actions = new InventoryActions(backpack, backpackPanel, pouchPanel);
        ui = new InventoryUi(style, catalog, actions, cache, textures);
        actions.attach(ui);
        ui.add(hud);
        ui.add(backpackPanel);
        ui.add(pouchPanel);
    }

    @Override
    public void update(double stepSeconds)
    {
        input.advance();
        if (input.wasPressed(InventorySetup.TOGGLE))
        {
            actions.toggleBackpack();
        }
        InventorySetup.SCREEN.fill(input, uiInput, true);
        uiInput.setSecondaryPressed(input.wasPressed(InventorySetup.SECONDARY));
        ui.update(uiInput, input.isDown(InventorySetup.SPLIT));
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        ui.render(commands, WIDTH, HEIGHT, LAYER);
        text.setLength(0);
        text.append(THROWN).append(actions.getCount());
        final BitmapFont font = ui.getStyle().getTheme().getFont();
        font.draw(commands, text, TEXT_X, TEXT_Y, textStyle);
    }

    /**
     * Closes the screen and the panels and releases the font.
     */
    @Override
    public void exit()
    {
        if (ui != null)
        {
            ui.close();
        }
        close(pouchPanel);
        close(backpackPanel);
        close(hud);
        if (sheets != null)
        {
            sheets.release();
        }
    }

    /**
     * Closes a panel.
     *
     * @param panel The panel, {@code null} if it was not created.
     */
    private static void close(InventoryPanel panel)
    {
        if (panel != null)
        {
            panel.close();
        }
    }
}
