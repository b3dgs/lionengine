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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.showcase.hollow.Arm;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Tuning;

/**
 * Tests of what the soldier carries: the start of a hunt, where an item picked up goes, wearing and taking off, the
 * flasks spent, and what the weapon and the armor give the fight (REQ-DOC-001, REQ-INV-001, ADR-0183).
 */
final class BagTest
{
    /** Id of the iron sword. */
    private static final String IRON_SWORD = "iron_sword";
    /** Id of the battle axe. */
    private static final String BATTLE_AXE = "battle_axe";
    /** Id of the iron shield. */
    private static final String IRON_SHIELD = "iron_shield";
    /** Id of the chain mail. */
    private static final String CHAIN_MAIL = "chain_mail";
    /** Id of the iron helm. */
    private static final String IRON_HELM = "iron_helm";
    /** Id of the wooden shield. */
    private static final String WOODEN_SHIELD = "wooden_shield";
    /** Id of the old bone. */
    private static final String BONE = "bone";
    /** Id of the draught that gives endurance back. */
    private static final String DRAUGHT = "stamina_draught";
    /** Largest stack of a flask. */
    private static final int FLASKS = 5;
    /** Largest stack of bones. */
    private static final int BONES = 10;
    /** Largest stack of gold. */
    private static final int GOLDS = 999;
    /** Id of the short bow. */
    private static final String SHORT_BOW = "short_bow";
    /** Id of the crossbow. */
    private static final String CROSSBOW = "crossbow";
    /** Tolerance of the times, in seconds. */
    private static final double DELTA = 1.0e-9;
    /** Cells of the backpack. */
    private static final int CELLS = Tuning.BACKPACK_COLUMNS * Tuning.BACKPACK_ROWS;

    /** The assets, which hold the catalog. */
    private final Assets assets = LevelTest.load();
    /** The bag. */
    private final Bag bag = new Bag(assets.getWares().getCatalog());
    /** The backpack. */
    private final Inventory backpack = bag.getBackpack();

    /**
     * Creates the test.
     */
    BagTest()
    {
        super();
    }

    /**
     * Releases the assets.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * Fills cells of the backpack with full stacks of bones, so that no other thing fits in them.
     *
     * @param cells The cells filled.
     */
    private void fill(int cells)
    {
        for (int i = 0; i < cells; i++)
        {
            assertEquals(0, backpack.add(bag.create(BONE, BONES)));
        }
    }

    /**
     * Returns the item worn in a slot.
     *
     * @param slot The slot.
     * @return The item, {@code null} if the slot is empty.
     */
    private Item worn(String slot)
    {
        return bag.getEquipment().getItem(slot);
    }

    /**
     * A hunt starts with a rusty sword in hand and two health potions at the belt, and nothing else.
     */
    @Test
    void testStart()
    {
        assertEquals(Tuning.BACKPACK_COLUMNS, backpack.getColumns());
        assertEquals(Tuning.BACKPACK_ROWS, backpack.getRows());
        assertEquals(Tuning.BELT_CELLS, bag.getBelt().getColumns());
        assertEquals(1, bag.getBelt().getRows());
        assertEquals(Bag.RUSTY_SWORD, worn(Bag.WEAPON).getDefinition().getId());
        assertNull(worn(Bag.SHIELD));
        assertNull(worn(Bag.ARMOR));
        assertNull(worn(Bag.HEAD));
        assertEquals(Bag.HEALTH_POTION, bag.getBeltItem(0).getDefinition().getId());
        assertEquals(2, bag.getBeltItem(0).getCount());
        assertNull(bag.getBeltItem(1));
        assertTrue(backpack.getItems().isEmpty());
        assertEquals(0, bag.getGold());
        assertEquals(0, bag.getArmor());
    }

    /**
     * The weapon decides the damage of a blow and its effort, the bare hands decide them without one.
     */
    @Test
    void testFists()
    {
        assertEquals(12, bag.getDamage());
        assertEquals(10, bag.getEffort());

        bag.getEquipment().unequip(Bag.WEAPON);

        assertEquals(Tuning.FIST_DAMAGE, bag.getDamage());
        assertEquals(Tuning.FIST_EFFORT, bag.getEffort());
    }

    /**
     * The numbers of the attributes: the value rounded, or the value given without an item or without the attribute.
     */
    @Test
    void testNumber()
    {
        assertEquals(12, Bag.number(worn(Bag.WEAPON), Bag.DAMAGE, 0));
        assertEquals(7, Bag.number(null, Bag.DAMAGE, 7));
        assertEquals(7, Bag.number(worn(Bag.WEAPON), Bag.ARMOR, 7));
        assertEquals(40, Bag.number(bag.getBeltItem(0), Bag.HEAL, 0));
        assertEquals(0, Bag.number(bag.getBeltItem(0), Bag.VIGOR, 0));
    }

    /**
     * The categories worn are the weapons, the shields, the armors and the helms.
     */
    @Test
    void testWorn()
    {
        assertTrue(Bag.isWorn(Bag.WEAPON));
        assertTrue(Bag.isWorn(Bag.SHIELD));
        assertTrue(Bag.isWorn(Bag.ARMOR));
        assertTrue(Bag.isWorn(Bag.HEAD));
        assertFalse(Bag.isWorn(Bag.POTION));
        assertFalse(Bag.isWorn("treasure"));
        assertFalse(Bag.isWorn(null));
    }

    /**
     * A thing that can be worn goes to its slot when the slot is empty, and the armor of what is worn adds up.
     */
    @Test
    void testStoreWorn()
    {
        assertEquals(0, bag.store(bag.create(IRON_SHIELD, 1)));
        assertEquals(0, bag.store(bag.create(CHAIN_MAIL, 1)));
        assertEquals(0, bag.store(bag.create(IRON_HELM, 1)));

        assertEquals(IRON_SHIELD, worn(Bag.SHIELD).getDefinition().getId());
        assertEquals(CHAIN_MAIL, worn(Bag.ARMOR).getDefinition().getId());
        assertEquals(IRON_HELM, worn(Bag.HEAD).getDefinition().getId());
        assertTrue(backpack.getItems().isEmpty());
        assertEquals(4 + 6 + 2, bag.getArmor());
        assertTrue(bag.getArm().hasShield());

        assertTrue(bag.takeOff(worn(Bag.SHIELD)));
        assertFalse(bag.getArm().hasShield());
    }

    /**
     * A thing that can be worn goes to the backpack when its slot is taken, and the weapon worn stays.
     */
    @Test
    void testStoreTaken()
    {
        final Item sword = bag.create(IRON_SWORD, 1);

        assertEquals(0, bag.store(sword));

        assertSame(backpack, sword.getInventory());
        assertEquals(Bag.RUSTY_SWORD, worn(Bag.WEAPON).getDefinition().getId());
        assertEquals(12, bag.getDamage());
    }

    /**
     * A flask goes to the belt, pouring into the stack it joins and then the free cells, and to the backpack once the
     * belt is full; anything else goes to the backpack.
     */
    @Test
    void testStoreFlasks()
    {
        assertEquals(0, bag.store(bag.create(Bag.HEALTH_POTION, 4)));
        assertEquals(FLASKS, bag.getBeltItem(0).getCount());
        assertEquals(1, bag.getBeltItem(1).getCount());
        assertEquals(0, bag.store(bag.create(DRAUGHT, 1)));
        assertEquals(DRAUGHT, bag.getBeltItem(2).getDefinition().getId());
        assertTrue(backpack.getItems().isEmpty());

        assertEquals(0, bag.store(bag.create(Bag.HEALTH_POTION, FLASKS - 1)));
        assertEquals(0, bag.store(bag.create(Bag.HEALTH_POTION, FLASKS)));
        assertEquals(FLASKS, bag.getBeltItem(1).getCount());
        assertEquals(FLASKS, bag.getBeltItem(3).getCount());
        assertTrue(backpack.getItems().isEmpty());

        assertEquals(0, bag.store(bag.create(Bag.HEALTH_POTION, FLASKS)));

        assertEquals(1, backpack.getItems().size());
        assertEquals(FLASKS, backpack.getItems().get(0).getCount());
        assertEquals(0, bag.store(bag.create(BONE, 3)));
        assertEquals(2, backpack.getItems().size());
    }

    /**
     * An item that finds no room is not stored, and what is left of a stack is the count that found none, which the
     * item keeps.
     */
    @Test
    void testStoreFull()
    {
        fill(CELLS - 1);
        assertEquals(0, bag.store(bag.create("gold", GOLDS - 1)));
        final Item gold = bag.create("gold", 10);

        assertEquals(9, bag.store(gold));

        assertEquals(9, gold.getCount());
        assertEquals(GOLDS, bag.getGold());
        final Item bone = bag.create(BONE, 1);
        assertEquals(1, bag.store(bone));
        assertEquals(1, bone.getCount());
        assertFalse(bone.hasInventory());
        final Item sword = bag.create(IRON_SWORD, 1);
        assertEquals(1, bag.store(sword));
        assertFalse(sword.hasInventory());
    }

    /**
     * The gold carried is the count in all the stacks of the backpack.
     */
    @Test
    void testGold()
    {
        assertEquals(0, bag.store(bag.create("gold", GOLDS)));
        assertEquals(0, bag.store(bag.create("gold", 5)));

        assertEquals(GOLDS + 5, bag.getGold());
        assertEquals(2, backpack.getItems().size());
    }

    /**
     * Wearing a thing of the backpack puts it in its slot and sends what the slot held to the backpack.
     */
    @Test
    void testWear()
    {
        final Item sword = bag.create(IRON_SWORD, 1);
        final Item rusty = worn(Bag.WEAPON);
        bag.store(sword);

        assertTrue(bag.wear(sword));

        assertSame(sword, worn(Bag.WEAPON));
        assertSame(backpack, rusty.getInventory());
        assertEquals(18, bag.getDamage());
        assertEquals(12, bag.getEffort());
        assertEquals(1, backpack.getItems().size());
    }

    /**
     * Wearing a thing into an empty slot swaps nothing.
     */
    @Test
    void testWearEmpty()
    {
        final Item shield = bag.create(WOODEN_SHIELD, 1);
        backpack.add(shield);

        assertTrue(bag.wear(shield));

        assertSame(shield, worn(Bag.SHIELD));
        assertTrue(backpack.getItems().isEmpty());
        assertEquals(2, bag.getArmor());
    }

    /**
     * What cannot be worn is not worn: a flask, a thing outside the backpack, a thing not in any inventory.
     */
    @Test
    void testWearRefused()
    {
        final Item bone = bag.create(BONE, 1);
        backpack.add(bone);
        final Item flask = bag.create(Bag.HEALTH_POTION, 1);
        backpack.add(flask);

        assertFalse(bag.wear(bone));
        assertFalse(bag.wear(flask));
        assertFalse(bag.wear(bag.getBeltItem(0)));
        assertFalse(bag.wear(bag.create(IRON_SWORD, 1)));
        assertFalse(bag.wear(worn(Bag.WEAPON)));
        assertEquals(Bag.RUSTY_SWORD, worn(Bag.WEAPON).getDefinition().getId());
    }

    /**
     * A thing that replaces a bigger one that finds no room is not worn: the backpack and the slot are as they were.
     */
    @Test
    void testWearNoRoom()
    {
        bag.getEquipment().unequip(Bag.WEAPON);
        final Item axe = bag.create(BATTLE_AXE, 1);
        bag.getEquipment().equip(Bag.WEAPON, axe);
        final Item rusty = bag.create(Bag.RUSTY_SWORD, 1);
        assertTrue(backpack.place(rusty, 2, 1));
        for (int i = 0; i < CELLS - 3; i++)
        {
            backpack.add(bag.create(BONE, BONES));
        }

        assertFalse(bag.wear(rusty));

        assertSame(axe, worn(Bag.WEAPON));
        assertSame(backpack, rusty.getInventory());
        assertEquals(2, rusty.getColumn());
        assertEquals(1, rusty.getRow());
        assertEquals(30, bag.getDamage());
    }

    /**
     * Taking a thing off puts it in the backpack and empties the slot.
     */
    @Test
    void testTakeOff()
    {
        final Item rusty = worn(Bag.WEAPON);

        assertTrue(bag.takeOff(rusty));

        assertNull(worn(Bag.WEAPON));
        assertSame(backpack, rusty.getInventory());
        assertEquals(Tuning.FIST_DAMAGE, bag.getDamage());
        assertFalse(bag.takeOff(rusty));
        assertFalse(bag.takeOff(bag.getBeltItem(0)));
    }

    /**
     * A thing taken off that finds no room in the backpack stays worn.
     */
    @Test
    void testTakeOffNoRoom()
    {
        final Item rusty = worn(Bag.WEAPON);
        fill(CELLS);

        assertFalse(bag.takeOff(rusty));

        assertSame(rusty, worn(Bag.WEAPON));
        assertFalse(rusty.hasInventory());
        assertEquals(12, bag.getDamage());
    }

    /**
     * Spending a flask uses up one of its stack, and the last one removes it.
     */
    @Test
    void testSpend()
    {
        final Item flasks = bag.getBeltItem(0);

        Bag.spend(flasks);
        assertSame(flasks, bag.getBeltItem(0));
        assertEquals(1, flasks.getCount());

        Bag.spend(flasks);
        assertNull(bag.getBeltItem(0));
        assertFalse(flasks.hasInventory());

        final Item bones = bag.create(BONE, 2);
        backpack.add(bones);
        Bag.spend(bones);
        assertEquals(1, bones.getCount());
        assertSame(backpack, bones.getInventory());
    }

    /**
     * An item is created from the catalog by its id.
     */
    @Test
    void testCreate()
    {
        final Item item = bag.create(IRON_SWORD, 1);

        assertEquals(IRON_SWORD, item.getDefinition().getId());
        assertSame(item.getDefinition(), assets.getWares().getCatalog().getDefinition(IRON_SWORD));
        assertFalse(item.hasInventory());
    }

    /**
     * Wears a weapon in place of the one worn.
     *
     * @param id The id of the weapon.
     */
    private void wield(String id)
    {
        bag.getEquipment().unequip(Bag.WEAPON);
        bag.getEquipment().equip(Bag.WEAPON, bag.create(id, 1));
    }

    /**
     * The arm of the soldier with bare hands is the fists, and the same object is given at each call.
     */
    @Test
    void testArmFists()
    {
        bag.getEquipment().unequip(Bag.WEAPON);

        final Arm arm = bag.getArm();

        assertEquals(Tuning.FIST_DAMAGE, arm.getDamage());
        assertEquals(Tuning.FIST_EFFORT, arm.getEffort());
        assertEquals(Tuning.SWING_TIME, arm.getSwing(), DELTA);
        assertFalse(arm.isRanged());
        assertTrue(arm.isReady());
        assertSame(arm, bag.getArm());
    }

    /**
     * The arm of a melee weapon reads the damage, the effort and the swing of its attributes.
     */
    @Test
    void testArmMelee()
    {
        wield(IRON_SWORD);
        Arm arm = bag.getArm();
        assertEquals(18, arm.getDamage());
        assertEquals(12, arm.getEffort());
        assertEquals(0.26, arm.getSwing(), DELTA);
        assertFalse(arm.isRanged());
        assertTrue(arm.isReady());

        wield("great_axe");
        arm = bag.getArm();
        assertEquals(42, arm.getDamage());
        assertEquals(26, arm.getEffort());
        assertEquals(0.58, arm.getSwing(), DELTA);
        assertEquals(0.0, arm.getReload(), DELTA);
    }

    /**
     * The arm of a bow is ranged with its reload, and ready only while the backpack holds arrows.
     */
    @Test
    void testArmBow()
    {
        wield(SHORT_BOW);

        Arm arm = bag.getArm();
        assertTrue(arm.isRanged());
        assertFalse(arm.isReady());
        assertEquals(13, arm.getDamage());
        assertEquals(6, arm.getEffort());
        assertEquals(0.24, arm.getSwing(), DELTA);
        assertEquals(0.2, arm.getReload(), DELTA);

        assertEquals(0, bag.store(bag.create(Bag.ARROW, 3)));
        arm = bag.getArm();
        assertTrue(arm.isReady());
        assertTrue(arm.isRanged());
    }

    /**
     * The arm of a crossbow is ranged with a long reload, ready with bolts and not with arrows.
     */
    @Test
    void testArmCrossbow()
    {
        wield(CROSSBOW);
        assertEquals(0, bag.store(bag.create(Bag.ARROW, 3)));

        Arm arm = bag.getArm();
        assertTrue(arm.isRanged());
        assertFalse(arm.isReady());
        assertEquals(34, arm.getDamage());
        assertEquals(9, arm.getEffort());
        assertEquals(0.2, arm.getSwing(), DELTA);
        assertEquals(1.2, arm.getReload(), DELTA);

        assertEquals(0, bag.store(bag.create(Bag.BOLT, 2)));
        arm = bag.getArm();
        assertTrue(arm.isReady());
    }

    /**
     * Ammunition: none without a weapon that shoots, arrows for a bow, bolts for a crossbow, counted in the backpack;
     * one is taken at a time and none once the backpack holds none.
     */
    @Test
    void testAmmo()
    {
        assertNull(bag.getAmmo());
        assertEquals(0, bag.getAmmoCount());
        assertFalse(bag.takeAmmo());
        assertFalse(bag.isBolt());

        wield(SHORT_BOW);
        assertNotNull(bag.getAmmo());
        assertEquals(Bag.ARROW, bag.getAmmo().getId());
        assertFalse(bag.isBolt());
        assertEquals(0, bag.getAmmoCount());
        assertFalse(bag.takeAmmo());
        assertEquals(0, bag.store(bag.create(Bag.ARROW, 2)));
        assertEquals(0, bag.store(bag.create(Bag.BOLT, 5)));
        assertEquals(2, bag.getAmmoCount());

        assertTrue(bag.takeAmmo());
        assertEquals(1, bag.getAmmoCount());
        assertTrue(bag.takeAmmo());
        assertEquals(0, bag.getAmmoCount());
        assertFalse(bag.takeAmmo());
        assertFalse(bag.getArm().isReady());

        wield(CROSSBOW);
        assertEquals(Bag.BOLT, bag.getAmmo().getId());
        assertTrue(bag.isBolt());
        assertEquals(5, bag.getAmmoCount());
        assertTrue(bag.takeAmmo());
        assertEquals(4, bag.getAmmoCount());
    }
}
