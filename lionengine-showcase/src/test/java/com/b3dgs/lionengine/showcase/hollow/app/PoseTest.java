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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.showcase.hollow.Facing;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Pose;

/**
 * Tests of the poses of a fighter: the names of their animations, which every character sheet has (REQ-DOC-001,
 * ADR-0183).
 */
final class PoseTest
{
    /** The assets. */
    private final Assets assets = LevelTest.load();

    /**
     * Creates the test.
     */
    PoseTest()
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
     * A pose drawn for each side is named with its side, the fall is named once for every side.
     */
    @Test
    void testNames()
    {
        assertEquals("idle-down", Pose.IDLE.getAnimation(Facing.DOWN));
        assertEquals("walk-side", Pose.WALK.getAnimation(Facing.RIGHT));
        assertEquals("walk-left", Pose.WALK.getAnimation(Facing.LEFT));
        assertEquals("walk-down-left", Pose.WALK.getAnimation(Facing.DOWN_LEFT));
        assertEquals("attack-up-right", Pose.ATTACK.getAnimation(Facing.UP_RIGHT));
        assertEquals("attack-up", Pose.ATTACK.getAnimation(Facing.UP));
        assertEquals("hurt-down", Pose.HURT.getAnimation(Facing.DOWN));
        for (final Facing facing : Facing.values())
        {
            assertEquals("die", Pose.DIE.getAnimation(facing));
        }
    }

    /**
     * All layers worn by the soldier use the same cells, including the four diagonal rows and the fall.
     */
    @Test
    void testLayers()
    {
        final Image body = assets.getSoldier().getImage();
        assertEquals(body.getWidth(), assets.getFist().getWidth());
        assertEquals(body.getHeight(), assets.getFist().getHeight());
        for (final ItemDefinition item : assets.getWares().getCatalog().getDefinitions())
        {
            final Image layer = assets.getWorn(item.getId());
            if (layer != null)
            {
                assertEquals(body.getWidth(), layer.getWidth(), item.getId());
                assertEquals(body.getHeight(), layer.getHeight(), item.getId());
            }
        }
    }

    /**
     * Every pose and facing has an animation on the soldier sheet and each monster sheet.
     */
    @Test
    void testSheets()
    {
        final SpriteSheet[] sheets =
        {
            assets.getSoldier(), assets.getMonsterSheet(Kind.SKELETON), assets.getMonsterSheet(Kind.GOBLIN),
            assets.getMonsterSheet(Kind.TROLL)
        };
        for (final SpriteSheet sheet : sheets)
        {
            for (final Pose pose : Pose.values())
            {
                for (final Facing facing : Facing.values())
                {
                    final String name = pose.getAnimation(facing);
                    assertTrue(sheet.hasAnimation(name), sheet.getId() + " lacks " + name);
                }
            }
        }
        assertEquals(assets.getMonsterSheet(Kind.SKELETON), assets.getMonsterSheet(Kind.KNIGHT));
        assertEquals(assets.getMonsterSheet(Kind.GOBLIN), assets.getMonsterSheet(Kind.BRUTE));
    }
}
