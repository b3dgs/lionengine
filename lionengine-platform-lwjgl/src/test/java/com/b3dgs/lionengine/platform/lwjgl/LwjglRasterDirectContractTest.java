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
package com.b3dgs.lionengine.platform.lwjgl;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import org.junit.jupiter.api.Tag;

import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.opengl.Gl;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Runs the raster contract on a real desktop context through the way of the raster fragment shader that a device takes
 * when its fragment stage has medium precision only: the texture of the entry and its index map read with the
 * coordinates of the vertex stage, without arithmetic (ADR-0248, REQ-RASTER-001). No desktop driver and no emulator
 * takes that way by itself, so the binding given to the backend removes from each shader source the line that defines
 * the macro of the other way; everything else is the driver. The pixels are those of the other way but one case: a
 * pixel center exactly between two texels may take its color and its slot from two texels, which the contract checks
 * only where the fragment finds its texel once.
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglRasterDirectContractTest extends LwjglRasterContractTest
{
    /** Line defining the macro of the way that finds a texel once, as the shader sources carry it. */
    private static final String DEFINE = "#define RASTER_TEXEL\n";
    /** Name of the binding function that takes a shader source. */
    private static final String SHADER_SOURCE = "glShaderSource";
    /** Name of the platform function that gives a capability. */
    private static final String CAPABILITY = "getCapability";

    /**
     * Calls a method of a target, with the exception it throws given as it is.
     *
     * @param target The target.
     * @param method The method.
     * @param arguments The arguments.
     * @return The result.
     * @throws Throwable The exception of the method.
     */
    private static Object call(Object target, Method method, Object[] arguments) throws Throwable
    {
        try
        {
            return method.invoke(target, arguments);
        }
        catch (final InvocationTargetException exception)
        {
            throw exception.getCause();
        }
    }

    /**
     * Wraps a binding: every function is the one of the binding, and a shader source loses the line that defines the
     * macro.
     *
     * @param gl The binding.
     * @return The binding of the other way.
     */
    private static Gl direct(Gl gl)
    {
        final InvocationHandler handler = (proxy, method, arguments) ->
        {
            if (SHADER_SOURCE.equals(method.getName()))
            {
                arguments[1] = ((String) arguments[1]).replace(DEFINE, "");
            }
            return call(gl, method, arguments);
        };
        return (Gl) Proxy.newProxyInstance(Gl.class.getClassLoader(), new Class<?>[]
        {
            Gl.class
        }, handler);
    }

    /**
     * Wraps the context of the platform, to give the binding of the other way.
     */
    @Override
    protected Platform context(LwjglPlatform opened)
    {
        final GlContext real = opened.getCapability(GlContext.class);
        final GlContext context = new GlContext()
        {
            @Override
            public Gl getGl()
            {
                return direct(real.getGl());
            }

            @Override
            public int getGeneration()
            {
                return real.getGeneration();
            }

            @Override
            public int getShadingLanguageVersion()
            {
                return real.getShadingLanguageVersion();
            }
        };
        final InvocationHandler handler = (proxy, method, arguments) ->
        {
            if (CAPABILITY.equals(method.getName()) && arguments[0] == GlContext.class)
            {
                return context;
            }
            return call(opened, method, arguments);
        };
        return (Platform) Proxy.newProxyInstance(Platform.class.getClassLoader(), new Class<?>[]
        {
            Platform.class
        }, handler);
    }

    /**
     * On this way a pixel center exactly between two texels may take its color and its slot from two texels.
     */
    @Override
    protected boolean isWholeBetweenTexels()
    {
        return false;
    }
}
