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
package com.b3dgs.lionengine.resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * Test {@link ResourceKey} (REQ-RES-005, ADR-0007).
 */
final class ResourceKeyTest
{
    /**
     * Valid paths are kept as given.
     *
     * @param path The path.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "hero.png", "sprites/hero.png", "a/b/c.d", "Sprites/Hero.PNG", ".hidden", "a/..b", "a/b..", "a/.../b"
    })
    void testValid(String path)
    {
        final ResourceKey key = new ResourceKey(path);

        assertEquals(path, key.path());
        assertEquals(path, key.toString());
    }

    /**
     * Invalid paths are rejected, never converted.
     *
     * @param path The path.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "/a", "a/", "a//b", ".", "..", "./a", "a/.", "a/./b", "a/../b", "../a", "a\\b", "/"
    })
    void testInvalid(String path)
    {
        assertThrows(IllegalArgumentException.class, () -> new ResourceKey(path));
    }

    /**
     * A {@code null} path is rejected.
     */
    @Test
    void testNull()
    {
        assertThrows(IllegalArgumentException.class, () -> new ResourceKey(null));
    }

    /**
     * Keys are equal when their paths are equal, and the case matters.
     */
    @Test
    void testEquality()
    {
        assertEquals(new ResourceKey("sprites/hero.png"), new ResourceKey("sprites/hero.png"));
        assertEquals(new ResourceKey("sprites/hero.png").hashCode(), new ResourceKey("sprites/hero.png").hashCode());
        assertNotEquals(new ResourceKey("sprites/hero.png"), new ResourceKey("sprites/Hero.png"));
    }

    /**
     * The extension is the end of the last segment after its last dot, case kept, empty without a dot (ADR-0163).
     */
    @Test
    void testExtension()
    {
        assertEquals("png", new ResourceKey("sprites/hero.png").getExtension());
        assertEquals("OGG", new ResourceKey("music/theme.OGG").getExtension());
        assertEquals("txt", new ResourceKey("shaders/crt.glsl.txt").getExtension());
        assertEquals("json", new ResourceKey("level.json").getExtension());
        assertEquals("", new ResourceKey("data/readme").getExtension());
        assertEquals("", new ResourceKey("data.v2/readme").getExtension());
        assertEquals("", new ResourceKey("data/name.").getExtension());
        assertEquals("hidden", new ResourceKey("data/.hidden").getExtension());
    }

    /**
     * Keys are ordered by path as {@link String#compareTo} does, and the order agrees with equality (ADR-0457).
     */
    @Test
    void testOrder()
    {
        final ResourceKey dash = new ResourceKey("saves/a-1.json");
        final ResourceKey dot = new ResourceKey("saves/a.json");
        final ResourceKey capital = new ResourceKey("saves/B.json");
        final List<ResourceKey> keys = new ArrayList<>(List.of(dot, dash, capital));

        keys.sort(null);

        assertEquals(List.of(capital, dash, dot), keys);
        assertEquals(0, dot.compareTo(new ResourceKey("saves/a.json")));
    }

    /**
     * The key of a member of a definition is read through its parameter, {@code null} for an optional one that is
     * absent; a text that is no key is refused at the member (ADR-0457).
     */
    @Test
    void testRead()
    {
        final Schema schema = new Schema();
        final Parameter<String> image = schema.resourceKey("image").description("Image.").required();
        final Parameter<String> rules = schema.resourceKey("rules").description("Rules.").optional();
        final Configuration file = new Configuration(new JsonReader().read("{\"image\": \"tiles/a.png\"}", "a.json")
                                                                     .asObject());
        final Configuration wrong = new Configuration(new JsonReader().read("{\"image\": \"../a.png\"}", "a.json")
                                                                      .asObject());

        assertEquals(new ResourceKey("tiles/a.png"), ResourceKey.read(file, image));
        assertNull(ResourceKey.read(file, rules));
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ResourceKey.read(wrong, image));
        assertEquals("Invalid resource key: ../a.png (a.json:1:11, $.image, image)", error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> ResourceKey.read(null, image));
        assertThrows(IllegalArgumentException.class, () -> ResourceKey.read(file, null));
    }
}
