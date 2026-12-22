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
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the images of the poses of a fighter: the animations every character sheet has and the layers worn by the
 * soldier (REQ-DOC-001, ADR-0183).
 */
final class PoseViewTest
{
    /** The assets. */
    private final Assets assets = new Assets(Assets.createResources(), new RecordingBackend().getTextureStore());

    /**
     * Creates the test.
     */
    PoseViewTest()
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
