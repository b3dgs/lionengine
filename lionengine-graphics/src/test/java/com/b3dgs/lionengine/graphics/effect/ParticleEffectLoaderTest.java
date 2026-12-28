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
package com.b3dgs.lionengine.graphics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link ParticleEffectLoader} and of the definition it gives: every member, the defaults, each mistake at its
 * place, the files that are missing, and the checks of the values built in code (REQ-PART-015).
 */
final class ParticleEffectLoaderTest
{
    /** Key of the effect. */
    private static final ResourceKey EFFECT = new ResourceKey("effects/explosion.json");
    /** Key of a particle file. */
    private static final ResourceKey SPARKS = new ResourceKey("particles/sparks.json");

    /** The files. */
    private final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** The loader. */
    private final ParticleEffectLoader loader = new ParticleEffectLoader(new Resources(provider));

    /**
     * Writes an effect of the parts given.
     */
    private void write(String parts)
    {
        final String text = "{\"format\": \"lionengine.particle-effect\", \"version\": 1, \"parts\": " + parts + "}";
        provider.put(EFFECT, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Writes the particle file.
     */
    @BeforeEach
    void prepare()
    {
        final String text = "{\"format\": \"lionengine.particles\", \"version\": 1, \"rate\": 7}";
        provider.put(SPARKS, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Every member is read, and a member missing takes its default.
     */
    @Test
    void testLoad()
    {
        write("""
            [
              {"particles": "particles/sparks.json", "burst": 12},
              {
                "comment": "The smoke",
                "particles": "particles/sparks.json",
                "sheet": "sheets/smoke.json",
                "capacity": 5,
                "burst": 2,
                "delay": 0.25,
                "duration": 1.5,
                "offset": [0.5, -1],
                "layer": -3
              },
              {"particles": "particles/sparks.json", "sheet": "sheets/smoke.json", "endless": true}
            ]
            """);

        final ParticleEffectDefinition definition = loader.load(EFFECT);

        assertEquals(3, definition.parts().size());
        final ParticleEffectPart first = definition.parts().get(0);
        assertEquals(7.0, first.particles().getRate());
        assertNull(first.sheet());
        assertEquals(64, first.capacity());
        assertEquals(new ParticleEffectTiming(12, 0.0, 0.0), first.timing());
        assertEquals(0.0, first.x());
        assertEquals(0.0, first.y());
        assertEquals(0, first.layer());
        final ParticleEffectPart second = definition.parts().get(1);
        assertEquals(5, second.capacity());
        assertEquals(new ParticleEffectTiming(2, 0.25, 1.5), second.timing());
        assertEquals(1.75, second.timing().getEnd());
        assertEquals(0.5, second.x());
        assertEquals(-1.0, second.y());
        assertEquals(-3, second.layer());
        assertEquals(ParticleEffectTiming.ENDLESS, definition.parts().get(2).timing().getEnd());
        assertEquals(List.of(new ResourceKey("sheets/smoke.json")), definition.getSheets());
        assertSame(ParticleEffectSchema.SCHEMA, ParticleEffectLoader.getSchema());
    }

    /**
     * A mistake is located at its member.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "[]|$.parts", "[{\"burst\": 1}]|$.parts[0]", "[{\"particles\": \"particles/sparks.json\"}]|$.parts[0]",
        "[{\"particles\": \"particles/sparks.json\", \"burst\": -1}]|$.parts[0].burst",
        "[{\"particles\": \"particles/sparks.json\", \"burst\": 1, \"capacity\": 0}]|$.parts[0].capacity",
        "[{\"particles\": \"particles/sparks.json\", \"burst\": 1, \"offset\": [1]}]|$.parts[0].offset",
        "[{\"particles\": \"particles/sparks.json\", \"burst\": 1, \"size\": 1}]|$.parts[0].size",
        "[{\"particles\": \"particles/sparks.json\", \"duration\": 1, \"endless\": true}]|$.parts[0].endless",
        "[{\"particles\": \"../sparks.json\", \"burst\": 1}]|$.parts[0].particles"
    })
    void testMistakes(String parts, String path)
    {
        write(parts);

        final DefinitionException error = assertThrows(DefinitionException.class, () -> loader.load(EFFECT));

        assertEquals(path, error.getPath());
    }

    /**
     * A particle file that is missing or not valid is refused by the load.
     */
    @Test
    void testParticleFile()
    {
        write("[{\"particles\": \"particles/none.json\", \"burst\": 1}]");
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.load(EFFECT));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());

        provider.put(SPARKS, "{\"format\": \"other\"}".getBytes(StandardCharsets.UTF_8));
        write("[{\"particles\": \"particles/sparks.json\", \"burst\": 1}]");
        final DefinitionException wrong = assertThrows(DefinitionException.class, () -> loader.load(EFFECT));
        assertEquals("$.format", wrong.getPath());
    }

    /**
     * The values built in code are checked.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEffectLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEffectTiming(-1, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEffectTiming(0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEffectTiming(1, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEffectTiming(1, 0.0, Double.NaN));
        final ParticleDefinition particles = new ParticleDefinitionBuilder().build();
        final ParticleEffectTiming timing = new ParticleEffectTiming(1, 0.0, 0.0);
        assertThrows(IllegalArgumentException.class,
                     () -> new ParticleEffectPart(null, null, 1, timing, 0.0, 0.0, 0));
        assertThrows(IllegalArgumentException.class,
                     () -> new ParticleEffectPart(particles, null, 0, timing, 0.0, 0.0, 0));
        assertThrows(IllegalArgumentException.class,
                     () -> new ParticleEffectPart(particles, null, 1, null, 0.0, 0.0, 0));
        assertThrows(IllegalArgumentException.class,
                     () -> new ParticleEffectPart(particles, null, 1, timing, Double.NaN, 0.0, 0));
        final List<ParticleEffectPart> empty = List.of();
        assertThrows(IllegalArgumentException.class, () -> new ParticleEffectDefinition(empty));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEffectDefinition(null));
        final List<ParticleEffectPart> hole = Collections.singletonList(null);
        assertThrows(IllegalArgumentException.class, () -> new ParticleEffectDefinition(hole));
    }
}
