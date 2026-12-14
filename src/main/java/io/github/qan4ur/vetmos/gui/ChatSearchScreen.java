package io.github.qan4ur.vetmos.gui;

import io.github.qan4ur.vetmos.modules.client.ChatTweaks;
import io.github.qan4ur.vetmos.modules.client.StreamerMode;
import io.github.qan4ur.vetmos.util.Lang;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.List;
import java.util.Locale;

/** Snapshot only. Filtering the result list never sends or replays chat. */
public final class ChatSearchScreen extends Screen {
    private final Screen parent;
    private final ChatTweaks chat;
    private final SearchField input = new SearchField();
    private final List<String> all;
    private List<String> rows;
    private int offset, count, copied = -1;
    private String last = "";

    public ChatSearchScreen(Screen parent, ChatTweaks chat) {
        super(Text.literal("Vetmos"));
        this.parent = parent;
        this.chat = chat;
        rows = all = chat.history();
        input.placeholder = () -> Lang.isEnglish() ? "Search chat" : "Поиск по чату";
        input.setFocused(true);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void close() { client.setScreen(parent); }

    @Override public void render(DrawContext c, int mx, int my, float delta) {
        if (StreamerMode.active() || !chat.isEnabled() || client.world == null) { close(); return; }
        Anim.frame();
        int w = Math.min(470, width - 20), x = (width - w) / 2;
        Paint.round(c, x, 12, w, height - 24, 9, 0xfa101010);
        input.x = x + 9;
        input.y = 21;
        input.w = w - 119;
        input.h = 18;
        input.render(c, mx, my);
        String query = input.text().strip().toLowerCase(Locale.ROOT);
        if (!query.equals(last)) {
            last = query;
            offset = 0;
            rows = all.stream().filter(r -> r.toLowerCase(Locale.ROOT).contains(query)).toList();
            copied = -1;
        }
        String label = chat.blocked().isEmpty() ? (Lang.isEnglish() ? "Mute phrase" : "Скрыть фразу")
            : (Lang.isEnglish() ? "Clear filter" : "Снять фильтр");
        ButtonWidget.draw(c, input.x + input.w + 5, 21, 96, 18, label, 0, 0);
        count = Math.max(1, (height - 83) / 15);
        offset = Math.clamp(offset, 0, Math.max(0, rows.size() - count));
        for (int i = offset; i < Math.min(rows.size(), offset + count); i++) {
            int y = 46 + 15 * (i - offset);
            if (Paint.inside(mx, my, x + 6, y, w - 12, 15)) Paint.round(c, x + 6, y, w - 12, 15, 4, 0x24ffffff);
            Paint.text(c, Paint.trim(rows.get(i), w - 32), x + 11, y + 3, Palette.TEXT);
            if (copied == i) Paint.text(c, "✓", x + w - 16, y + 3, Palette.TEXT);
        }
        String hint = rows.size() + (Lang.isEnglish() ? "  ·  Click to copy  ·  Esc" : "  ·  ЛКМ копировать  ·  Esc");
        Paint.text(c, Paint.trim(hint, w - 22), x + 11, height - 29, Palette.TEXT_MUTED);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return true;
        if (Paint.inside(x, y, input.x + input.w + 5, 21, 96, 18)) {
            chat.filter(chat.blocked().isEmpty() ? input.text() : "");
            return true;
        }
        if (input.mouseClicked(x, y, button)) return true;
        int index = offset + (int) ((y - 46) / 15);
        if (y >= 46 && index < Math.min(rows.size(), offset + count) && x >= input.x && x <= input.x + input.w + 101) {
            client.keyboard.setClipboard(rows.get(index));
            copied = index;
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        offset -= (int) Math.signum(dy) * 3;
        return true;
    }
    @Override public boolean charTyped(char c, int mods) { input.setFocused(true); return input.charTyped(c); }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        return input.keyPressed(key) || super.keyPressed(key, scan, mods);
    }
}
