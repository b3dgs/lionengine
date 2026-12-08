#!/usr/bin/env python3
"""Writes the files of the example LdtkLevelExample (ADR-0264, ADR-0267): the tileset image of a cave and an LDtk
project of one level drawn with it.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-ldtk-assets.py

Deterministic: the same files on every run. Standard library only. The files are drawn and written by this script,
not saved by LDtk: the project follows the layout of an LDtk 1.5 project (JSON version 1.5.3, one world, the level
held in the project), so that the example reads what a game reads.

The level, 12 by 8 cells of 16 pixels: a back wall; rock around a room, its floor topped with grass, a plank platform,
moss stacked on three floor tiles (two tiles in one cell), a slope rising to the right wall; stalactites, a stalagmite
(a stalactite flipped vertically), two torches (the right one flipped horizontally) and a crystal. The tiles of the
enum value Solid (rock, rock top) are solid, those of One_way (plank) one-way platforms, those of Slope slopes, with
their heights in the custom data of the tile, {"slope-left": 0, "slope-right": 1}. The entities: the start of the
player; a bat with a speed (Float) and a path (Array<Point>); a lever; a door with a reference to the lever (EntityRef)
and a lock (Bool); a chest on the plank with its loot (an enum value), its icon (the crystal tile, Tile), its gold
(Int) and its tint (Color).
"""
import json
import os
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
FOLDER = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "examples", "tilemap", "ldtk")
IMAGE = "cave.png"
PROJECT = "cave.ldtk"
TILE = 16
COLUMNS = 4
ROWS = 3
WIDTH = 12
HEIGHT = 8
CLEAR = (0, 0, 0, 0)

# Tiles of the tileset, by index.
ROCK, ROCK_TOP, PLANK, WALL, MOSS, CRYSTAL, TORCH, STALACTITE, SLOPE = range(9)
GRASS = (70, 150, 60, 255)

# Unique ids of the definitions.
UID_TILESET = 1
UID_ENUM = 2
UID_BACKGROUND = 3
UID_GROUND = 4
UID_DECOR = 5
UID_ENTITIES = 6
UID_START = 7
UID_LEVEL = 8
UID_BAT = 9
UID_LEVER = 10
UID_DOOR = 11
UID_CHEST = 12
UID_ITEM = 13
UID_SPEED = 14
UID_PATH = 15
UID_TARGET = 16
UID_LOCKED = 17
UID_LOOT = 18
UID_ICON = 19
UID_GOLD = 20
UID_TINT = 21


def iid(number):
    """Returns a fixed instance identifier in the form LDtk writes."""
    return "6c1f0a%02d-b4e2-11ef-8a3d-5f1c2b7e9d%02d" % (number, number)


def rock(x, y):
    """Returns a rock pixel, a fixed speckle over a brown gray."""
    shade = 72 + ((x * 7 + y * 13 + (x * y) % 5) % 4) * 10
    return (shade, shade - 8, shade - 20, 255)


def draw_tile(tile, x, y):
    """Returns the pixel (x, y) of a tile, y down; a tile past the last one is clear."""
    if tile == ROCK:
        return rock(x, y)
    if tile == ROCK_TOP:
        return GRASS if y < 3 else rock(x, y)
    if tile == SLOPE:
        surface = TILE - 1 - x
        if y < surface:
            return CLEAR
        return GRASS if y < surface + 3 else rock(x, y)
    if tile == PLANK:
        if y >= 5:
            return CLEAR
        return (60, 36, 20, 255) if y in (0, 4) or x % 8 == 0 else (150, 100, 52, 255)
    if tile == WALL:
        mortar = y % 8 == 7 or (x + (4 if (y // 8) % 2 else 0)) % 8 == 7
        return (36, 40, 56, 255) if mortar else (52, 58, 78, 255)
    if tile == MOSS:
        drop = y < 2 or (y < 5 and x % 5 == 1) or (y < 7 and x % 5 == 3)
        return (90, 190, 70, 255) if drop else CLEAR
    if tile == CRYSTAL:
        inside = abs(x - 7.5) + abs(y - 9.5) <= 6
        return (120, 230, 240, 255) if inside else CLEAR
    if tile == TORCH:
        if 4 <= x <= 6 and 7 <= y <= 15:
            return (110, 70, 30, 255)
        if 3 <= x <= 9 and 1 <= y <= 6 and abs(x - 6) + abs(y - 4) <= 3:
            return (250, 200, 60, 255) if abs(x - 6) + abs(y - 4) <= 1 else (240, 110, 30, 255)
        return CLEAR
    if tile == STALACTITE:
        half = max(0, 6 - y // 2)
        return (120, 112, 100, 255) if abs(x - 7.5) <= half else CLEAR
    if tile < COLUMNS * ROWS:
        return CLEAR
    raise ValueError(tile)


def png(width, height, pixel):
    """Encodes an RGBA image as a PNG file."""
    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    raw = b"".join(b"\x00" + bytes(channel for x in range(width) for channel in pixel(x, y)) for y in range(height))
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b""))


def image():
    """Returns the tileset image: the tiles in rows of COLUMNS."""
    def pixel(x, y):
        tile = (y // TILE) * COLUMNS + x // TILE
        return draw_tile(tile, x % TILE, y % TILE)

    return png(COLUMNS * TILE, ROWS * TILE, pixel)


def tile(column, row, number, flips=0):
    """Returns a tile instance at a cell, row 0 at the top."""
    return {"px": [column * TILE, row * TILE], "src": [(number % COLUMNS) * TILE, (number // COLUMNS) * TILE],
            "f": flips, "t": number, "d": [row * WIDTH + column], "a": 1}


def background():
    return [tile(x, y, WALL) for y in range(1, HEIGHT - 2) for x in range(1, WIDTH - 1)]


def ground():
    tiles = []
    for y in range(HEIGHT):
        for x in range(WIDTH):
            if y == HEIGHT - 2 and 0 < x < WIDTH - 1:
                tiles.append(tile(x, y, ROCK_TOP))
            elif y in (0, HEIGHT - 1) or x in (0, WIDTH - 1):
                tiles.append(tile(x, y, ROCK))
    tiles.extend(tile(x, 3, PLANK) for x in range(4, 8))
    tiles.extend(tile(x, HEIGHT - 2, MOSS) for x in (2, 3, 8))
    tiles.append(tile(WIDTH - 2, HEIGHT - 3, SLOPE))
    return tiles


def decor():
    return [tile(3, 1, STALACTITE), tile(9, 1, STALACTITE), tile(6, 5, STALACTITE, 2), tile(1, 2, TORCH),
            tile(10, 2, TORCH, 1), tile(9, 5, CRYSTAL)]


def layer(name, kind, number, definition, tileset, tiles=(), entities=()):
    """Returns a layer instance of the level."""
    return {"__identifier": name, "__type": kind, "__cWid": WIDTH, "__cHei": HEIGHT, "__gridSize": TILE,
            "__opacity": 1, "__pxTotalOffsetX": 0, "__pxTotalOffsetY": 0, "__tilesetDefUid": tileset,
            "__tilesetRelPath": IMAGE if tileset else None, "iid": iid(number), "levelId": UID_LEVEL,
            "layerDefUid": definition, "pxOffsetX": 0, "pxOffsetY": 0, "visible": True, "optionalRules": [],
            "intGridCsv": [], "autoLayerTiles": [], "seed": 4242 + number, "overrideTilesetUid": None,
            "gridTiles": list(tiles), "entityInstances": list(entities)}


def field(name, kind, value, uid, tile_value=None):
    """Returns a field instance of an entity."""
    return {"__identifier": name, "__type": kind, "__value": value, "__tile": tile_value, "defUid": uid,
            "realEditorValues": []}


def entity(name, number, cell, size, pivot, definition, fields=()):
    """Returns an entity whose top-left cell is (x, y), row 0 at the top, of a size in cells, placed by its pivot."""
    x, y = cell
    width, height = size
    px = [int((x + pivot[0] * width) * TILE), int((y + pivot[1] * height) * TILE)]
    return {"__identifier": name, "__grid": [x, y], "__pivot": list(pivot), "__tags": [], "__tile": None,
            "__smartColor": "#BE4A2F", "iid": iid(number), "width": width * TILE, "height": height * TILE,
            "defUid": definition, "px": px, "fieldInstances": list(fields), "__worldX": px[0], "__worldY": px[1]}


def rect(number):
    """Returns the rectangle of a tile of the tileset, as LDtk gives a Tile field."""
    return {"tilesetUid": UID_TILESET, "x": (number % COLUMNS) * TILE, "y": (number // COLUMNS) * TILE, "w": TILE,
            "h": TILE}


def entities():
    """Returns the entities: the start, a bat, a lever, a door that names the lever, a chest on the plank."""
    feet = (0.5, 1)
    path = [{"cx": 3, "cy": 2}, {"cx": 8, "cy": 2}, {"cx": 8, "cy": 4}]
    lever = {"entityIid": iid(22), "layerIid": iid(1), "levelIid": iid(10), "worldIid": iid(1)}
    return [
        entity("Start", 20, (2, HEIGHT - 3), (1, 1), feet, UID_START),
        entity("Bat", 21, (3, 2), (1, 1), (0.5, 0.5), UID_BAT,
               [field("speed", "Float", 1.5, UID_SPEED), field("path", "Array<Point>", path, UID_PATH)]),
        entity("Lever", 22, (5, HEIGHT - 3), (1, 1), feet, UID_LEVER),
        entity("Door", 23, (7, HEIGHT - 4), (1, 2), feet, UID_DOOR,
               [field("lever", "EntityRef", lever, UID_TARGET), field("locked", "Bool", True, UID_LOCKED)]),
        entity("Chest", 24, (6, 2), (1, 1), feet, UID_CHEST,
               [field("loot", "LocalEnum.Item", "Crystal", UID_LOOT),
                field("icon", "Tile", rect(CRYSTAL), UID_ICON, rect(CRYSTAL)),
                field("gold", "Int", 25, UID_GOLD), field("tint", "Color", "#78E6F0", UID_TINT)]),
    ]


def field_definition(name, kind, internal, uid, array=False):
    return {"identifier": name, "__type": kind, "uid": uid, "type": internal, "isArray": array, "canBeNull": False}


def entity_definition(name, uid, size, pivot, fields=()):
    return {"identifier": name, "uid": uid, "tags": [], "width": size[0] * TILE, "height": size[1] * TILE,
            "color": "#BE4A2F", "pivotX": pivot[0], "pivotY": pivot[1], "tilesetId": None, "tileRect": None,
            "fieldDefs": list(fields)}


def layer_definition(name, kind, uid, tileset):
    return {"__type": kind, "identifier": name, "type": kind, "uid": uid, "gridSize": TILE, "displayOpacity": 1,
            "pxOffsetX": 0, "pxOffsetY": 0, "tilesetDefUid": tileset, "intGridValues": [], "autoRuleGroups": []}


def project():
    """Returns the project, its layers listed from the top one, as LDtk lists them."""
    layers = [
        layer("Entities", "Entities", 1, UID_ENTITIES, None, entities=entities()),
        layer("Decor", "Tiles", 2, UID_DECOR, UID_TILESET, decor()),
        layer("Ground", "Tiles", 3, UID_GROUND, UID_TILESET, ground()),
        layer("Background", "Tiles", 4, UID_BACKGROUND, UID_TILESET, background()),
    ]
    level = {"identifier": "Cave", "iid": iid(10), "uid": UID_LEVEL, "worldX": 0, "worldY": 0, "worldDepth": 0,
             "pxWid": WIDTH * TILE, "pxHei": HEIGHT * TILE, "__bgColor": "#1E1E28", "bgColor": None,
             "useAutoIdentifier": False, "bgRelPath": None, "bgPos": None, "bgPivotX": 0.5, "bgPivotY": 0.5,
             "__smartColor": "#8E8E93", "__bgPos": None, "externalRelPath": None, "fieldInstances": [],
             "layerInstances": layers, "__neighbours": []}
    tileset = {"__cWid": COLUMNS, "__cHei": ROWS, "identifier": "Cave_tiles", "uid": UID_TILESET, "relPath": IMAGE,
               "embedAtlas": None, "pxWid": COLUMNS * TILE, "pxHei": ROWS * TILE, "tileGridSize": TILE,
               "spacing": 0, "padding": 0, "tags": [], "tagsSourceEnumUid": UID_ENUM,
               "enumTags": [{"enumValueId": "Solid", "tileIds": [ROCK, ROCK_TOP]},
                            {"enumValueId": "One_way", "tileIds": [PLANK]},
                            {"enumValueId": "Slope", "tileIds": [SLOPE]}],
               "customData": [{"tileId": SLOPE, "data": json.dumps({"slope-left": 0, "slope-right": 1})}],
               "savedSelections": [], "cachedPixelData": None}
    collision = {"identifier": "Collision", "uid": UID_ENUM,
                 "values": [{"id": "Solid", "tileRect": None, "color": 13421772},
                            {"id": "One_way", "tileRect": None, "color": 10053171},
                            {"id": "Slope", "tileRect": None, "color": 6732650}],
                 "iconTilesetUid": None, "externalRelPath": None, "externalFileChecksum": None, "tags": []}
    item = {"identifier": "Item", "uid": UID_ITEM,
            "values": [{"id": "Crystal", "tileRect": rect(CRYSTAL), "color": 7923440},
                       {"id": "Gold", "tileRect": None, "color": 16766720}],
            "iconTilesetUid": UID_TILESET, "externalRelPath": None, "externalFileChecksum": None, "tags": []}
    feet = (0.5, 1)
    things = [
        entity_definition("Start", UID_START, (1, 1), feet),
        entity_definition("Bat", UID_BAT, (1, 1), (0.5, 0.5),
                          [field_definition("speed", "Float", "F_Float", UID_SPEED),
                           field_definition("path", "Array<Point>", "F_Point", UID_PATH, True)]),
        entity_definition("Lever", UID_LEVER, (1, 1), feet),
        entity_definition("Door", UID_DOOR, (1, 2), feet,
                          [field_definition("lever", "EntityRef", "F_EntityRef", UID_TARGET),
                           field_definition("locked", "Bool", "F_Bool", UID_LOCKED)]),
        entity_definition("Chest", UID_CHEST, (1, 1), feet,
                          [field_definition("loot", "LocalEnum.Item", "F_Enum(%d)" % UID_ITEM, UID_LOOT),
                           field_definition("icon", "Tile", "F_Tile", UID_ICON),
                           field_definition("gold", "Int", "F_Int", UID_GOLD),
                           field_definition("tint", "Color", "F_Color", UID_TINT)]),
    ]
    definitions = [
        layer_definition("Entities", "Entities", UID_ENTITIES, None),
        layer_definition("Decor", "Tiles", UID_DECOR, UID_TILESET),
        layer_definition("Ground", "Tiles", UID_GROUND, UID_TILESET),
        layer_definition("Background", "Tiles", UID_BACKGROUND, UID_TILESET),
    ]
    return {"__header__": {"fileType": "LDtk Project JSON", "app": "LDtk", "appVersion": "1.5.3"},
            "iid": iid(0), "jsonVersion": "1.5.3", "appBuildId": 473703, "nextUid": 22,
            "identifierStyle": "Capitalize", "toc": [], "worldLayout": "Free", "worldGridWidth": 256,
            "worldGridHeight": 256, "defaultLevelWidth": WIDTH * TILE, "defaultLevelHeight": HEIGHT * TILE,
            "defaultPivotX": 0, "defaultPivotY": 0, "defaultGridSize": TILE, "bgColor": "#1E1E28",
            "externalLevels": False, "exportTiled": False, "simplifiedExport": False, "flags": [],
            "defs": {"layers": definitions, "entities": things, "tilesets": [tileset], "enums": [collision, item],
                     "externalEnums": [], "levelFields": []},
            "levels": [level], "worlds": [], "dummyWorldIid": iid(1)}


def main():
    os.makedirs(FOLDER, exist_ok=True)
    with open(os.path.join(FOLDER, IMAGE), "wb") as output:
        output.write(image())
    with open(os.path.join(FOLDER, PROJECT), "w", encoding="utf-8", newline="\n") as output:
        json.dump(project(), output, indent="\t")
        output.write("\n")


if __name__ == "__main__":
    main()
