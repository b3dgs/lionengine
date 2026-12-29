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
package com.b3dgs.lionengine.render.opengl;

import com.b3dgs.lionengine.render.MaterialBackendContract;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Binding of the {@link MaterialBackendContract} suite on the OpenGL renderer, over a fake binding that draws no pixel:
 * the frames are presented and the checks of the pixels are skipped; the binding of the suite on desktop OpenGL
 * ({@code platform-lwjgl}) checks them (ADR-0581, ADR-0582, ADR-0583).
 */
final class GlMaterialContractTest extends MaterialBackendContract
{
    @Override
    protected RenderBackend createBackend(Resources resources)
    {
        return new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, new FakeGlContext()), resources);
    }

    @Override
    protected boolean isDrawn()
    {
        return false;
    }
}
