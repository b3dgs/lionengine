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
package com.b3dgs.lionengine.level;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the level format: a format read by a reader is not a registry, so the binding
 * names an id per schema of the format and creates each as the reader does (REQ-EDIT-002, REQ-EDIT-008, ADR-0331,
 * ADR-0380).
 *
 * <p>
 * The level ({@code level}) is written without layer, its layers bound alone, and read with a schema of its properties
 * declaring the member the suite writes in a free value. The suite writes the text {@value SchemaContract#TEXT} as the
 * row of a tile layer and a rectangle of a size of {@code 0}: both checks stay in code, the cells of a row and the size
 * of a rectangle, and both are the last value read, so the binding accepts exactly those refusals, with every member
 * read (the rows and the size of a rectangle of a valid file are checked by {@link LevelReaderTest}); the same for the
 * size of the area of a checkpoint or an exit (REQ-EDIT-014, ADR-0428), and for the members of a hexagonal grid given
 * to diamonds (REQ-MAP-028), the grid of the level being a hexagonal one.
 * </p>
 */
final class LevelSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String LEVEL = "level";
    /** Id of a layer. */
    private static final String LAYER = "layer";
    /** Id of an object. */
    private static final String OBJECT = "object";
    /** Id of a shape. */
    private static final String SHAPE = "shape";
    /** Id of an entry. */
    private static final String ENTRY = "entry";
    /** Id of a checkpoint. */
    private static final String CHECKPOINT = "checkpoint";
    /** Id of an exit. */
    private static final String EXIT = "exit";
    /** Id of the grid. */
    private static final String GRID = "grid";
    /** Id of a particle emitter. */
    private static final String EMITTER = "emitter";
    /** The heights of the ground. */
    private static final String HEIGHTS = "heights";
    /** The schema of the properties: the member of the free value the suite writes. */
    private static final Schema PROPERTIES = new Schema();

    static
    {
        PROPERTIES.text(TEXT).description("A property.").required();
        PROPERTIES.close();
    }

    /**
     * Reads, accepting only the refusal of a row or of the size of a rectangle, checked in code after every member is
     * read.
     *
     * @param reading The reading.
     */
    private static void tolerant(Runnable reading)
    {
        try
        {
            reading.run();
        }
        catch (final DefinitionException exception)
        {
            final String parameter = exception.getParameter();
            final boolean row = LevelSchema.ROWS.getName().equals(parameter)
                                && exception.getMessage().startsWith(TileRows.ERROR_CELL);
            final boolean rectangle = parameter != null
                                      && parameter.endsWith(LevelSchema.RECTANGLE.getName())
                                      && exception.getMessage().startsWith(LayerFile.ERROR_RECTANGLE);
            final boolean area = parameter != null
                                 && parameter.endsWith(LevelSchema.CHECKPOINT_AREA.getName())
                                 && exception.getMessage().startsWith(LevelPlaces.ERROR_AREA);
            final boolean grid = exception.getMessage().startsWith(LevelGrid.ERROR_HEXAGONAL);
            final boolean heights = exception.getMessage().startsWith(HeightRows.ERROR_HEIGHT);
            if (!row && !rectangle && !area && !grid && !heights)
            {
                throw exception;
            }
        }
    }

    /**
     * Creates the test.
     */
    LevelSchemaContractTest()
    {
        super();
    }

    @Override
    protected List<String> getIds()
    {
        return List.of(LEVEL, LAYER, OBJECT, SHAPE, ENTRY, CHECKPOINT, EXIT, GRID, HEIGHTS, EMITTER);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return switch (id)
        {
            case LEVEL -> LevelSchema.SCHEMA;
            case LAYER -> LevelSchema.LAYER;
            case OBJECT -> LevelSchema.OBJECT;
            case SHAPE -> LevelSchema.SHAPE;
            case ENTRY -> LevelSchema.ENTRY;
            case CHECKPOINT -> LevelSchema.CHECKPOINT;
            case EXIT -> LevelSchema.EXIT;
            case GRID -> LevelSchema.GRID;
            case HEIGHTS -> LevelSchema.HEIGHTS;
            default -> LevelSchema.EMITTER;
        };
    }

    @Override
    protected String getValues(String id)
    {
        final String values;
        if (LEVEL.equals(id))
        {
            values = "{\"layers\": [], \"grid\": {\"shape\": \"HEXAGONAL\", \"cellWidth\": 4, \"cellHeight\": 4,"
                     + " \"stagger\": \"ODD_ROWS\"}}";
        }
        else
        {
            values = "{}";
        }
        return values;
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        switch (id)
        {
            case LEVEL -> tolerant(() -> LevelFile.read(parameters, PROPERTIES, null, null, null));
            case LAYER -> tolerant(() -> LayerFile.read(parameters, 1, 1, null, null, new LevelPlaces()));
            case OBJECT -> LayerFile.readObject(parameters);
            case SHAPE -> tolerant(() -> LayerFile.readShape(parameters));
            case ENTRY -> LevelPlaces.readEntry(parameters);
            case CHECKPOINT -> tolerant(() -> LevelPlaces.readCheckpoint(parameters));
            case EXIT -> tolerant(() -> LevelPlaces.readExit(parameters));
            case GRID -> tolerant(() -> LevelFile.readGrid(parameters, 1, 1));
            case HEIGHTS -> tolerant(() -> HeightRows.read(parameters, 1, 1));
            default -> LevelFile.readEmitter(parameters);
        }
        parameters.checkAllRead();
    }
}
