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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.render.BlendMode;

/**
 * Tests of {@link ParticleDefinitionBuilder} and {@link ParticleDefinition}: the defaults, the values stored by each
 * setter, the refused values that change nothing and the independence of the definitions built (REQ-PART-002,
 * REQ-PART-003, ADR-0211).
 */
final class ParticleDefinitionBuilderTest
{
    /** Tolerance of the comparisons. */
    private static final double EPSILON = 1.0e-12;

    /**
     * Creates a refusal case.
     *
     * @param name The name of the case.
     * @param call The refused call.
     * @return The arguments of the test.
     */
    private static Arguments refusal(String name, Consumer<ParticleDefinitionBuilder> call)
    {
        return Arguments.of(name, call);
    }

    /**
     * Provides the refused calls.
     *
     * @return The cases.
     */
    static Stream<Arguments> refusals()
    {
        final ParticleRange negative = ParticleRange.of(-1.0);
        final ParticleRange zero = ParticleRange.of(0.0);
        final ParticleRange one = ParticleRange.of(1.0);
        return Stream.of(refusal("rate negative", b -> b.rate(-1.0)),
                         refusal("rate NaN", b -> b.rate(Double.NaN)),
                         refusal("area null", b -> b.area(null, 1.0, 1.0)),
                         refusal("area width negative", b -> b.area(ParticleArea.CIRCLE, -1.0, 1.0)),
                         refusal("area height negative", b -> b.area(ParticleArea.CIRCLE, 1.0, -1.0)),
                         refusal("area width infinite", b -> b.area(ParticleArea.CIRCLE, Double.POSITIVE_INFINITY, 1.0)),
                         refusal("area height infinite", b -> b.area(ParticleArea.CIRCLE, 1.0, Double.POSITIVE_INFINITY)),
                         refusal("direction NaN", b -> b.direction(Double.NaN, 90.0)),
                         refusal("spread negative", b -> b.direction(45.0, -1.0)),
                         refusal("spread above turn", b -> b.direction(45.0, 361.0)),
                         refusal("spread NaN", b -> b.direction(45.0, Double.NaN)),
                         refusal("speed null", b -> b.speed(null)),
                         refusal("speed negative", b -> b.speed(negative)),
                         refusal("life null", b -> b.life(null)),
                         refusal("life zero", b -> b.life(zero)),
                         refusal("gravity x NaN", b -> b.gravity(Double.NaN, -1.0)),
                         refusal("gravity y infinite", b -> b.gravity(1.0, Double.POSITIVE_INFINITY)),
                         refusal("drag negative", b -> b.drag(-0.5)),
                         refusal("drag NaN", b -> b.drag(Double.NaN)),
                         refusal("contact null", b -> b.ground(null, 1, 0.25, 0.25)),
                         refusal("bounces negative", b -> b.ground(ParticleContact.STAY, -1, 0.25, 0.25)),
                         refusal("restitution above", b -> b.ground(ParticleContact.STAY, 1, 1.1, 0.25)),
                         refusal("restitution NaN", b -> b.ground(ParticleContact.STAY, 1, Double.NaN, 0.25)),
                         refusal("friction below", b -> b.ground(ParticleContact.STAY, 1, 0.25, -0.1)),
                         refusal("friction NaN", b -> b.ground(ParticleContact.STAY, 1, 0.25, Double.NaN)),
                         refusal("size start null", b -> b.size(null, one)),
                         refusal("size end null", b -> b.size(one, null)),
                         refusal("size start negative", b -> b.size(negative, one)),
                         refusal("size end negative", b -> b.size(one, negative)),
                         refusal("opacity start below", b -> b.opacity(-0.1, 0.5)),
                         refusal("opacity end above", b -> b.opacity(0.5, 1.1)),
                         refusal("opacity start NaN", b -> b.opacity(Double.NaN, 0.5)),
                         refusal("opacity end NaN", b -> b.opacity(0.5, Double.NaN)),
                         refusal("easing null", b -> b.easing(null)),
                         refusal("rotation null", b -> b.rotation(null, one)),
                         refusal("spin null", b -> b.rotation(one, null)),
                         refusal("frames first negative", b -> b.frames(-1, 3, ParticleFrames.LIFE)),
                         refusal("frames last below first", b -> b.frames(4, 3, ParticleFrames.LIFE)),
                         refusal("frames choice null", b -> b.frames(1, 3, null)),
                         refusal("blend null", b -> b.blend(null)));
    }

    /**
     * Checks that a definition holds the default values.
     *
     * @param definition The definition.
     */
    private static void assertDefaults(ParticleDefinition definition)
    {
        assertEquals(0.0, definition.getRate(), EPSILON);
        assertEquals(ParticleArea.POINT, definition.getArea());
        assertEquals(0.0, definition.getAreaWidth(), EPSILON);
        assertEquals(0.0, definition.getAreaHeight(), EPSILON);
        assertEquals(0.0, definition.getDirection(), EPSILON);
        assertEquals(360.0, definition.getSpread(), EPSILON);
        assertEquals(ParticleRange.of(1.0), definition.getSpeed());
        assertEquals(ParticleRange.of(1.0), definition.getLife());
        assertEquals(0.0, definition.getGravityX(), EPSILON);
        assertEquals(0.0, definition.getGravityY(), EPSILON);
        assertEquals(0.0, definition.getDrag(), EPSILON);
        assertEquals(ParticleContact.DIE, definition.getContact());
        assertEquals(0, definition.getBounces());
        assertEquals(0.5, definition.getRestitution(), EPSILON);
        assertEquals(0.5, definition.getFriction(), EPSILON);
        assertEquals(ParticleRange.of(0.25), definition.getSizeStart());
        assertEquals(ParticleRange.of(0.25), definition.getSizeEnd());
        assertEquals(0xFFFFFF, definition.getColorStart());
        assertEquals(0xFFFFFF, definition.getColorEnd());
        assertEquals(1.0, definition.getOpacityStart(), EPSILON);
        assertEquals(1.0, definition.getOpacityEnd(), EPSILON);
        assertEquals(Easing.LINEAR, definition.getEasing());
        assertEquals(ParticleRange.of(0.0), definition.getRotation());
        assertEquals(ParticleRange.of(0.0), definition.getSpin());
        assertFalse(definition.isAligned());
        assertEquals(0, definition.getFirstFrame());
        assertEquals(0, definition.getLastFrame());
        assertEquals(ParticleFrames.RANDOM, definition.getFrames());
        assertEquals(BlendMode.NORMAL, definition.getBlend());
    }

    /**
     * Creates the test.
     */
    ParticleDefinitionBuilderTest()
    {
        super();
    }

    /**
     * A fresh builder gives the documented defaults.
     */
    @Test
    void testDefaults()
    {
        assertDefaults(new ParticleDefinitionBuilder().build());
    }

    /**
     * Each setter of what a particle is thrown with, and of what moves it, stores its values.
     */
    @Test
    void testMotionSetters()
    {
        final ParticleRange speed = new ParticleRange(2.0, 4.0);
        final ParticleRange life = new ParticleRange(0.5, 1.5);

        final ParticleDefinition definition = new ParticleDefinitionBuilder().rate(25.0)
                                                                             .area(ParticleArea.RECTANGLE, 2.0, 3.0)
                                                                             .direction(90.0, 45.0)
                                                                             .speed(speed)
                                                                             .life(life)
                                                                             .gravity(0.5, -9.8)
                                                                             .drag(0.75)
                                                                             .ground(ParticleContact.STAY,
                                                                                     3,
                                                                                     0.25,
                                                                                     0.75)
                                                                             .build();

        assertEquals(25.0, definition.getRate(), EPSILON);
        assertEquals(ParticleArea.RECTANGLE, definition.getArea());
        assertEquals(2.0, definition.getAreaWidth(), EPSILON);
        assertEquals(3.0, definition.getAreaHeight(), EPSILON);
        assertEquals(90.0, definition.getDirection(), EPSILON);
        assertEquals(45.0, definition.getSpread(), EPSILON);
        assertEquals(speed, definition.getSpeed());
        assertEquals(life, definition.getLife());
        assertEquals(0.5, definition.getGravityX(), EPSILON);
        assertEquals(-9.8, definition.getGravityY(), EPSILON);
        assertEquals(0.75, definition.getDrag(), EPSILON);
        assertEquals(ParticleContact.STAY, definition.getContact());
        assertEquals(3, definition.getBounces());
        assertEquals(0.25, definition.getRestitution(), EPSILON);
        assertEquals(0.75, definition.getFriction(), EPSILON);
    }

    /**
     * Each setter of what a particle looks like stores its values.
     */
    @Test
    void testLookSetters()
    {
        final ParticleRange sizeStart = new ParticleRange(0.1, 0.2);
        final ParticleRange sizeEnd = new ParticleRange(0.0, 0.05);
        final ParticleRange rotation = new ParticleRange(-10.0, 10.0);
        final ParticleRange spin = new ParticleRange(30.0, 60.0);

        final ParticleDefinition definition = new ParticleDefinitionBuilder().size(sizeStart, sizeEnd)
                                                                             .color(0xFF8000, 0x400000)
                                                                             .opacity(0.9, 0.0)
                                                                             .easing(Easing.SINE_IN_OUT)
                                                                             .rotation(rotation, spin)
                                                                             .frames(2, 5, ParticleFrames.LIFE)
                                                                             .blend(BlendMode.ADDITIVE)
                                                                             .build();

        assertEquals(sizeStart, definition.getSizeStart());
        assertEquals(sizeEnd, definition.getSizeEnd());
        assertEquals(0xFF8000, definition.getColorStart());
        assertEquals(0x400000, definition.getColorEnd());
        assertEquals(0.9, definition.getOpacityStart(), EPSILON);
        assertEquals(0.0, definition.getOpacityEnd(), EPSILON);
        assertEquals(Easing.SINE_IN_OUT, definition.getEasing());
        assertEquals(rotation, definition.getRotation());
        assertEquals(spin, definition.getSpin());
        assertEquals(2, definition.getFirstFrame());
        assertEquals(5, definition.getLastFrame());
        assertEquals(ParticleFrames.LIFE, definition.getFrames());
        assertEquals(BlendMode.ADDITIVE, definition.getBlend());
    }

    /**
     * The color drops the alpha byte.
     */
    @Test
    void testColorDropsAlpha()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().color(0xAB123456, 0xCD654321).build();

        assertEquals(0x123456, definition.getColorStart());
        assertEquals(0x654321, definition.getColorEnd());
    }

    /**
     * The limits of the accepted values are accepted.
     */
    @Test
    void testLimits()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().direction(-720.0, 0.0)
                                                                             .opacity(0.0, 1.0)
                                                                             .life(ParticleRange.of(0.001))
                                                                             .speed(ParticleRange.of(0.0))
                                                                             .build();

        assertEquals(-720.0, definition.getDirection(), EPSILON);
        assertEquals(0.0, definition.getSpread(), EPSILON);
        assertEquals(0.0, definition.getOpacityStart(), EPSILON);
        assertEquals(1.0, definition.getOpacityEnd(), EPSILON);
        assertEquals(0.001, definition.getLife().min(), EPSILON);
        assertEquals(0.0, definition.getSpeed().max(), EPSILON);
    }

    /**
     * A refused call throws and leaves the previous (default) values.
     *
     * @param name The name of the case.
     * @param call The refused call.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void testRefusals(String name, Consumer<ParticleDefinitionBuilder> call)
    {
        final ParticleDefinitionBuilder builder = new ParticleDefinitionBuilder();

        assertThrows(IllegalArgumentException.class, () -> call.accept(builder), name);
        assertDefaults(builder.build());
    }

    /**
     * A refused call leaves the values set by an earlier call.
     */
    @Test
    void testRefusalKeepsPrevious()
    {
        final ParticleDefinitionBuilder builder = new ParticleDefinitionBuilder().rate(10.0)
                                                                                 .area(ParticleArea.CIRCLE, 1.0, 2.0);

        assertThrows(IllegalArgumentException.class, () -> builder.rate(-5.0));
        assertThrows(IllegalArgumentException.class, () -> builder.area(ParticleArea.RECTANGLE, 5.0, -1.0));
        final ParticleDefinition definition = builder.build();

        assertEquals(10.0, definition.getRate(), EPSILON);
        assertEquals(ParticleArea.CIRCLE, definition.getArea());
        assertEquals(1.0, definition.getAreaWidth(), EPSILON);
        assertEquals(2.0, definition.getAreaHeight(), EPSILON);
    }

    /**
     * The builder builds twice, and a later setter does not change a definition already built.
     */
    @Test
    void testBuildTwice()
    {
        final ParticleDefinitionBuilder builder = new ParticleDefinitionBuilder().rate(5.0);
        final ParticleDefinition first = builder.build();

        builder.rate(50.0).blend(BlendMode.ADDITIVE);
        final ParticleDefinition second = builder.build();

        assertNotSame(first, second);
        assertEquals(5.0, first.getRate(), EPSILON);
        assertEquals(BlendMode.NORMAL, first.getBlend());
        assertEquals(50.0, second.getRate(), EPSILON);
        assertEquals(BlendMode.ADDITIVE, second.getBlend());
    }
}
