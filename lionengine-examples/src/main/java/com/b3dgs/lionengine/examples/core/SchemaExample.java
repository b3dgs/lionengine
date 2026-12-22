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
package com.b3dgs.lionengine.examples.core;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * Declares the parameters of the factories of a registry in schemas, reads a definition file through them, and lists
 * them as an editor does (REQ-EDIT-002, ADR-0331, REQ-DEF-001 to REQ-DEF-003).
 *
 * <p>
 * Steps: declare each parameter once, as a constant of its factory, in a {@link Schema}: its type, description, unit,
 * range, flags, then its default or {@code required()}; register each factory with its schema
 * ({@link Registry#register(String, Schema, com.b3dgs.lionengine.RegistryFactory)}); read each value through its
 * {@link Parameter}, which gives the default of a missing member and refuses a missing required member, a wrong type,
 * a value out of range or not in the list with the file, line, column, JSON path, id and parameter; read the schema of
 * each id back from the registry ({@link Registry#getIds()}, {@link Registry#getSchema(String)}), as an editor builds
 * its fields. The file itself is read as in {@link DefinitionExample}, its kind and version through the header a
 * schema declares for a format ({@link Schema#header(String, int)}, ADR-0458). Headless; {@link #main(String[])} logs
 * the result.
 * </p>
 *
 * <p>
 * The staff shows the two types of ADR-0338: a map whose keys are data, here one of a list of spells
 * ({@link com.b3dgs.lionengine.ParameterBuilder#map(Parameter.Type, String...)}), and a group of {@link Alternatives},
 * members that exclude each other: its area is a circle of a radius or a line of a width, one of the two. The factory
 * reads which alternative is present, then the members of that one only.
 * </p>
 *
 * @since 11.0.0
 */
public final class SchemaExample
{
    /** Kind of the definition file. */
    public static final String FORMAT = "example.armory";
    /** Newest version of the definition file this example reads. */
    public static final int VERSION = 1;
    /** Registry id of a sword. */
    public static final String SWORD = "example:sword";
    /** Registry id of a bow. */
    public static final String BOW = "example:bow";
    /** Registry id of a staff. */
    public static final String STAFF = "example:staff";
    /** Definition file of the example, as it would be stored under {@code resources}. */
    public static final String ARMORY = """
        {
          "format": "example.armory",
          "version": 1,
          "weapons": [
            {"type": "example:sword", "parameters": {"damage": 12, "element": "fire"}},
            {"type": "example:bow", "parameters": {"damage": 7, "range": 30.0}}
          ]
        }""";

    /** Damage of a weapon parameter. */
    private static final String DAMAGE = "damage";
    /** Description of the damage. */
    private static final String DAMAGE_DESCRIPTION = "Damage per hit.";
    /** Element of a weapon without element. */
    private static final String NO_ELEMENT = "none";
    /** Fire element and spell. */
    private static final String FIRE = "fire";
    /** Ice element and spell. */
    private static final String ICE = "ice";
    /** Longest reach of a sword, in meters. */
    private static final double MAX_REACH = 3.0;
    /** Increment of the reach an editor offers, in meters. */
    private static final double REACH_STEP = 0.25;
    /** Description of the size of an area. */
    private static final String AREA_DESCRIPTION = "Size of the area of a cast.";

    /** The members of the root of the file every format shares. */
    private static final Schema ROOT_SCHEMA = new Schema();
    /** The header of the file: its kind and its version. */
    private static final FormatHeader HEADER = ROOT_SCHEMA.header(FORMAT, VERSION);

    /** The parameters of a sword. */
    private static final Schema SWORD_SCHEMA = new Schema();
    /** Damage of a sword: required, from 1, shown first. */
    private static final Parameter<Integer> SWORD_DAMAGE = SWORD_SCHEMA.integer(DAMAGE)
                                                                       .description(DAMAGE_DESCRIPTION)
                                                                       .min(1)
                                                                       .basic()
                                                                       .required();
    /** Reach of a sword, in meters, one by default. */
    private static final Parameter<Double> SWORD_REACH = SWORD_SCHEMA.real("reach")
                                                                     .description("Reach of a swing.")
                                                                     .unit(Unit.METERS)
                                                                     .min(0.0)
                                                                     .max(MAX_REACH)
                                                                     .step(REACH_STEP)
                                                                     .defaultValue(1.0);
    /** Element of a sword, one of a list, a value a player may change. */
    private static final Parameter<String> SWORD_ELEMENT = SWORD_SCHEMA.choice("element", NO_ELEMENT, FIRE, ICE)
                                                                       .description("Element of the blade.")
                                                                       .playerEditable("weapon.element")
                                                                       .defaultValue(NO_ELEMENT);

    /** The parameters of a bow. */
    private static final Schema BOW_SCHEMA = new Schema();
    /** Damage of a bow: required, from 1, shown first. */
    private static final Parameter<Integer> BOW_DAMAGE = BOW_SCHEMA.integer(DAMAGE)
                                                                   .description(DAMAGE_DESCRIPTION)
                                                                   .min(1)
                                                                   .basic()
                                                                   .required();
    /** Range of a bow, in meters, required. */
    private static final Parameter<Double> BOW_RANGE = BOW_SCHEMA.real("range")
                                                                 .description("Range of a shot.")
                                                                 .unit(Unit.METERS)
                                                                 .min(0.0)
                                                                 .required();

    /** The parameters of a staff. */
    private static final Schema STAFF_SCHEMA = new Schema();
    /** Damage of a staff: required, from 1, shown first. */
    private static final Parameter<Integer> STAFF_DAMAGE = STAFF_SCHEMA.integer(DAMAGE)
                                                                       .description(DAMAGE_DESCRIPTION)
                                                                       .min(1)
                                                                       .basic()
                                                                       .required();
    /** Mana cost of each spell of a staff: a map keyed by one of a list, none by default. */
    private static final Parameter<Map<String, Integer>> SPELLS = STAFF_SCHEMA.integer("spells")
                                                                              .min(0)
                                                                              .map(Parameter.Type.CHOICE, FIRE, ICE)
                                                                              .description("Mana cost of each spell.")
                                                                              .defaultValue(Map.of());
    /** Radius of a circle area, in meters. */
    private static final Parameter<Double> STAFF_RADIUS = STAFF_SCHEMA.real("radius")
                                                                      .description(AREA_DESCRIPTION)
                                                                      .unit(Unit.METERS)
                                                                      .min(0.0)
                                                                      .required();
    /** Width of a line area, in meters. */
    private static final Parameter<Double> STAFF_WIDTH = STAFF_SCHEMA.real("width")
                                                                     .description(AREA_DESCRIPTION)
                                                                     .unit(Unit.METERS)
                                                                     .min(0.0)
                                                                     .required();
    /** Area of a staff: a circle of a radius, or a line of a width. */
    private static final Alternatives STAFF_AREA = STAFF_SCHEMA.alternatives("area")
                                                               .description("Area of a cast.")
                                                               .alternative("circle", STAFF_RADIUS)
                                                               .alternative("line", STAFF_WIDTH)
                                                               .required();

    /**
     * Private constructor.
     */
    private SchemaExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the registry of weapons, each factory with its schema, as a game does at startup.
     *
     * @return The registry with the sword and bow factories.
     */
    public static Registry<Weapon> createRegistry()
    {
        final Registry<Weapon> registry = new Registry<>();
        registry.register(SWORD, SWORD_SCHEMA, SchemaExample::createSword);
        registry.register(BOW, BOW_SCHEMA, SchemaExample::createBow);
        registry.register(STAFF, STAFF_SCHEMA, SchemaExample::createStaff);
        return registry;
    }

    /**
     * Reads a definition file and creates its weapons.
     *
     * @param registry The registry of weapon factories.
     * @param utf8 The file content, in UTF-8.
     * @param source The resource key of the file, reported in errors.
     * @return The weapons, in file order.
     * @throws DefinitionException If the file is not a valid armory definition.
     */
    public static List<Weapon> load(Registry<Weapon> registry, byte[] utf8, String source)
    {
        final Configuration armory = new Configuration(new JsonReader().read(utf8, source).asObject());
        HEADER.read(armory);
        final JsonArray items = armory.getArray("weapons");
        final int count = items.size();
        final List<Weapon> weapons = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final Configuration item = new Configuration(items.get(i).asObject());
            weapons.add(registry.create(item.getString("type"), item.getObject("parameters")));
            item.checkAllRead();
        }
        armory.checkAllRead();
        return weapons;
    }

    /**
     * Describes the parameters of each id of a registry, one line per parameter, as an editor lists its fields.
     *
     * @param registry The registry.
     * @return The lines, in registration then declaration order: id, name, type, unit, range, default or required;
     *         then each group of alternatives: id, name, each alternative with its members; an id registered without
     *         a schema has none.
     */
    public static List<String> describe(Registry<?> registry)
    {
        final List<String> lines = new ArrayList<>();
        for (final String id : registry.getIds())
        {
            final Schema schema = registry.getSchema(id);
            if (schema != null)
            {
                for (int i = 0; i < schema.getCount(); i++)
                {
                    lines.add(id + ' ' + describe(schema.get(i)));
                }
                for (int i = 0; i < schema.getAlternativesCount(); i++)
                {
                    lines.add(id + ' ' + describe(schema.getAlternatives(i)));
                }
            }
        }
        return lines;
    }

    /**
     * Runs the example: loads the armory, logs each weapon, then the schema of each id.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final Registry<Weapon> registry = createRegistry();
        final List<Weapon> weapons = load(registry, ARMORY.getBytes(StandardCharsets.UTF_8), "armory.json");
        for (int i = 0; i < weapons.size(); i++)
        {
            final Weapon weapon = weapons.get(i);
            log.log(LogLevel.INFO, "Weapon damage:", weapon.damage());
            log.log(LogLevel.INFO, "Weapon reach in meters:", weapon.reach());
        }
        for (final String line : describe(registry))
        {
            log.log(LogLevel.INFO, line);
        }
    }

    /**
     * Describes a parameter.
     *
     * @param parameter The parameter.
     * @return Its name, type, unit, range, then its default or {@code required}.
     */
    private static String describe(Parameter<?> parameter)
    {
        final StringBuilder line = new StringBuilder(parameter.getName()).append(' ').append(parameter.getType());
        if (parameter.getUnit() != Unit.NONE)
        {
            line.append(' ').append(parameter.getUnit());
        }
        if (parameter.getMin() != null)
        {
            line.append(" min ").append(parameter.getMin());
        }
        if (parameter.getMax() != null)
        {
            line.append(" max ").append(parameter.getMax());
        }
        if (parameter.isRequired())
        {
            line.append(" required");
        }
        else
        {
            line.append(" default ").append(parameter.getDefault());
        }
        return line.toString();
    }

    /**
     * Describes a group of alternatives.
     *
     * @param group The group.
     * @return Its name, then each alternative with its members.
     */
    private static String describe(Alternatives group)
    {
        final StringBuilder line = new StringBuilder(group.getName()).append(" one of");
        for (int i = 0; i < group.getCount(); i++)
        {
            line.append(' ').append(group.getAlternative(i));
            for (final Parameter<?> member : group.getMembers(i))
            {
                line.append(' ').append(member.getName());
            }
        }
        return line.toString();
    }

    /**
     * Factory of {@link #SWORD}: each value read through its parameter.
     *
     * @param configuration The parameters.
     * @return The sword.
     * @throws DefinitionException If a parameter is invalid.
     */
    private static Weapon createSword(Configuration configuration)
    {
        return new Weapon("sword",
                          SWORD_DAMAGE.readInt(configuration),
                          SWORD_REACH.readDouble(configuration),
                          SWORD_ELEMENT.read(configuration));
    }

    /**
     * Factory of {@link #BOW}: each value read through its parameter.
     *
     * @param configuration The parameters.
     * @return The bow.
     * @throws DefinitionException If a parameter is invalid.
     */
    private static Weapon createBow(Configuration configuration)
    {
        return new Weapon("bow", BOW_DAMAGE.readInt(configuration), BOW_RANGE.readDouble(configuration), NO_ELEMENT);
    }

    /**
     * Factory of {@link #STAFF}: reads which area is present, then its member only; its reach is the size of the area,
     * its element the first spell, {@code none} without spell.
     *
     * @param configuration The parameters.
     * @return The staff.
     * @throws DefinitionException If a parameter is invalid, or the area is missing or given twice.
     */
    private static Weapon createStaff(Configuration configuration)
    {
        final int damage = STAFF_DAMAGE.readInt(configuration);
        final Map<String, Integer> spells = SPELLS.read(configuration);
        final double reach;
        if (STAFF_AREA.read(configuration) == 0)
        {
            reach = STAFF_RADIUS.readDouble(configuration);
        }
        else
        {
            reach = STAFF_WIDTH.readDouble(configuration);
        }
        final String element;
        if (spells.isEmpty())
        {
            element = NO_ELEMENT;
        }
        else
        {
            element = spells.keySet().iterator().next();
        }
        return new Weapon("staff", damage, reach, element);
    }

    /**
     * Weapon created from a definition: the common type of the registry.
     *
     * @param name The weapon name.
     * @param damage The damage per hit, positive.
     * @param reach The reach in meters.
     * @param element The element of the weapon.
     * @since 11.0.0
     */
    public record Weapon(String name, int damage, double reach, String element)
    {
        // Value type of the example.
    }
}
