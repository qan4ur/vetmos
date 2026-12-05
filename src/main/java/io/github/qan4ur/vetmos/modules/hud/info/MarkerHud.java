package io.github.qan4ur.vetmos.modules.hud.info;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import java.util.List;

public class MarkerHud extends InfoHudModule {
    private GlobalPos pinned;

    public MarkerHud() {
        super("marker-hud", "Метки", "Расстояние до последней смерти и точки из чата в текущем измерении.");
    }

    public void pin(double x, double y, double z) {
        if (mc.world == null) return;
        pinned = GlobalPos.create(mc.world.getRegistryKey(), BlockPos.ofFloored(x, y, z));
        setEnabled(true);
    }

    @Override public void onLeave() { pinned = null; }
    @Override protected boolean hasContent() {
        return (pinned != null && pinned.dimension().equals(mc.world.getRegistryKey()))
            || mc.player.getLastDeathPos().filter(pos -> pos.dimension().equals(mc.world.getRegistryKey())).isPresent();
    }
    @Override protected void onDisable() { pinned = null; }

    @Override protected void collect(List<Line> out, boolean preview) {
        if (preview) {
            out.add(new Line("◇", "128 m"));
            return;
        }
        add(out, "◇", pinned);
        mc.player.getLastDeathPos().ifPresent(pos -> add(out, "†", pos));
    }

    private void add(List<Line> out, String icon, GlobalPos marker) {
        if (marker != null && marker.dimension().equals(mc.world.getRegistryKey())) {
            long distance = Math.round(mc.player.getPos().distanceTo(marker.pos().toCenterPos()));
            out.add(new Line(icon, distance + " m"));
        }
    }
}
