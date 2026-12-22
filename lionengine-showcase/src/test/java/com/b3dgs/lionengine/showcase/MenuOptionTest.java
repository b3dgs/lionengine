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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;

/**
 * Tests of the options of a menu: the ways to make one, and what the narrowing methods change (REQ-UI-001,
 * ADR-0225). The texts and the standard options, which need a game, are tested by the menus of the games.
 */
final class MenuOptionTest
{
    /**
     * Creates the test.
     */
    MenuOptionTest()
    {
        super();
    }

    /**
     * An option with a value shows and changes it, has no action and binds no key.
     */
    @Test
    void testValue()
    {
        final AtomicInteger steps = new AtomicInteger();
        final MenuOption<ShowcaseGame> option = MenuOption.value("Volume",
                                                                 game -> "7",
                                                                 (game, step) -> steps.addAndGet(step));

        assertEquals("Volume", option.label());
        assertEquals("7", option.getValue(null));
        option.change().accept(null, -1);
        assertEquals(-1, steps.get());
        assertNull(option.action());
        assertNull(option.key());
        assertTrue(option.hasValue());
        assertFalse(option.isKey());
        assertFalse(option.isGapBefore());
        assertTrue(option.isAvailable(null));
        assertTrue(option.isActive(null));
    }

    /**
     * An option with an action has nothing to show nor to change, and binds no key.
     */
    @Test
    void testAction()
    {
        final AtomicInteger done = new AtomicInteger();
        final MenuOption<ShowcaseGame> option = MenuOption.action("Play", game -> done.incrementAndGet());

        assertEquals("Play", option.label());
        assertNotNull(option.action());
        option.action().accept(null, null);
        assertEquals(1, done.get());
        assertNull(option.value());
        assertNull(option.change());
        assertFalse(option.hasValue());
        assertFalse(option.isKey());
    }

    /**
     * An option that chooses a key binds its slot, even the first one, and shows the name of its key.
     */
    @Test
    void testKey()
    {
        final KeySlots keys = new KeySlots(Key.UP, Key.SPACE);
        final MenuOption<ShowcaseGame> option = MenuOption.key("Up", game -> keys, 0);

        assertEquals("Up", option.label());
        assertSame(keys, option.key().keys().apply(null));
        assertEquals(0, option.key().slot());
        assertEquals(keys.getLabel(0), option.getValue(null));
        assertNull(option.change());
        assertNull(option.action());
        assertTrue(option.isKey());
        assertFalse(option.hasValue());
        assertEquals(1, MenuOption.<ShowcaseGame>key("Fire", game -> keys, 1).key().slot());
    }

    /**
     * An option that shows a text beside its label is a button with a value: it acts and binds no key.
     */
    @Test
    void testText()
    {
        final AtomicInteger done = new AtomicInteger();
        final MenuOption<ShowcaseGame> option = MenuOption.text("Name", game -> "FOX", game -> done.incrementAndGet());

        assertEquals("FOX", option.getValue(null));
        assertTrue(option.isKey());
        assertFalse(option.hasValue());
        assertNull(option.key());
        option.action().accept(null, null);
        assertEquals(1, done.get());
    }

    /**
     * The way back leaves one empty row above it; the narrowing methods change one thing and keep the rest.
     */
    @Test
    void testNarrowing()
    {
        final MenuOption<ShowcaseGame> back = MenuOption.back("Back");
        assertTrue(back.isGapBefore());
        assertNotNull(back.action());

        final MenuOption<ShowcaseGame> plain = MenuOption.value("Crt", game -> "ON", (game, step) ->
        {
            // Nothing to change
        });
        assertFalse(plain.offeredWhen(game -> false).isAvailable(null));
        assertTrue(plain.offeredWhen(game -> false).isActive(null));
        assertFalse(plain.appliesWhen(game -> false).isActive(null));
        assertTrue(plain.withGap().isGapBefore());
        assertNull(plain.action());

        final MenuOption<ShowcaseGame> opening = plain.opening(1);
        assertNotNull(opening.action());
        assertTrue(opening.hasValue());
        assertEquals(plain.label(), opening.label());
        assertNotNull(MenuOption.<ShowcaseGame>page("Options", 1).action());
    }
}
