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
package com.b3dgs.lionengine.render.awt;

import com.b3dgs.lionengine.render.LineBackendContract;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Binds the line contract of the {@code render-api} test JAR to the AWT renderer: the pixels of the entries given a
 * line table and of the line scroll, exactly (ADR-0256, ADR-0259, REQ-FLOOR-002, REQ-FLOOR-003, REQ-RASTER-002).
 */
final class AwtLineContractTest extends LineBackendContract
{
    @Override
    protected RenderBackend createBackend()
    {
        return new AwtRenderBackend(AwtRenderFixtures.platform(WIDTH, HEIGHT));
    }
}
