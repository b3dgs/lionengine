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

import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ui.InventoryPanel;
import com.b3dgs.lionengine.inventory.ui.InventoryUi;
import com.b3dgs.lionengine.inventory.ui.InventoryUiListener;

/**
 * The actions of the {@link InventoryScene}, the listener of its screen: the buttons, the backpack opened and closed,
 * the pouch used and the items thrown away (ADR-0179 decision 6).
 */
final class InventoryActions implements InventoryUiListener
{
    /** Id of the grid area of the pouch. */
    static final String POUCH_GRID = "pouch";

    /** The backpack, sorted by its button. */
    private final Inventory backpack;
    /** The backpack panel. */
    private final InventoryPanel backpackPanel;
    /** The pouch panel. */
    private final InventoryPanel pouchPanel;
    /** The screen, whose held item a closing puts back. */
    private InventoryUi ui;
    /** The pouch whose content the pouch panel shows, {@code null} while it is closed. */
    private Item pouch;
    /** Number of items thrown away. */
    private int count;

    /**
     * Creates the actions; the screen is attached once created with them.
     *
     * @param backpack The backpack, sorted by its button.
     * @param backpackPanel The backpack panel.
     * @param pouchPanel The pouch panel, hidden.
     */
    InventoryActions(Inventory backpack, InventoryPanel backpackPanel, InventoryPanel pouchPanel)
    {
        super();

        this.backpack = backpack;
        this.backpackPanel = backpackPanel;
        this.pouchPanel = pouchPanel;
    }

    /**
     * Attaches the screen created with these actions as its listener.
     *
     * @param ui The screen.
     */
    void attach(InventoryUi ui)
    {
        this.ui = ui;
    }

    /**
     * Returns the pouch whose content is shown.
     *
     * @return The pouch, {@code null} while the pouch panel is closed.
     */
    Item getPouch()
    {
        return pouch;
    }

    /**
     * Returns the number of items thrown away.
     *
     * @return The number of items pressed outside the panels.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Opens the backpack panel, or closes it with the pouch panel.
     */
    void toggleBackpack()
    {
        if (backpackPanel.isVisible())
        {
            closeBackpack();
        }
        else
        {
            backpackPanel.setVisible(true);
        }
    }

    @Override
    public void onButtonPressed(InventoryPanel panel, String button)
    {
        if (InventoryScene.BACKPACK_BUTTON.equals(button))
        {
            toggleBackpack();
        }
        else if (InventoryScene.SORT_BUTTON.equals(button))
        {
            backpack.sort();
        }
        else if (InventoryScene.CLOSE_BUTTON.equals(button))
        {
            closeBackpack();
        }
    }

    @Override
    public void onItemUsed(InventoryPanel panel, Item item)
    {
        if (item.getDefinition().isContainer())
        {
            usePouch(item);
        }
    }

    @Override
    public boolean onItemOffered(Item item)
    {
        if (item == pouch)
        {
            closePouch();
        }
        count++;
        return true;
    }

    /**
     * Closes the backpack panel and the pouch panel, and puts the item held back where it came from.
     */
    private void closeBackpack()
    {
        ui.cancel();
        backpackPanel.setVisible(false);
        closePouch();
    }

    /**
     * Opens the panel of a pouch beside the backpack, or closes it if it shows that pouch.
     *
     * @param used The pouch used.
     */
    private void usePouch(Item used)
    {
        if (pouch == used)
        {
            closePouch();
        }
        else
        {
            pouchPanel.bind(POUCH_GRID, used.getContent());
            pouchPanel.setVisible(true);
            pouch = used;
        }
    }

    /**
     * Closes the pouch panel.
     */
    private void closePouch()
    {
        pouchPanel.setVisible(false);
        pouch = null;
    }
}
