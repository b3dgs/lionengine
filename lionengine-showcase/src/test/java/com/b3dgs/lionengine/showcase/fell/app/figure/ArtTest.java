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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ParticleContact;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the files of the soldiers: each one loads, holds what the view names, and has its colors for both armies
 * (REQ-DOC-001, REQ-SKEL-001).
 */
final class ArtTest
{
    /** Backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), backend);

    /**
     * Creates the test.
     */
    ArtTest()
    {
        super();
    }

    /**
     * Releases the files.
     */
    @AfterEach
    void release()
    {
        art.release();
    }

    /**
     * Every sheet that no slot shows has the cells the view draws.
     */
    @Test
    void testLoose()
    {
        assertEquals(5, art.getSheet(Art.BLOOD).getCellCount());
        assertEquals(6, art.getSheet(Art.SPLASHES).getCellCount());
        assertEquals(4, art.getSheet(Art.SPOTS).getCellCount());
        assertEquals(8, art.getSheet(Art.POOLS).getCellCount());
        assertEquals(4, art.getSheet(Art.GLINTS).getCellCount());
        assertEquals(5, art.getSheet(Art.BURSTS).getCellCount());
        assertEquals(6, art.getSheet(Art.CHIPS_LEFT).getCellCount());
        assertEquals(6, art.getSheet(Art.CHIPS_RIGHT).getCellCount());
        assertEquals(6, art.getSheet(Art.PUFFS).getCellCount());
        assertEquals(1, art.getSheet(Art.SHADOW).getCellCount());
    }

    /**
     * Each grip has every animation the poses name, the falls and the cuts too.
     *
     * @param stance The grip.
     */
    @ParameterizedTest
    @EnumSource(Stance.class)
    void testAnimations(Stance stance)
    {
        final List<String> names = List.of(stance.getStand(),
                                           stance.getWalk(false),
                                           stance.getWalk(true),
                                           stance.getHop(),
                                           stance.getParried(),
                                           stance.getExhausted(),
                                           stance.getVictory(),
                                           "fall",
                                           Cut.HEAD.getFall(),
                                           Cut.ARM.getFall(),
                                           Cut.LEG.getFall());
        for (final String name : names)
        {
            assertTrue(art.getDuration(name) > 0.0, name);
        }
        for (final Zone zone : Zone.values())
        {
            assertTrue(art.getDuration(stance.getAttack(zone, false)) > Posture.THROUGH);
            assertEquals(art.getDuration(stance.getAttack(zone, false)),
                         art.getDuration(stance.getAttack(zone, true)));
            assertTrue(art.getDuration(stance.getGuard(zone, false)) > 0.0);
            assertTrue(art.getDuration(stance.getGuard(zone, true)) > 0.0);
            assertTrue(art.getDuration(stance.getStagger(zone)) > 0.0);
        }
    }

    /**
     * The right army has its own colors on the cloth and on the shields, and the bare steel of a weapon is the same.
     */
    @Test
    void testArmies()
    {
        final ResourceKey torsos = Art.key("torsos");
        final Image crimson = art.getImage(torsos, Side.LEFT);
        final Image azure = art.getImage(torsos, Side.RIGHT);

        assertSame(art.getSheet(torsos).getImage(), crimson);
        assertNotSame(crimson, azure);
        final ResourceKey weapons = Art.key("weapons");
        assertSame(art.getImage(weapons, Side.LEFT), art.getImage(weapons, Side.RIGHT));
        int changed = 0;
        for (int x = 0; x < crimson.getWidth(); x++)
        {
            for (int y = 0; y < crimson.getHeight(); y++)
            {
                changed += crimson.getPixel(x, y) == azure.getPixel(x, y) ? 0 : 1;
            }
        }
        assertTrue(changed > 100);
        assertNotNull(art.getWhite(torsos));
    }

    /**
     * Every particle file loads, plays cells its sheet has, and falls or not as its kind says: what falls lies on the
     * ground, what gives light is short.
     *
     * @param kind The kind.
     */
    @ParameterizedTest
    @EnumSource(SprayKind.class)
    void testSprays(SprayKind kind)
    {
        final ParticleDefinition definition = new ParticleLoader(Troupe.createResources()).load(kind.getFile());

        if (kind.getSheet() != null)
        {
            assertTrue(definition.getLastFrame() < art.getSheet(kind.getSheet()).getCellCount());
        }
        final boolean falls = kind.getNear() > ParticleEmitter.NO_GROUND;
        assertEquals(falls, kind.getFar() > kind.getNear());
        assertEquals(falls, definition.getGravityY() < 0.0 && !kind.isLight());
        final boolean blood = Art.BLOOD.equals(kind.getSheet());
        assertEquals(falls && !blood ? ParticleContact.STAY : ParticleContact.DIE, definition.getContact());
        assertTrue(!kind.isLight() || definition.getLife().max() < 0.5);
    }

    /**
     * Everything is released.
     */
    @Test
    void testRelease()
    {
        final Image image = art.getImage(Art.SHIELDS, Side.RIGHT);
        final Image white = art.getWhite(Art.SHIELDS);
        assertFalse(image.isReleased());

        art.release();

        assertTrue(image.isReleased());
        assertTrue(white.isReleased());
    }
}
