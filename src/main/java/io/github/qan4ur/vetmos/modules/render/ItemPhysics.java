package io.github.qan4ur.vetmos.modules.render;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;

public final class ItemPhysics extends Module {
    public ItemPhysics() {
        super("item-physics", "Физика предметов", "Предметы кувыркаются в воздухе и лежат на земле.", Category.RENDER);
        Lang.en(name, "Item physics");
        Lang.en(name + "#desc", "Dropped items tumble and settle on the ground.");
    }

    public final DoubleSetting speed = decimal("Основное", "speed", "Вращение", "Скорость вращения при падении.", 1, 0, 3);
}
