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
package com.b3dgs.lionengine.platform.web;

import java.util.Collection;

import org.teavm.extension.spi.resources.ResourcesPolicy;

/**
 * Files of the engine that the compiler of TeaVM puts in the code of an application: the icon of the engine
 * (ADR-0545). Run by the compiler, never in a page.
 *
 * @since 11.0.0
 */
public final class EngineResources implements ResourcesPolicy
{
    /**
     * Creates the supplier.
     */
    public EngineResources()
    {
        super();
    }

    @Override
    public String[] supplyResources(Collection<? extends String> classes)
    {
        return new String[]
        {
            "com/b3dgs/lionengine/platform/lionengine-icon.argb"
        };
    }
}
