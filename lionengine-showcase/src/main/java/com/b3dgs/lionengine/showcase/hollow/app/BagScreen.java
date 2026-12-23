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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemDescriber;
import com.b3dgs.lionengine.inventory.ui.InventoryPanel;
import com.b3dgs.lionengine.inventory.ui.InventoryUi;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Events;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.ui.UiInput;

/**
 * The inventory screen of the soldier, played with the mouse or by touch: the backpack with the things worn, the belt
 * of flasks and the button of the bag.
 *
 * <p>
 * The belt and the button are always shown; the backpack opens and closes with the button, its own close button or
 * the bag key. A press takes a thing and another one puts it down, in a cell, on a slot that accepts it, or outside
 * the panels, which throws it on the ground toward the pointer. The secondary button uses a thing: a flask is drunk,
 * a thing of the backpack is worn and a thing worn goes back to the backpack. The belt keys drink the flask of a cell.
 * A press the screen took is not a swing: the pointer swings again only once its button was released.
 * </p>
 *
 * <p>
 * Played by touch (ADR-0184), the finger that aims is the pointer, read through {@link TouchGesture}: a tap takes,
 * puts, throws or presses a button, a long press uses, a finger moved carries a thing; the information button of
 * {@link TouchPad}, shown while the backpack is open, switches the inspect mode of the screen, in which a tap shows the
 * description of a thing, and the split button under it switches the split, in which a tap takes half of a stack.
 * Closing the backpack ends both modes.
 * </p>
 */
final class BagScreen
{
    /** Layer of the first panel; the screen uses this layer and the three above. */
    static final int LAYER = 11;

    /** Left edge of the backpack panel, in pixels. */
    private static final int BACKPACK_X = 414;
    /** Top edge of the backpack panel, in pixels. */
    private static final int BACKPACK_Y = 24;
    /** Left edge of the belt panel, in pixels. */
    private static final int BELT_X = 264;
    /** Top edge of the belt panel, in pixels. */
    private static final int BELT_Y = 316;
    /** Left edge of the bag button, in pixels. */
    private static final int BAG_X = 604;
    /** Top edge of the bag button, in pixels. */
    private static final int BAG_Y = 326;

    /** The screen of the engine. */
    private final InventoryUi ui;
    /** The input of the screen, filled at each step. */
    private final UiInput input = new UiInput();
    /** What the screen asks of the game. */
    private final BagActions actions = new BagActions();
    /** The finger that aims, when played by touch. */
    private final TouchGesture gesture = new TouchGesture();
    /** The backpack panel. */
    private final InventoryPanel backpack;
    /** The belt panel. */
    private final InventoryPanel belt;
    /** The catalog of the items. */
    private final ItemCatalog catalog;
    /** The texts of the game, in the language of the player. */
    private final GameStrings strings;
    /** The revision of the texts of the tooltip, {@code -1} before the first hunt. */
    private int revision = -1;
    /** The hunt whose bag is shown. */
    private Stage stage;
    /** {@code true} while the pointer button, pressed on the screen, is still down. */
    private boolean latched;
    /** {@code true} while the split of a stack is on, by touch. */
    private boolean split;
    /** Events of the screen not taken yet. */
    private int events;

    /**
     * Creates the screen, the backpack closed.
     *
     * @param wares The wares, which hold the panels.
     * @param strings The texts of the game, in which the tooltip describes the items.
     */
    BagScreen(Wares wares, GameStrings strings)
    {
        catalog = wares.getCatalog();
        this.strings = strings;
        backpack = wares.getBackpackPanel();
        belt = wares.getBeltPanel();
        final InventoryPanel button = wares.getBagPanel();
        backpack.setPosition(BACKPACK_X, BACKPACK_Y);
        belt.setPosition(BELT_X, BELT_Y);
        button.setPosition(BAG_X, BAG_Y);
        backpack.setVisible(false);
        ui = wares.createScreen(actions);
        ui.add(backpack);
        ui.add(belt);
        ui.add(button);
    }

    /**
     * Shows the bag of a new hunt, the backpack closed, the tooltip in the language of the player.
     *
     * @param hunt The hunt.
     */
    void bind(Stage hunt)
    {
        ui.cancel();
        if (revision != strings.getRevision())
        {
            revision = strings.getRevision();
            ui.setDescriber(ItemDescriber.createDefault(catalog, new ItemStrings(strings)));
        }
        stage = hunt;
        actions.bind(hunt);
        final Bag bag = hunt.getBag();
        backpack.bind(Bag.BACKPACK_GRID, bag.getBackpack());
        backpack.bind(bag.getEquipment());
        belt.bind(Bag.BELT_GRID, bag.getBelt());
        backpack.setVisible(false);
        ui.setInspect(false);
        split = false;
        gesture.reset();
        latched = false;
        events = 0;
    }

    /**
     * Handles the pointer and the keys of the screen for a step.
     *
     * @param controls The controls.
     * @param worldX The horizontal coordinate of the pointer in the world, in meters.
     * @param worldY The vertical coordinate of the pointer in the world, in meters.
     * @param seconds The step, in seconds.
     * @return {@code true} if the pointer button belongs to the screen, {@code false} if the hunt may swing with it.
     */
    boolean update(Controls controls, double worldX, double worldY, double seconds)
    {
        actions.aim(worldX, worldY);
        final boolean over;
        if (controls.isTouch())
        {
            over = updateTouch(controls, seconds);
        }
        else
        {
            input.setPointer(controls.getPointerX(), controls.getPointerY(), controls.isPointerInside(), true);
            input.setPrimary(controls.wasPointerPressed(), controls.isPointerDown(), false);
            input.setSecondaryPressed(controls.wasUse());
            over = ui.update(input, controls.isSplit());
        }
        final int taken = actions.take();
        if (controls.wasBag() || (taken & BagActions.TOGGLE) != 0)
        {
            toggle();
        }
        switchModes(controls.getTouch());
        final int cell = controls.getBelt();
        if (cell >= 0)
        {
            stage.use(stage.getBag().getBeltItem(cell));
        }
        final boolean busy = over || (taken & BagActions.TOSSED) != 0;
        latched = controls.isPointerDown() && (latched || busy);
        return busy || latched;
    }

    /**
     * Updates the screen with the finger that aims, when played by touch.
     *
     * @param controls The controls.
     * @param seconds The step, in seconds.
     * @return {@code true} if the finger belongs to the screen.
     */
    private boolean updateTouch(Controls controls, double seconds)
    {
        gesture.step(controls, ui.getHeld() != null, seconds);
        input.setPointer(gesture.getX(), gesture.getY(), gesture.isInside(), false);
        input.setPrimary(gesture.isPrimary(), controls.isPointerDown(), false);
        input.setSecondaryPressed(gesture.isSecondary());
        final boolean over = ui.update(input, split);
        gesture.settle(over, ui.getHeld() != null);
        return over || gesture.isScreen();
    }

    /**
     * Switches the inspect and split modes with the buttons of the touch play, and shows or hides them.
     *
     * @param touch The buttons.
     */
    private void switchModes(TouchPad touch)
    {
        if (touch.wasInfo())
        {
            ui.setInspect(!ui.isInspect());
        }
        if (touch.wasSplit())
        {
            split = !split;
        }
        touch.setInfoShown(backpack.isVisible());
    }

    /**
     * Opens the backpack, or closes it and puts back what the pointer holds.
     */
    private void toggle()
    {
        if (backpack.isVisible())
        {
            close();
        }
        else
        {
            backpack.setVisible(true);
            events |= Events.OPEN;
        }
    }

    /**
     * Closes the backpack and puts back what the pointer holds.
     *
     * @return {@code true} if it was open.
     */
    boolean close()
    {
        final boolean open = backpack.isVisible();
        if (open)
        {
            ui.cancel();
            ui.setInspect(false);
            split = false;
            backpack.setVisible(false);
            events |= Events.CLOSE;
        }
        return open;
    }

    /**
     * Draws the screen.
     *
     * @param commands The command buffer.
     */
    void render(CommandBuffer commands)
    {
        ui.render(commands, Game.WIDTH, Game.HEIGHT, LAYER);
    }

    /**
     * Takes the events of the screen.
     *
     * @return The {@link Events} flags raised since the last call: {@link Events#OPEN}, {@link Events#CLOSE}.
     */
    int takeEvents()
    {
        final int taken = events;
        events = 0;
        return taken;
    }

    /**
     * Tells whether the backpack is open.
     *
     * @return {@code true} if open.
     */
    boolean isOpen()
    {
        return backpack.isVisible();
    }

    /**
     * Tells whether the split of a stack is on, by touch.
     *
     * @return {@code true} while a primary press picks half of a stack.
     */
    boolean isSplit()
    {
        return split;
    }

    /**
     * Returns the screen of the engine.
     *
     * @return The screen.
     */
    InventoryUi getUi()
    {
        return ui;
    }
}
