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
package com.b3dgs.lionengine.composition.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests the check of {@link LevelObjects}: the values of the objects of a level checked by the reader over the
 * registries of the game, each refused value located in the level file, creating nothing (REQ-EDIT-008, ADR-0383,
 * decision 9 of the level format).
 */
final class LevelObjectsCheckTest
{
    /** The path of the object of index 0 of the tests. */
    private static final String OBJECT = "$.layers[1].objects[0]";

    /**
     * Creates the test.
     */
    LevelObjectsCheckTest()
    {
        super();
    }

    /**
     * Returns the objects refused by the check, the path of the error and the line of the faulty value.
     *
     * @return The cases: the object, the JSON path of the error.
     */
    static Stream<Arguments> refused()
    {
        final String crate = "{\"file\": \"objects/crate.json\", \"x\": 1.0, \"y\": 1.0, \"values\": ";
        final String coin = "{\"id\": \"game:coin\", \"x\": 1.0, \"y\": 1.0, \"values\": ";
        final String rich = "{\"id\": \"game:rich\", \"x\": 1.0, \"y\": 1.0, \"values\": {\"label\": \"a\", ";
        return Stream.of(Arguments.of(crate + "{\"lionengine:collidable\": {\"width\": \"wide\"}}}",
                                      OBJECT + ".values['lionengine:collidable'].width"),
                         Arguments.of(crate + "{\"lionengine:movable\": {}}}",
                                      OBJECT + ".values['lionengine:movable']"),
                         Arguments.of(coin + "{\"points\": 0}}", OBJECT + ".values.points"),
                         Arguments.of(coin + "{\"points\": \"many\"}}", OBJECT + ".values.points"),
                         Arguments.of(coin + "{\"points\": 2, \"color\": 1}}", OBJECT + ".values.color"),
                         Arguments.of("{\"id\": \"game:bat\", \"x\": 1.0, \"y\": 1.0}", OBJECT + ".id"),
                         Arguments.of("{\"id\": \"game:rich\", \"x\": 1.0, \"y\": 1.0}", OBJECT),
                         Arguments.of(rich + "\"goal\": {\"x\": 1, \"z\": 1}}}", OBJECT + ".values.goal.z"),
                         Arguments.of(rich + "\"goal\": {}}}", OBJECT + ".values.goal"),
                         Arguments.of(rich + "\"checkpoints\": [{\"x\": 1}, {\"z\": 1, \"x\": 1}]}}",
                                      OBJECT + ".values.checkpoints[1].z"),
                         Arguments.of(rich + "\"scores\": {\"a\": {\"x\": 1, \"z\": 1}}}}",
                                      OBJECT + ".values.scores.a.z"),
                         Arguments.of(rich + "\"bonus\": {\"x\": 1, \"z\": 1}}}", OBJECT + ".values.bonus.z"),
                         Arguments.of(rich + "\"bonus\": \"big\"}}", OBJECT + ".values.bonus"),
                         Arguments.of(rich + "\"weather\": \"rain\", \"night\": true}}", OBJECT + ".values.night"),
                         Arguments.of(rich + "\"night\": 3}}", OBJECT + ".values.night"));
    }

    /**
     * Each refused value is located in the level file, at its place, and nothing is created.
     *
     * @param object The object of the level.
     * @param path The JSON path of the error.
     */
    @ParameterizedTest
    @MethodSource("refused")
    void testRefused(String object, String path)
    {
        final LevelGame game = new LevelGame();
        final JsonValue root = LevelGame.json(LevelGame.level(object));
        final ValuesCheck check = game.getCheck();

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, check));

        assertEquals(LevelGame.SOURCE, error.getSource(), error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(4, error.getLine(), error.getMessage());
        game.getWorld().flush();
        assertEquals(0, game.getWorld().getObjectCount());
        assertTrue(game.getCoins().isEmpty());
    }

    /**
     * Valid values are accepted: over an object file, of a kind, of every kind of parameter, of a kind without
     * schema; no factory of a kind is called and nothing is created.
     */
    @Test
    void testAccepted()
    {
        final LevelGame game = new LevelGame();
        final String rich = "{\"id\": \"game:rich\", \"x\": 1.0, \"y\": 1.0, \"values\": {\"label\": \"a\","
                            + " \"goal\": {\"x\": 1}, \"checkpoints\": [{\"x\": 2}], \"scores\": {\"a\": {\"x\": 3}},"
                            + " \"bonus\": {\"x\": 4}, \"night\": true, \"comment\": \"A note.\"}}";

        final Level level = game.read(LevelGame.level("{\"file\": \"objects/crate.json\", \"x\": 1.0, \"y\": 1.0,"
                                                      + " \"values\": {\"lionengine:collidable\": {\"width\": 2}}}",
                                                      "{\"file\": \"objects/ball.json\", \"x\": 1.0, \"y\": 1.0}",
                                                      "{\"id\": \"game:coin\", \"x\": 1.0, \"y\": 1.0}",
                                                      rich,
                                                      "{\"id\": \"game:rich\", \"x\": 1.0, \"y\": 1.0, \"values\":"
                                                            + " {\"label\": \"b\", \"bonus\": 2.5}}",
                                                      "{\"id\": \"game:free\", \"x\": 1.0, \"y\": 1.0,"
                                                                                       + " \"values\": {\"any\": 1}}"));

        assertEquals(6, ((ObjectLayer) level.layers().get(1)).objects().size());
        assertTrue(game.getCoins().isEmpty());
        game.getWorld().flush();
        assertEquals(0, game.getWorld().getObjectCount());
    }

    /**
     * A required value missing from an object without values is located at the object, naming the parameter.
     */
    @Test
    void testMissingAtObject()
    {
        final LevelGame game = new LevelGame();
        final JsonValue root = LevelGame.json(LevelGame.level("{\"id\": \"game:rich\", \"x\": 1.0, \"y\": 1.0}"));
        final ValuesCheck check = game.getCheck();

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, check));

        assertTrue(error.getMessage().startsWith(LevelValues.ERROR_MISSING + "label"), error.getMessage());
        assertEquals("label", error.getParameter());
        assertEquals(LevelGame.RICH, error.getId());
        assertNotNull(error.getCause());
    }

    /**
     * An object file that is missing is refused with the error of its key, and a file that is not valid in that file.
     */
    @Test
    void testFiles()
    {
        final LevelGame game = new LevelGame();
        final JsonValue missing = LevelGame.json(LevelGame.level("{\"file\": \"objects/gone.json\", \"x\": 1.0,"
                                                                 + " \"y\": 1.0}"));
        final JsonValue broken = LevelGame.json(LevelGame.level("{\"file\": \"objects/broken.json\", \"x\": 1.0,"
                                                                + " \"y\": 1.0}"));
        final ValuesCheck check = game.getCheck();

        assertThrows(ResourceException.class, () -> LevelReader.read(missing, null, check));
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(broken, null, check));
        assertEquals(LevelGame.BROKEN.path(), error.getSource(), error.getMessage());
    }

    /**
     * The check refuses a missing argument.
     */
    @Test
    void testRefusedArguments()
    {
        final LevelGame game = new LevelGame();
        final Resources resources = game.getResources();
        final TraitFactoryRegistry traits = game.getTraits();
        final Registry<LevelObjectKind> kinds = game.getKinds();

        assertThrows(IllegalArgumentException.class, () -> LevelObjects.check(null, traits, kinds));
        assertThrows(IllegalArgumentException.class, () -> LevelObjects.check(resources, null, kinds));
        assertThrows(IllegalArgumentException.class, () -> LevelObjects.check(resources, traits, null));
    }
}
