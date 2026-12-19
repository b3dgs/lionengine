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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the game data of levels in {@link EditorRegistry} (level-format.md batch 6, ADR-0384): the schema of the
 * level properties, the registry of the object kinds, the import table and the sprites of the object kinds, their
 * defaults and their refusals.
 */
final class EditorRegistryLevelsTest
{
    /** The registry id of a monster. */
    private static final String MONSTER = "game:monster";
    /** The registry id of a coin. */
    private static final String COIN = "game:coin";
    /** The Tiled type of a body. */
    private static final String BODY = "body";
    /** The property naming the definition of a body. */
    private static final String DEFINITION = "definition";
    /** The key of the object file of a post. */
    private static final ResourceKey POST = new ResourceKey("levels/post.json");

    /**
     * Returns a schema of one integer parameter.
     *
     * @param name The name of the parameter.
     * @return The schema, open.
     */
    private static Schema schema(String name)
    {
        final Schema schema = new Schema();
        schema.integer(name).description("A value.").defaultValue(Integer.valueOf(1));
        return schema;
    }

    /**
     * Test the defaults of a game that gives no game data of levels: no level properties, no object kind, no import,
     * no sprite of a kind.
     */
    @Test
    void testDefaults()
    {
        final EditorRegistry registry = new EditorRegistry();

        assertNull(registry.getLevelProperties());
        assertEquals(List.of(), registry.getLevelObjectIds());
        assertNull(registry.getLevelObjectSchema(MONSTER));
        assertNull(registry.getLevelObjectSchema(null));
        assertEquals(List.of(), registry.getImports());
        assertNull(registry.getKindSprite(MONSTER));
        assertNull(registry.getKindSprite(null));
    }

    /**
     * Test the schema of the level properties: given closed, replaced by a second call, a {@code null} refused.
     */
    @Test
    void testLevelProperties()
    {
        final EditorRegistry registry = new EditorRegistry();
        final Schema first = schema("timeLimit");
        final Schema second = schema("gravity");
        final ParameterBuilder<Integer> late = first.integer("late").description("Declared after.");

        registry.setLevelProperties(first);

        assertSame(first, registry.getLevelProperties());
        assertThrows(IllegalStateException.class, late::required);

        registry.setLevelProperties(second);

        assertSame(second, registry.getLevelProperties());
        assertThrows(IllegalArgumentException.class, () -> registry.setLevelProperties(null));
        assertSame(second, registry.getLevelProperties());
    }

    /**
     * Test the registry of the object kinds: its ids in registration order, the schema of each, none for an id
     * registered without one or not registered, the ids following the registrations of the game; a {@code null}
     * refused.
     */
    @Test
    void testLevelObjects()
    {
        final EditorRegistry registry = new EditorRegistry();
        final Registry<String> kinds = new Registry<>();
        final Schema monster = schema("kind");
        kinds.register(MONSTER, monster, values -> MONSTER);

        registry.setLevelObjects(kinds);
        kinds.register(COIN, values -> COIN);

        assertEquals(List.of(MONSTER, COIN), registry.getLevelObjectIds());
        assertSame(monster, registry.getLevelObjectSchema(MONSTER));
        assertNull(registry.getLevelObjectSchema(COIN));
        assertNull(registry.getLevelObjectSchema("game:other"));
        assertNull(registry.getLevelObjectSchema("not an id"));
        final List<String> ids = registry.getLevelObjectIds();
        assertThrows(UnsupportedOperationException.class, () -> ids.add(COIN));
        assertThrows(IllegalArgumentException.class, () -> registry.setLevelObjects(null));
        assertEquals(List.of(MONSTER, COIN), registry.getLevelObjectIds());
    }

    /**
     * Test the import table: entries of a type alone and of a type with the value of a property, to a file or an id,
     * in registration order; an entry selecting the same objects refused, the table unmodifiable.
     */
    @Test
    void testImports()
    {
        final EditorRegistry registry = new EditorRegistry();
        final LevelImport post = new LevelImport(BODY, DEFINITION, "post", POST, null);
        final LevelImport crate = new LevelImport(BODY, DEFINITION, "crate", new ResourceKey("levels/crate.json"), null);
        final LevelImport body = new LevelImport(BODY, null, null, null, MONSTER);
        final LevelImport other = new LevelImport(BODY, DEFINITION, "post", null, COIN);

        registry.addImport(post);
        registry.addImport(crate);
        registry.addImport(body);

        assertEquals(List.of(post, crate, body), registry.getImports());
        assertThrows(IllegalArgumentException.class, () -> registry.addImport(other));
        assertThrows(IllegalArgumentException.class, () -> registry.addImport(body));
        assertThrows(IllegalArgumentException.class, () -> registry.addImport(null));
        final List<LevelImport> imports = registry.getImports();
        assertThrows(UnsupportedOperationException.class, () -> imports.add(other));
        assertEquals(List.of(post, crate, body), registry.getImports());
    }

    /**
     * Test the refusals of an entry of the import table: a type missing or empty, a property empty, a value without
     * property or a property without value, an id empty, neither or both of a file and an id.
     */
    @Test
    void testImportRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new LevelImport(null, null, null, POST, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelImport("", null, null, POST, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelImport(BODY, "", "post", POST, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelImport(BODY, null, "post", POST, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelImport(BODY, DEFINITION, null, POST, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelImport(BODY, null, null, null, ""));
        assertThrows(IllegalArgumentException.class, () -> new LevelImport(BODY, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelImport(BODY, null, null, POST, MONSTER));
        assertTrue(new LevelImport(BODY, DEFINITION, "", POST, null).value().isEmpty());
    }

    /**
     * Test the sprites of the object kinds: none when the game gives none, the sheet and the animation it gives by the
     * registry id, a sprite refused when incomplete or given twice.
     */
    @Test
    void testKindSprites()
    {
        final EditorRegistry registry = new EditorRegistry();
        final ResourceKey sheet = new ResourceKey("sheets/monster.json");

        registry.addKindSprite(MONSTER, sheet, "walk");

        assertEquals(new ObjectSprite(sheet, "walk"), registry.getKindSprite(MONSTER));
        assertNull(registry.getKindSprite(COIN));
        assertThrows(IllegalArgumentException.class, () -> registry.addKindSprite(MONSTER, sheet, "idle"));
        assertThrows(IllegalArgumentException.class, () -> registry.addKindSprite(null, sheet, "idle"));
        assertThrows(IllegalArgumentException.class, () -> registry.addKindSprite("", sheet, "idle"));
        assertThrows(IllegalArgumentException.class, () -> registry.addKindSprite(COIN, null, "idle"));
        assertThrows(IllegalArgumentException.class, () -> registry.addKindSprite(COIN, sheet, null));
        assertThrows(IllegalArgumentException.class, () -> registry.addKindSprite(COIN, sheet, ""));
        assertNull(registry.getKindSprite(COIN));
        assertEquals(new ObjectSprite(sheet, "walk"), registry.getKindSprite(MONSTER));
    }

    /**
     * The names of the marks and the start levels (ADR-0436): none by default, copied when set, replaced by a second
     * call; refused when {@code null}, too many, or holding an empty name or a {@code null}.
     */
    @Test
    void testMarkNamesAndStartLevels()
    {
        final EditorRegistry registry = new EditorRegistry();
        assertTrue(registry.getMarkNames().isEmpty());
        assertTrue(registry.getStartLevels().isEmpty());

        registry.setMarkNames(List.of("hurt", "rope"));
        assertEquals(List.of("hurt", "rope"), registry.getMarkNames());
        registry.setStartLevels(List.of(new ResourceKey("levels/a.json")));
        assertEquals(List.of(new ResourceKey("levels/a.json")), registry.getStartLevels());
        registry.setStartLevels(List.of());
        assertTrue(registry.getStartLevels().isEmpty());

        final List<String> many = Collections.nCopies(Integer.SIZE + 1, "m");
        final List<String> empty = List.of("");
        final List<String> nothing = Arrays.asList("a", null);
        final List<ResourceKey> noKey = Arrays.asList((ResourceKey) null);
        assertThrows(IllegalArgumentException.class, () -> registry.setMarkNames(null));
        assertThrows(IllegalArgumentException.class, () -> registry.setMarkNames(many));
        assertThrows(IllegalArgumentException.class, () -> registry.setMarkNames(empty));
        assertThrows(IllegalArgumentException.class, () -> registry.setMarkNames(nothing));
        assertThrows(IllegalArgumentException.class, () -> registry.setStartLevels(null));
        assertThrows(IllegalArgumentException.class, () -> registry.setStartLevels(noKey));
        assertEquals(List.of("hurt", "rope"), registry.getMarkNames());
    }

    /**
     * The drawings of the game over the view of a level (ADR-0445): none by default, kept in the order added,
     * unmodifiable, {@code null} refused.
     */
    @Test
    void testLevelDrawings()
    {
        final EditorRegistry registry = new EditorRegistry();
        assertTrue(registry.getLevelHooks().getDrawings().isEmpty());
        final LevelDrawing first = (shown, pen) -> pen.line(0.0, 0.0, 1.0, 1.0);
        final LevelDrawing second = (shown, pen) -> pen.circle(0.0, 0.0, 1.0);
        registry.getLevelHooks().addDrawing(first);
        registry.getLevelHooks().addDrawing(second);

        assertEquals(List.of(first, second), registry.getLevelHooks().getDrawings());
        final LevelHooks hooks = registry.getLevelHooks();
        assertThrows(IllegalArgumentException.class, () -> hooks.addDrawing(null));
        final List<LevelDrawing> drawings = registry.getLevelHooks().getDrawings();
        assertThrows(UnsupportedOperationException.class, drawings::clear);
    }

    /**
     * The hook playing from a point of a level (ADR-0446): none by default, replaced by a second call, {@code null}
     * refused; a start refused without a level or resources or with a position that is not finite.
     */
    @Test
    void testPlayFrom()
    {
        final EditorRegistry registry = new EditorRegistry();
        assertNull(registry.getLevelHooks().getPlayFrom());
        final PlayFrom first = start -> assertTrue(start.x() >= 0.0);
        final PlayFrom second = start -> assertTrue(start.y() >= 0.0);
        registry.getLevelHooks().setPlayFrom(first);
        assertSame(first, registry.getLevelHooks().getPlayFrom());
        registry.getLevelHooks().setPlayFrom(second);
        assertSame(second, registry.getLevelHooks().getPlayFrom());
        final LevelHooks hooks = registry.getLevelHooks();
        assertThrows(IllegalArgumentException.class, () -> hooks.setPlayFrom(null));
        assertSame(second, registry.getLevelHooks().getPlayFrom());

        final ResourceKey level = new ResourceKey("levels/a.json");
        final Resources resources = new Resources();
        final PlayStart start = new PlayStart(level, resources, 1.5, 2.0);
        assertEquals(level, start.level());
        assertSame(resources, start.resources());
        assertEquals(1.5, start.x());
        assertEquals(2.0, start.y());
        assertThrows(IllegalArgumentException.class, () -> new PlayStart(null, resources, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new PlayStart(level, null, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new PlayStart(level, resources, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class,
                     () -> new PlayStart(level, resources, 0.0, Double.POSITIVE_INFINITY));
    }

    /**
     * The level a drawing is given (ADR-0449): its key, its resources, the level and the selected object; refused
     * without a key, resources or a level.
     */
    @Test
    void testLevelShown()
    {
        final ResourceKey key = new ResourceKey("levels/a.json");
        final Resources resources = new Resources();
        final Level level = new Level(2, 1, 1.0, List.of(), null, null);
        final LevelShown shown = new LevelShown(key, resources, level, null);
        assertEquals(key, shown.key());
        assertSame(resources, shown.resources());
        assertSame(level, shown.level());
        assertNull(shown.selected());
        assertThrows(IllegalArgumentException.class, () -> new LevelShown(null, resources, level, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelShown(key, null, level, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelShown(key, resources, null, null));
    }
}
