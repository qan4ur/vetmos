package io.github.qan4ur.vetmos.modules.hud.info;

import net.minecraft.util.math.BlockPos;
import io.github.qan4ur.vetmos.util.Lang;
import io.github.qan4ur.vetmos.util.ChatUtil;
import io.github.qan4ur.vetmos.config.ConfigManager;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;

public class MarkerHud extends InfoHudModule {
    private final Map<String, BlockPos> points = new LinkedHashMap<>();
    private String scope;
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    public MarkerHud() {
        super("marker-hud", "Метки", "Направление и расстояние до точек и места смерти. Команда .mark X Y Z [имя].");
    }


    @Override public io.github.qan4ur.vetmos.hud.HudPosition defaultHudPosition() {
        return new io.github.qan4ur.vetmos.hud.HudPosition(io.github.qan4ur.vetmos.hud.HudPosition.AnchorX.LEFT,
            io.github.qan4ur.vetmos.hud.HudPosition.AnchorY.CENTER, 5, 0);
    }

    private Path file() { return ConfigManager.dir().resolve("markers").resolve(scope + ".json"); }

    private void loadScope() {
        if (mc.world == null) return;
        var entry = mc.getCurrentServerEntry();
        String server = entry != null ? "server:" + entry.address.toLowerCase(Locale.ROOT)
            : mc.getServer() != null ? "local:" + mc.getServer().getSavePath(net.minecraft.util.WorldSavePath.ROOT) : "local";
        String key = UUID.nameUUIDFromBytes((server + "|" + mc.world.getRegistryKey().getValue())
            .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        if (key.equals(scope)) return;
        scope = key;
        points.clear();
        if (!Files.isRegularFile(file())) return;
        try {
            var data = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            for (var item : data.entrySet()) {
                if (points.size() == 12) break;
                points.put(item.getKey(), BlockPos.fromLong(item.getValue().getAsLong()));
            }
        } catch (RuntimeException | java.io.IOException ex) {
            io.github.qan4ur.vetmos.Vetmos.LOG.warn("Cannot load waypoints", ex);
        }
    }

    private void savePoints() {
        JsonObject data = new JsonObject();
        points.forEach((key, value) -> data.addProperty(key, value.asLong()));
        try {
            Files.createDirectories(file().getParent());
            Path tmp = file().resolveSibling(scope + ".tmp");
            Files.writeString(tmp, data.toString());
            Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException ex) {
            ChatUtil.error(Lang.isEnglish() ? "Could not save waypoints" : "Не удалось сохранить метки");
        }
    }

    public void pin(double x, double y, double z) { pin(x, y, z, "◇"); }

    private void pin(double x, double y, double z, String name) {
        if (mc.world == null) return;
        loadScope();
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || Math.abs(x) > 30000000 ||
            Math.abs(z) > 30000000 || Math.abs(y) > 2047 || name.length() > 24 || points.size() >= 12 && !points.containsKey(name)) {
            ChatUtil.error(Lang.isEnglish() ? "Check coordinates, name and limit (12)" : "Проверьте координаты, имя и лимит (12)");
            return;
        }
        points.put(name, BlockPos.ofFloored(x, y, z));
        savePoints();
        setEnabled(true);
    }

    public void command(String[] args) {
        if (mc.world == null) return;
        loadScope();
        if (args.length == 1 && args[0].equalsIgnoreCase("clear")) points.clear();
        else if (args.length >= 1 && args[0].equalsIgnoreCase("remove"))
            points.remove(args.length == 1 ? "◇" : String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        else {
            if (args.length < 3) { ChatUtil.info(".mark X Y Z [name] | .mark remove [name] | .mark clear"); return; }
            pin(Double.parseDouble(args[0]), Double.parseDouble(args[1]), Double.parseDouble(args[2]),
                args.length == 3 ? "◇" : String.join(" ", Arrays.copyOfRange(args, 3, args.length)));
            return;
        }
        savePoints();
    }

    private net.minecraft.client.world.ClientWorld loaded;
    @Override public void onTick() {
        if (mc.world != loaded) { loadScope(); loaded = mc.world; }
    }
    @Override public void onLeave() { points.clear(); scope = null; loaded = null; }
    @Override protected void onDisable() { onLeave(); }
    @Override protected boolean hasContent() {
        return !points.isEmpty() || mc.player.getLastDeathPos().filter(p -> p.dimension().equals(mc.world.getRegistryKey())).isPresent();
    }

    @Override protected void collect(List<Line> out, boolean preview) {
        if (preview) { out.add(new Line("◇", "↗ 128 m")); return; }
        points.forEach((name, pos) -> add(out, name, pos));
        mc.player.getLastDeathPos().filter(p -> p.dimension().equals(mc.world.getRegistryKey())).ifPresent(p -> add(out, "†", p.pos()));
    }

    private void add(List<Line> out, String label, BlockPos pos) {
        var d = pos.toCenterPos().subtract(mc.player.getPos());
        double angle = Math.toDegrees(Math.atan2(-d.x, d.z)) - mc.player.getYaw();
        out.add(new Line(label, ARROWS[Math.floorMod(Math.round(angle / 45), 8)] + " " + Math.round(d.length()) + " m"));
    }
}
