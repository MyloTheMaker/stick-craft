package dev.stickcraft.desktop;

import java.awt.image.BufferedImage;

/** Something in a slot: from your real inventory, or an endless one when there is no game. */
final class Item {
    String id = "", name = "", kind = "";
    /** -1 = as many as you like. */
    int count = -1;
    Tile tile; BufferedImage icon;

    static Item of(String kind, String name, String pic) { Item i = new Item(); i.id = "tool:" + name; i.kind = kind; i.name = name; i.icon = pic == null ? null : Assets.get(pic); return i; }
    static Item of(Tile t) { Item i = new Item(); i.id = t.id; i.kind = "block"; i.name = t.label; i.tile = t; return i; }
    boolean none() { return id.isEmpty() || count == 0; }

    Actor.Tool tool() {
        return none() ? Actor.Tool.FISTS : switch (kind) {
            case "sword" -> Actor.Tool.SWORD; case "pick" -> Actor.Tool.PICK; case "bow" -> Actor.Tool.BOW; case "pen" -> Actor.Tool.PEN; case "eraser" -> Actor.Tool.ERASER;
            case "hand" -> Actor.Tool.HAND; case "staff" -> Actor.Tool.STAFF; case "block" -> Actor.Tool.BLOCK; default -> Actor.Tool.ITEM;
        };
    }
}
