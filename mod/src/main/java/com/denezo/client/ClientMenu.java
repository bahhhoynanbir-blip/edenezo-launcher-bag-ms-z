package com.denezo.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Sağ Shift menüsü: sol kategoriler, orta modül listesi, sağ ayar paneli. Arka plan oyunun kendi blur'ünü kullanır. */
public final class ClientMenu extends Screen {
    private static final int ACC = 0xFFB9A4FF;
    private static final String[] CATS = {"Kozmetik", "Görüş", "Araçlar", "Oyun", "Ekstra"};
    private static final String[] NAV = {"D Market", "Ekran görüntüleri", "Günlük görevler"};

    private static final class Group {
        String title, desc;
        ModListScreen.Row master;
        final List<ModListScreen.Row> subs = new ArrayList<>();
    }

    private final long openedAt = System.nanoTime();
    private final List<Group> groups = new ArrayList<>();
    private int cat = 0, sel = 0, scroll = 0, maxScroll = 0;
    private int px, py, pw, ph, lx, lw, dx, dw, listTop, listBot;
    private static final int CARD = 42;

    public ClientMenu() { super(Component.literal("Denezo Client")); }

    @Override
    public boolean isPauseScreen() { return false; }

    private void build() {
        groups.clear();
        ModListScreen.Reg reg = new ModListScreen.Reg();
        Group cur = null;
        for (int i = 0; i < reg.rows.size(); i++) {
            if (reg.cats.get(i) != cat) continue;
            ModListScreen.Row r = reg.rows.get(i);
            switch (r.kind()) {
                case HEADER -> { cur = new Group(); cur.title = r.label(); groups.add(cur); }
                case MODULE -> {
                    if (cur != null && cur.master == null && cur.subs.isEmpty()) groups.remove(cur);
                    cur = new Group(); cur.title = r.label(); cur.desc = r.desc(); cur.master = r; groups.add(cur);
                }
                default -> {
                    if (cur == null) { cur = new Group(); cur.title = "Genel"; groups.add(cur); }
                    cur.subs.add(r);
                }
            }
        }
        groups.removeIf(g -> g.master == null && g.subs.isEmpty());
        for (Group g : groups) if (g.master == null) g.desc = g.subs.size() + " ayar";
        if (sel >= groups.size()) sel = Math.max(0, groups.size() - 1);
    }

    private int countOn() {
        int c = 0;
        for (Group g : groups) if (g.master != null && g.master.on().getAsBoolean()) c++;
        return c;
    }

    private int moduleCount() {
        int c = 0;
        for (Group g : groups) if (g.master != null) c++;
        return c;
    }

    private void hit(int x, int y, int w, int h, Runnable run) {
        addWidget(Button.builder(Component.empty(), b -> run.run()).bounds(x, y, w, h).build());
    }

    @Override
    protected void init() {
        build();
        pw = Math.min(this.width - 24, 680);
        ph = Math.min(this.height - 24, 390);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;
        lx = px + 12 + 142 + 10;
        lw = 232;
        dx = lx + lw + 10;
        dw = px + pw - 12 - dx;
        listTop = py + 46;
        listBot = py + ph - 12;
        maxScroll = Math.max(0, groups.size() * CARD - (listBot - listTop));
        scroll = Math.min(scroll, maxScroll);

        // sol: kategoriler + kısayollar
        for (int i = 0; i < CATS.length; i++) {
            final int c = i;
            hit(px + 12, py + 58 + i * 30, 142, 26, () -> { cat = c; sel = 0; scroll = 0; rebuildWidgets(); });
        }
        for (int i = 0; i < NAV.length; i++) {
            final int n = i;
            hit(px + 12, py + ph - 12 - (NAV.length - i) * 26, 142, 22, () -> {
                if (n == 0) this.minecraft.setScreen(new ShopScreen(this));
                else if (n == 1) this.minecraft.setScreen(new GalleryScreen(this));
                else this.minecraft.setScreen(new QuestScreen(this));
            });
        }
        // orta: modül kartları (önce anahtar, sonra kart)
        for (int i = 0; i < groups.size(); i++) {
            int y = listTop + i * CARD - scroll;
            if (y < listTop - 2 || y + CARD - 4 > listBot + 2) continue;
            final int k = i;
            Group g = groups.get(i);
            if (g.master != null) hit(lx + lw - 50, y + 6, 44, CARD - 16, () -> g.master.toggle().run());
            hit(lx, y, lw, CARD - 4, () -> { sel = k; rebuildWidgets(); });
        }
        // sağ: seçili grubun ayarları
        if (!groups.isEmpty()) {
            Group g = groups.get(sel);
            if (g.master != null) hit(dx + dw - 56, py + 18, 44, 24, () -> g.master.toggle().run());
            int y = py + 92;
            for (ModListScreen.Row r : g.subs) {
                int h = 26;
                switch (r.kind()) {
                    case SUBTOGGLE, ACTION -> hit(dx, y, dw, h - 2, () -> r.toggle().run());
                    case STEPPER -> {
                        hit(dx + dw - 96, y, 28, h - 2, () -> r.dec().run());
                        hit(dx + dw - 28, y, 28, h - 2, () -> r.inc().run());
                    }
                    default -> { }
                }
                y += h;
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (maxScroll <= 0 || mx < lx || mx > lx + lw) return false;
        int ns = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(sy) * 28));
        if (ns != scroll) { scroll = ns; rebuildWidgets(); }
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        g.fill(0, 0, this.width, this.height, ((int) (0x55 * Anim.p(openedAt, 0.25f)) << 24));
    }

    private void sw(GuiGraphics g, int x, int y, boolean on) {
        Ui.rr(g, x, y, 36, 18, 9, on ? 0xFF3FD068 : 0xFF4A4A55);
        Ui.rr(g, on ? x + 19 : x + 2, y + 2, 15, 14, 7, 0xFFFFFFFF);
    }

    private String fit(String s, int maxW) {
        if (this.font.width(s) <= maxW) return s;
        while (s.length() > 1 && this.font.width(s + "…") > maxW) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        renderBackground(g, mx, my, delta);
        Anim.begin(g, this.width / 2, this.height / 2, 0.94f + 0.06f * Math.min(1.05f, Anim.outBack(Anim.p(openedAt, 0.3f))));
        Ui.rr(g, px - 1, py - 1, pw + 2, ph + 2, 18, 0x40FFFFFF);
        Ui.rr(g, px, py, pw, ph, 17, 0xC0151519);

        // sol
        Ui.rr(g, px + 8, py + 8, 150, ph - 16, 12, 0x26FFFFFF);
        g.pose().pushMatrix();
        g.pose().translate(px + 18, py + 20);
        g.pose().scale(1.6f, 1.6f);
        g.drawString(this.font, "DENEZO", 0, 0, 0xFFFFFFFF, true);
        g.pose().popMatrix();
        for (int i = 0; i < CATS.length; i++) {
            int y = py + 58 + i * 30;
            boolean s = i == cat, over = Ui.in(mx, my, px + 12, y, 142, 26);
            if (s) { Ui.rr(g, px + 12, y, 142, 26, 10, 0xFF7C6BD0); Ui.rr(g, px + 13, y + 1, 140, 24, 9, 0xFF2E2A45); }
            else if (over) Ui.rr(g, px + 12, y, 142, 26, 10, 0x28FFFFFF);
            g.drawString(this.font, CATS[i], px + 24, y + 9, s ? 0xFFFFFFFF : 0xFFC9C6D8, false);
        }
        for (int i = 0; i < NAV.length; i++) {
            int y = py + ph - 12 - (NAV.length - i) * 26;
            boolean over = Ui.in(mx, my, px + 12, y, 142, 22);
            Ui.rr(g, px + 12, y, 142, 22, 8, over ? 0x40FFFFFF : 0x18FFFFFF);
            g.drawString(this.font, NAV[i], px + 22, y + 7, 0xFFE4E0F4, false);
        }

        // orta
        g.pose().pushMatrix();
        g.pose().translate(lx + 2, py + 16);
        g.pose().scale(1.3f, 1.3f);
        g.drawString(this.font, CATS[cat], 0, 0, 0xFFFFFFFF, true);
        g.pose().popMatrix();
        String cnt = countOn() + " / " + moduleCount() + " açık";
        g.drawString(this.font, cnt, lx + lw - this.font.width(cnt), py + 20, 0xFF9A93B5, false);
        g.enableScissor(lx, listTop, lx + lw, listBot);
        for (int i = 0; i < groups.size(); i++) {
            int y = listTop + i * CARD - scroll;
            if (y + CARD < listTop || y > listBot) continue;
            Group gr = groups.get(i);
            boolean s = i == sel, over = Ui.in(mx, my, lx, y, lw, CARD - 4);
            Ui.rr(g, lx, y, lw, CARD - 4, 12, s ? 0xFF9A86F0 : 0x00000000);
            Ui.rr(g, s ? lx + 1 : lx, s ? y + 1 : y, s ? lw - 2 : lw, s ? CARD - 6 : CARD - 4, 11, s ? 0xFF2A2740 : over ? 0x40FFFFFF : 0x26FFFFFF);
            boolean on = gr.master != null && gr.master.on().getAsBoolean();
            if (on) g.fill(lx + 8, y + 15, lx + 11, y + 18, 0xFF3FD068);
            g.drawString(this.font, fit(gr.title, lw - 70), lx + 16, y + 8, 0xFFFFFFFF, true);
            if (gr.desc != null) g.drawString(this.font, fit(gr.desc, lw - 70), lx + 16, y + 22, 0xFF9A93B5, false);
            if (gr.master != null) sw(g, lx + lw - 48, y + 10, on);
        }
        g.disableScissor();

        // sağ
        Ui.rr(g, dx - 4, py + 8, dw + 8, ph - 16, 12, 0x1AFFFFFF);
        if (!groups.isEmpty()) {
            Group gr = groups.get(sel);
            g.pose().pushMatrix();
            g.pose().translate(dx + 4, py + 18);
            g.pose().scale(1.6f, 1.6f);
            g.drawString(this.font, fit(gr.title, (dw - 70) / 2), 0, 0, 0xFFFFFFFF, true);
            g.pose().popMatrix();
            if (gr.master != null) {
                boolean on = gr.master.on().getAsBoolean();
                Ui.rr(g, dx + dw - 56, py + 18, 44, 24, 12, on ? 0xFF3FD068 : 0xFF4A4A55);
                Ui.rr(g, on ? dx + dw - 56 + 22 : dx + dw - 56 + 2, py + 20, 20, 20, 10, 0xFFFFFFFF);
            }
            if (gr.desc != null) g.drawString(this.font, fit(gr.desc, dw - 8), dx + 4, py + 52, 0xFF9A93B5, false);
            if (!gr.subs.isEmpty()) g.drawString(this.font, "AYARLAR", dx + 4, py + 76, 0xFF8E86B0, false);
            int y = py + 92;
            for (ModListScreen.Row r : gr.subs) {
                int h = 26;
                boolean over = Ui.in(mx, my, dx, y, dw, h - 2);
                Ui.rr(g, dx, y, dw, h - 2, 8, over ? 0x38FFFFFF : 0x20FFFFFF);
                g.drawString(this.font, fit(r.label(), dw - 110), dx + 10, y + 8, 0xFFE4E0F4, false);
                switch (r.kind()) {
                    case SUBTOGGLE -> sw(g, dx + dw - 46, y + 3, r.on().getAsBoolean());
                    case ACTION -> g.drawString(this.font, ">", dx + dw - 16, y + 8, ACC, false);
                    case STEPPER -> {
                        boolean o1 = Ui.in(mx, my, dx + dw - 96, y, 28, h - 2), o2 = Ui.in(mx, my, dx + dw - 28, y, 28, h - 2);
                        Ui.rr(g, dx + dw - 96, y, 28, h - 2, 8, o1 ? 0x60FFFFFF : 0x30FFFFFF);
                        Ui.rr(g, dx + dw - 28, y, 28, h - 2, 8, o2 ? 0x60FFFFFF : 0x30FFFFFF);
                        g.drawCenteredString(this.font, "-", dx + dw - 82, y + 8, 0xFFFFFFFF);
                        g.drawCenteredString(this.font, "+", dx + dw - 14, y + 8, 0xFFFFFFFF);
                        g.drawCenteredString(this.font, r.value().get(), dx + dw - 48, y + 8, ACC);
                    }
                    default -> { }
                }
                y += h;
            }
        }
        Anim.end(g);
    }
}
