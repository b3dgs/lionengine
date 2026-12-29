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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Material}, {@link ShaderRegistry} and {@link TargetCommands}, and of the materials and the meshes of
 * the entries of a {@link CommandBuffer}: an entry keeps the values it was given, the entry after it has none, and what
 * no renderer can draw is refused (REQ-SPRITE-020, REQ-SPRITE-021, REQ-SPRITE-022, ADR-0581, ADR-0582, ADR-0583).
 */
final class MaterialTest
{
    /** Name of the first parameter. */
    private static final String FIRST = "first";
    /** Name of the second parameter. */
    private static final String SECOND = "second";

    /** Commands of the tests. */
    private final CommandBuffer commands = new CommandBuffer(32, 24, 1);
    /** Entry read. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Creates a shader run by the CPU.
     *
     * @param names The names of its parameters, whose default value is a half.
     * @return The shader.
     */
    private static CustomShader shader(String... names)
    {
        final List<FilterParameter> parameters = List.of(names)
                                                     .stream()
                                                     .map(name -> new FilterParameter(name, 0.5F, 0.0F, 1.0F))
                                                     .toList();
        return new CustomShader()
        {
            @Override
            public CpuShader getCpuShader()
            {
                return ShaderInput::getColor;
            }

            @Override
            public List<FilterParameter> getParameters()
            {
                return parameters;
            }
        };
    }

    /**
     * A material starts with the default values and without second picture; an unknown name and a value outside its
     * range are refused.
     */
    @Test
    void testValues()
    {
        final CustomShader shader = shader(FIRST);
        final Material material = new Material(shader);

        assertSame(shader, material.getShader());
        assertEquals(0.5F, material.getValue(FIRST));
        assertEquals(Material.NO_DETAIL, material.getDetail());
        material.setValue(FIRST, 0.25F);
        material.setDetail(4);
        assertEquals(0.25F, material.getValue(FIRST));
        assertEquals(4, material.getDetail());
        assertThrows(IllegalArgumentException.class, () -> material.setValue(SECOND, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> material.setValue(FIRST, 2.0F));
        assertThrows(IllegalArgumentException.class, () -> new Material(null));
    }

    /**
     * An entry keeps the values it was given when the material changes after it, and the entry without material has
     * none, whatever the capacity of the buffer.
     */
    @Test
    void testEntries()
    {
        final Material material = new Material(shader(FIRST, SECOND));
        for (int i = 0; i < 20; i++)
        {
            material.setValue(SECOND, i / 20.0F);
            material.setDetail(i);
            commands.add(1, 0, 0, 1, 1).material(material);
        }
        commands.add(1, 0, 0, 1, 1);

        int previous = 0;
        for (int i = 0; i < 20; i++)
        {
            commands.readEntry(i, command);
            assertSame(material.getShader(), command.getShader());
            assertEquals(i, command.getDetail());
            assertEquals(0.5F, command.getValue(0));
            assertEquals(i / 20.0F, command.getValue(1));
            assertThrows(IndexOutOfBoundsException.class, () -> command.getValue(2));
            assertThrows(IndexOutOfBoundsException.class, () -> command.getValue(-1));
            assertNotEquals(previous, command.getMaterial());
            previous = command.getMaterial();
        }
        commands.readEntry(20, command);
        assertNull(command.getShader());
        assertEquals(Material.NO_DETAIL, command.getDetail());
        assertThrows(IndexOutOfBoundsException.class, () -> command.getValue(0));

        commands.clear();
        commands.add(1, 0, 0, 1, 1);
        commands.readEntry(0, command);
        assertNull(command.getShader());
    }

    /**
     * An entry has the mesh it was given, the one after it has none; an entry is needed, and no argument is
     * {@code null}.
     */
    @Test
    void testMeshes()
    {
        final Mesh mesh = Mesh.grid(1, 1, 4, 4);
        final Material material = new Material(shader());

        assertThrows(IllegalStateException.class, () -> commands.mesh(mesh, WrapMode.CLAMP));
        assertThrows(IllegalStateException.class, () -> commands.material(material));
        commands.add(1, 0, 0, 4, 4).mesh(mesh, WrapMode.REPEAT);
        commands.add(1, 0, 0, 4, 4);
        assertThrows(IllegalArgumentException.class, () -> commands.mesh(null, WrapMode.CLAMP));
        assertThrows(IllegalArgumentException.class, () -> commands.mesh(mesh, null));
        assertThrows(IllegalArgumentException.class, () -> commands.material(null));

        commands.readEntry(0, command);
        assertSame(mesh, command.getMesh());
        assertEquals(WrapMode.REPEAT, command.getMeshWrap());
        commands.readEntry(1, command);
        assertNull(command.getMesh());
        assertEquals(WrapMode.CLAMP, command.getMeshWrap());
    }

    /**
     * A shader is registered once, with an implementation and names of parameters that no function has.
     */
    @Test
    void testRegistry()
    {
        final ShaderRegistry registry = new ShaderRegistry();
        final CustomShader shader = shader(FIRST);

        assertFalse(registry.contains(shader));
        registry.add(shader);
        assertTrue(registry.contains(shader));
        assertThrows(IllegalArgumentException.class, () -> registry.add(shader));
        assertThrows(IllegalArgumentException.class, () -> registry.add(null));
        final CustomShader empty = new CustomShader()
        {
            // Nothing runs it.
        };
        assertThrows(IllegalArgumentException.class, () -> registry.add(empty));
        final CustomShader reserved = shader("texel");
        assertThrows(IllegalArgumentException.class, () -> registry.add(reserved));
        final CustomShader twice = shader(FIRST, FIRST);
        assertThrows(IllegalArgumentException.class, () -> registry.add(twice));
        assertFalse(registry.contains(twice));
    }

    /**
     * Commands of the size of the texture are accepted, with materials and meshes; another size, a stage, a guard
     * band, a raster and a line table are refused.
     */
    @Test
    void testTargetCommands()
    {
        final TargetCommands target = new TargetCommands();
        commands.add(1, 0, 0, 4, 4).mesh(Mesh.grid(1, 1, 4, 4), WrapMode.CLAMP).material(new Material(shader()));
        target.check(commands, 32, 24);

        assertThrows(IllegalArgumentException.class, () -> target.check(null, 32, 24));
        assertThrows(IllegalArgumentException.class, () -> target.check(commands, 31, 24));
        assertThrows(IllegalArgumentException.class, () -> target.check(commands, 32, 25));

        commands.add(1, 0, 0, 4, 4).raster(2, 3);
        assertThrows(IllegalArgumentException.class, () -> target.check(commands, 32, 24));
        commands.clear();
        commands.add(1, 0, 0, 4, 4).lines(new LineTable(4), 4, WrapMode.CLAMP);
        assertThrows(IllegalArgumentException.class, () -> target.check(commands, 32, 24));
        commands.clear();
        commands.lighting(0, 0xFFFFFFFF);
        assertThrows(IllegalArgumentException.class, () -> target.check(commands, 32, 24));
    }

    /**
     * A backend without shaders and without textures to draw into takes a shader it never runs and refuses the drawing.
     */
    @Test
    void testBackendDefaults()
    {
        final InvocationHandler defaults = (proxied, method, arguments) -> method.isDefault() ?
            InvocationHandler.invokeDefault(proxied, method, arguments) : "Backend of defaults";
        final Class<?>[] types =
        {
            RenderBackend.class, TextureStore.class
        };
        final Object proxy = Proxy.newProxyInstance(MaterialTest.class.getClassLoader(), types, defaults);
        final RenderBackend backend = (RenderBackend) proxy;
        final TextureStore textures = (TextureStore) proxy;
        final CustomShader shader = shader();

        backend.registerShader(shader);
        assertFalse(backend.prepareShader(shader));
        assertFalse(backend.isDrawn(1));
        assertThrows(IllegalArgumentException.class, () -> backend.registerShader(null));
        assertThrows(IllegalArgumentException.class, () -> backend.prepareShader(null));
        assertThrows(UnsupportedOperationException.class, () -> backend.draw(1, commands));
        assertThrows(UnsupportedOperationException.class, () -> backend.drawOver(1, commands));
        assertThrows(UnsupportedOperationException.class, () -> textures.createTarget(1, 1));
    }
}
