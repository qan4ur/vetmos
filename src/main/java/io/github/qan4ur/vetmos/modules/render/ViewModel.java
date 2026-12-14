package io.github.qan4ur.vetmos.modules.render;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;

public final class ViewModel extends Module {
    public ViewModel() {
        super("view-model", "Положение рук", "Перемещение, наклон и размер предмета в каждой руке.", Category.RENDER);
        Lang.en(name, "View model");
        Lang.en(name + "#desc", "Position, angle and size per hand.");
    }

    public final Hand right = new Hand("Правая", "right");
    public final Hand left = new Hand("Левая", "left");

    public final class Hand {
        public final DoubleSetting x, y, z, angle, size;
        Hand(String group, String key) {
            x = decimal(group, key + "-x", "X", "По горизонтали", 0, -1, 1);
            y = decimal(group, key + "-y", "Y", "По вертикали", 0, -1, 1);
            z = decimal(group, key + "-z", "Z", "Глубина", 0, -1, 1);
            angle = decimal(group, key + "-angle", "Поворот", "Угол в градусах", 0, -180, 180, 0);
            size = decimal(group, key + "-size", "Размер", "Размер предмета", 1, .25, 2);
        }
    }

    public static void transform(net.minecraft.item.ItemDisplayContext side, net.minecraft.client.util.math.MatrixStack m) {
        ViewModel v = ModuleManager.get(ViewModel.class);
        if (v == null || !v.isEnabled()) return;
        Hand hand = switch (side) {
            case FIRST_PERSON_RIGHT_HAND -> v.right;
            case FIRST_PERSON_LEFT_HAND -> v.left;
            default -> null;
        };
        if (hand == null) return;
        m.translate(hand.x.getFloat(), hand.y.getFloat(), hand.z.getFloat());
        m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(hand.angle.getFloat()));
        float s = hand.size.getFloat();
        m.scale(s, s, s);
    }
}
