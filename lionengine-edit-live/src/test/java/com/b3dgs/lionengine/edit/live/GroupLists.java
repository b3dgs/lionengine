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
package com.b3dgs.lionengine.edit.live;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A format with lists of groups for the tests of the inspector (ADR-0356): {@code layers}, a {@code basic} list of
 * groups with a {@code name}, a {@code basic} group {@code factor} and a {@code depth} not {@code basic};
 * {@code tiles}, a list of groups without name, not {@code basic}.
 */
final class GroupLists
{
    /** Key of the file. */
    static final ResourceKey KEY = new ResourceKey("data/layers.json");
    /** The format. */
    static final String FORMAT = "test.layers";
    /** The file: the sky with its factor x, the plain with both factors and its depth, one tile. */
    static final String FILE = """
        {
          "format": "test.layers",
          "version": 1,
          "layers": [
            {"name": "sky", "factor": {"x": 0.1}},
            {"name": "plain", "factor": {"x": 0.5, "y": 1.0}, "depth": 3}
          ],
          "tiles": [
            {"speed": 2.0}
          ]
        }
        """;
    /** The schema of a factor. */
    static final Schema FACTOR = new Schema();
    /** The schema of a layer. */
    static final Schema LAYER = new Schema();
    /** The schema of a tile. */
    static final Schema TILE = new Schema();
    /** The schema of the file. */
    static final Schema SCHEMA = new Schema();
    /** The layers. */
    static final Parameter<List<Configuration>> LAYERS;
    /** The tiles. */
    static final Parameter<List<Configuration>> TILES;
    /** The edit format, accepting every file its schema accepts. */
    static final EditFormat EDIT_FORMAT;

    static
    {
        FACTOR.real("x").description("X.").min(0.0).max(2.0).step(0.01).defaultValue(Double.valueOf(1.0));
        FACTOR.real("y").description("Y.").min(0.0).max(2.0).step(0.01).defaultValue(Double.valueOf(1.0));
        LAYER.text("name").description("Name.").required();
        LAYER.object("factor", FACTOR).description("Factor.").basic().defaultValue(null);
        LAYER.integer("depth").description("Depth.").defaultValue(Integer.valueOf(1));
        TILE.real("speed").description("Speed.").min(0.0).basic().defaultValue(Double.valueOf(1.0));
        SCHEMA.choice("format", FORMAT).description("Kind.").required();
        SCHEMA.integer("version").description("Version.").min(1).required();
        LAYERS = SCHEMA.object("layers", LAYER).list().description("Layers.").basic().defaultValue(List.of());
        TILES = SCHEMA.object("tiles", TILE).list().description("Tiles.").defaultValue(List.of());
        SCHEMA.close();
        EDIT_FORMAT = new EditFormat(FORMAT, SCHEMA, (root, resources, key) ->
        {
            // Accepts every file the schema accepts.
        });
    }

    /**
     * Private constructor.
     */
    private GroupLists()
    {
        throw new UnsupportedOperationException();
    }
}
