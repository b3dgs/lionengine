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
package com.b3dgs.lionengine.showcase.launcher.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the images of the launcher.
 */
final class AssetsTest
{
    /**
     * Creates the test.
     */
    AssetsTest()
    {
        super();
    }

    /**
     * The images are loaded on one thread and reduced on another, as with the AWT renderer.
     *
     * @throws ExecutionException If the images cannot be loaded.
     * @throws InterruptedException If the test is interrupted.
     */
    @Test
    void testThreads() throws ExecutionException, InterruptedException
    {
        final Assets assets = CompletableFuture.supplyAsync(() -> new Assets(PackagedResources.create(Game.class),
                                                                             new RecordingBackend().getTextureStore(),
                                                                             List.of(CatalogGame.values())))
                                               .get();
        assets.fit(2);
        assertEquals(2 * Assets.MARK_SIZE, assets.getMark().getWidth());
        assets.fit(1);
        assertEquals(Assets.MARK_SIZE, assets.getMark().getWidth());
    }
}
