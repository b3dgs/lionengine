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
 * Tests of the game data of levels in {@link EditorRegistry} (level-format.md, "Game data of the editor", ADR-0384):
 * the schema of the level properties, the registry of the object kinds, the import table and the sprites of the object
 * kinds, their defaults and their refusals.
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

        assertNull(registry.getLevels().getProperties());
        assertEquals(List.of(), registry.getLevels().getObjectIds());
        assertNull(registry.getLevels().getObjectSchema(MONSTER));
        assertNull(registry.getLevels().getObjectSchema(null));
        assertEquals(List.of(), registry.getLevels().getImports());
        assertNull(registry.getLevels().getSprite(MONSTER));
        assertNull(registry.getLevels().getSprite(null));
    }

    /**
     * Test the schema of the level properties: given closed, replaced by a second call, a {@code null} refused.
     */
    @Test
    void testLevelProperties()
    {
        final EditorRegistry registry = new EditorRegistry();
        final LevelData levels = registry.getLevels();
        final Schema first = schema("timeLimit");
        final Schema second = schema("gravity");
        final ParameterBuilder<Integer> late = first.integer("late").description("Declared after.");

        registry.getLevels().setProperties(first);

        assertSame(first, registry.getLevels().getProperties());
        assertThrows(IllegalStateException.class, late::required);

        registry.getLevels().setProperties(second);

        assertSame(second, registry.getLevels().getProperties());
        assertThrows(IllegalArgumentException.class, () -> levels.setProperties(null));
        assertSame(second, registry.getLevels().getProperties());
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
        final LevelData levels = registry.getLevels();
        final Registry<String> kinds = new Registry<>();
        final Schema monster = schema("kind");
        kinds.register(MONSTER, monster, values -> MONSTER);

        registry.getLevels().setObjects(kinds);
        kinds.register(COIN, values -> COIN);

        assertEquals(List.of(MONSTER, COIN), registry.getLevels().getObjectIds());
        assertSame(monster, registry.getLevels().getObjectSchema(MONSTER));
        assertNull(registry.getLevels().getObjectSchema(COIN));
        assertNull(registry.getLevels().getObjectSchema("game:other"));
        assertNull(registry.getLevels().getObjectSchema("not an id"));
        final List<String> ids = registry.getLevels().getObjectIds();
        assertThrows(UnsupportedOperationException.class, () -> ids.add(COIN));
        assertThrows(IllegalArgumentException.class, () -> levels.setObjects(null));
        assertEquals(List.of(MONSTER, COIN), registry.getLevels().getObjectIds());
    }

    /**
     * Test the import table: entries of a type alone and of a type with the value of a property, to a file or an id,
     * in registration order; an entry selecting the same objects refused, the table unmodifiable.
     */
    @Test
    void testImports()
    {
        final EditorRegistry registry = new EditorRegistry();
        final LevelData levels = registry.getLevels();
        final LevelImport post = new LevelImport(BODY, DEFINITION, "post", POST, null);
        final LevelImport crate = new LevelImport(BODY, DEFINITION, "crate", new ResourceKey("levels/crate.json"), null);
        final LevelImport body = new LevelImport(BODY, null, null, null, MONSTER);
        final LevelImport other = new LevelImport(BODY, DEFINITION, "post", null, COIN);

        registry.getLevels().addImport(post);
        registry.getLevels().addImport(crate);
        registry.getLevels().addImport(body);

        assertEquals(List.of(post, crate, body), registry.getLevels().getImports());
        assertThrows(IllegalArgumentException.class, () -> levels.addImport(other));
        assertThrows(IllegalArgumentException.class, () -> levels.addImport(body));
        assertThrows(IllegalArgumentException.class, () -> levels.addImport(null));
        final List<LevelImport> imports = registry.getLevels().getImports();
        assertThrows(UnsupportedOperationException.class, () -> imports.add(other));
        assertEquals(List.of(post, crate, body), registry.getLevels().getImports());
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
        final LevelData levels = registry.getLevels();
        final ResourceKey sheet = new ResourceKey("sheets/monster.json");

        registry.getLevels().addSprite(MONSTER, sheet, "walk");

        assertEquals(new ObjectSprite(sheet, "walk"), registry.getLevels().getSprite(MONSTER));
        assertNull(registry.getLevels().getSprite(COIN));
        assertThrows(IllegalArgumentException.class, () -> levels.addSprite(MONSTER, sheet, "idle"));
        assertThrows(IllegalArgumentException.class, () -> levels.addSprite(null, sheet, "idle"));
        assertThrows(IllegalArgumentException.class, () -> levels.addSprite("", sheet, "idle"));
        assertThrows(IllegalArgumentException.class, () -> levels.addSprite(COIN, null, "idle"));
        assertThrows(IllegalArgumentException.class, () -> levels.addSprite(COIN, sheet, null));
        assertThrows(IllegalArgumentException.class, () -> levels.addSprite(COIN, sheet, ""));
        assertNull(registry.getLevels().getSprite(COIN));
        assertEquals(new ObjectSprite(sheet, "walk"), registry.getLevels().getSprite(MONSTER));
    }

    /**
     * The names of the marks and the start levels (ADR-0436): none by default, copied when set, replaced by a second
     * call; refused when {@code null}, too many, or holding an empty name or a {@code null}.
     */
    @Test
    void testMarkNamesAndStartLevels()
    {
        final EditorRegistry registry = new EditorRegistry();
        final LevelData levels = registry.getLevels();
        assertTrue(registry.getLevels().getMarkNames().isEmpty());
        assertTrue(registry.getLevels().getStartLevels().isEmpty());

        registry.getLevels().setMarkNames(List.of("hurt", "rope"));
        assertEquals(List.of("hurt", "rope"), registry.getLevels().getMarkNames());
        registry.getLevels().setStartLevels(List.of(new ResourceKey("levels/a.json")));
        assertEquals(List.of(new ResourceKey("levels/a.json")), registry.getLevels().getStartLevels());
        registry.getLevels().setStartLevels(List.of());
        assertTrue(registry.getLevels().getStartLevels().isEmpty());

        final List<String> many = Collections.nCopies(Integer.SIZE + 1, "m");
        final List<String> empty = List.of("");
        final List<String> nothing = Arrays.asList("a", null);
        final List<ResourceKey> noKey = Arrays.asList((ResourceKey) null);
        assertThrows(IllegalArgumentException.class, () -> levels.setMarkNames(null));
        assertThrows(IllegalArgumentException.class, () -> levels.setMarkNames(many));
        assertThrows(IllegalArgumentException.class, () -> levels.setMarkNames(empty));
        assertThrows(IllegalArgumentException.class, () -> levels.setMarkNames(nothing));
        assertThrows(IllegalArgumentException.class, () -> levels.setStartLevels(null));
        assertThrows(IllegalArgumentException.class, () -> levels.setStartLevels(noKey));
        assertEquals(List.of("hurt", "rope"), registry.getLevels().getMarkNames());
    }

    /**
     * The drawings of the game over the view of a level (ADR-0445): none by default, kept in the order added,
     * unmodifiable, {@code null} refused.
     */
    @Test
    void testLevelDrawings()
    {
        final EditorRegistry registry = new EditorRegistry();
        assertTrue(registry.getLevels().getDrawings().isEmpty());
        final LevelDrawing first = (shown, pen) -> pen.line(0.0, 0.0, 1.0, 1.0);
        final LevelDrawing second = (shown, pen) -> pen.circle(0.0, 0.0, 1.0);
        registry.getLevels().addDrawing(first);
        registry.getLevels().addDrawing(second);

        assertEquals(List.of(first, second), registry.getLevels().getDrawings());
        final LevelData hooks = registry.getLevels();
        assertThrows(IllegalArgumentException.class, () -> hooks.addDrawing(null));
        final List<LevelDrawing> drawings = registry.getLevels().getDrawings();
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
        assertNull(registry.getLevels().getPlayFrom());
        final PlayFrom first = start -> assertTrue(start.x() >= 0.0);
        final PlayFrom second = start -> assertTrue(start.y() >= 0.0);
        registry.getLevels().setPlayFrom(first);
        assertSame(first, registry.getLevels().getPlayFrom());
        registry.getLevels().setPlayFrom(second);
        assertSame(second, registry.getLevels().getPlayFrom());
        final LevelData hooks = registry.getLevels();
        assertThrows(IllegalArgumentException.class, () -> hooks.setPlayFrom(null));
        assertSame(second, registry.getLevels().getPlayFrom());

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
