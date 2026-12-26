package com.denezo.client;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** 31 ek modül: bilgi satırları, uyarılar ve küçük yardımcılar. Hepsi sadece istemcide çalışır. */
final class Mods31 {
    private Mods31() {}

    static final String[] NAME = {
        "Pusula derecesi", "Bakış açısı", "Işık seviyesi", "Can sayısı", "Açlık", "XP seviyesi", "Eldeki eşya",
        "Boş slot sayacı", "Oyun süresi", "Dikey hız", "Baktığın blok", "Hava durumu", "Dünya saati", "Zırh puanı",
        "Sunucu adresi", "Yürünen mesafe", "Totem sayacı", "Ok sayacı", "Yemek sayacı", "Altın elma sayacı",
        "Saldırı gücü", "Su altı hava", "Düşük can uyarısı", "Düşük açlık uyarısı", "Dayanıklılık uyarısı",
        "Artı nokta", "Renkli FPS", "Hep eğil", "Otomatik yürü", "Kafa sallanmasını kapat", "Ölüm koordinatı"
    };
    static final String[] DESC = {
        "Bakış yönünü derece olarak gösterir", "Yukarı/aşağı bakış açısı", "Bulunduğun yerin ışık seviyesi",
        "Can değeri ve emilim kalbi", "Açlık çubuğu değeri", "Seviye numarası", "Eldeki eşyanın adı ve adedi",
        "Envanterdeki boş yer sayısı", "Bu oturumda geçen süre", "Dikey hız (blok/sn)", "Crosshair'in baktığı blok",
        "Yağmur / fırtına / açık", "Oyun içi saat (24 saat)", "Toplam zırh değeri", "Bağlı olduğun sunucu",
        "Bu oturumda yürüdüğün mesafe", "Envanterdeki Ölümsüzlük Totemi sayısı", "Envanterdeki ok sayısı",
        "Yenilebilir eşya sayısı", "Altın elma sayısı", "Saldırı bekleme çubuğu yüzdesi", "Suyun altında kalan hava",
        "Can azalınca ekran kenarı kırmızı yanar", "Açlık azalınca uyarı yazar",
        "Eşya veya zırh kırılmak üzereyken uyarır", "Ekranın ortasına küçük nokta çizer",
        "FPS değerini renkle gösterir", "Eğilme tuşu hep basılı", "İleri tuşu hep basılı",
        "Yürürken kamera sallanmaz", "Ölünce koordinatını sohbete yazar"
    };
    static final int N = NAME.length;
    private static final boolean[] ON = new boolean[N];

    static {
        try {
            Path f = file();
            if (Files.exists(f)) {
                Properties p = new Properties();
                try (InputStream in = Files.newInputStream(f)) { p.load(in); }
                for (int i = 0; i < N; i++) ON[i] = Boolean.parseBoolean(p.getProperty("m" + i, "false"));
            }
        } catch (Exception ignored) { }
    }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("denezoclient-modules.properties"); }

    static boolean on(int i) { return ON[i]; }

    static void toggle(int i) { ON[i] = !ON[i]; save(); }

    static int active() { int c = 0; for (boolean b : ON) if (b) c++; return c; }

    private static void save() {
        try {
            Properties p = new Properties();
            for (int i = 0; i < N; i++) p.setProperty("m" + i, Boolean.toString(ON[i]));
            try (OutputStream out = Files.newOutputStream(file())) { p.store(out, "Denezo Client ek moduller"); }
        } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------ durum
    private static long startMs = 0;
    private static double lastX, lastZ, dist;
    private static boolean havePos, forcedSneak, forcedWalk, wasDead;
    private static int tickN, freeSlots, totems, arrows, foods, gapples;

    static void tick(Minecraft mc, LocalPlayer p) {
        if (startMs == 0) startMs = System.currentTimeMillis();
        if (havePos) {
            double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 20) dist += d;
        }
        lastX = p.getX(); lastZ = p.getZ(); havePos = true;

        if (++tickN % 10 == 0) {
            freeSlots = 0; totems = 0; arrows = 0; foods = 0; gapples = 0;
            int n = Math.min(36, p.getInventory().getContainerSize());
            for (int i = 0; i < n; i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (s.isEmpty()) { freeSlots++; continue; }
                if (s.is(Items.TOTEM_OF_UNDYING)) totems += s.getCount();
                if (s.is(Items.ARROW)) arrows += s.getCount();
                if (s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE)) gapples += s.getCount();
                if (s.has(DataComponents.FOOD)) foods += s.getCount();
            }
        }

        if (ON[27] && mc.screen == null) { mc.options.keyShift.setDown(true); forcedSneak = true; }
        else if (forcedSneak) { mc.options.keyShift.setDown(false); forcedSneak = false; }
        if (ON[28] && mc.screen == null) { mc.options.keyUp.setDown(true); forcedWalk = true; }
        else if (forcedWalk) { mc.options.keyUp.setDown(false); forcedWalk = false; }
        if (ON[29] && mc.options.bobView().get()) mc.options.bobView().set(false);

        boolean dead = p.getHealth() <= 0f;
        if (ON[30] && dead && !wasDead) {
            p.displayClientMessage(Component.literal(String.format("Öldün: X %.0f  Y %.0f  Z %.0f", p.getX(), p.getY(), p.getZ())), false);
        }
        wasDead = dead;
    }

    // ------------------------------------------------------------ HUD
    private record Line(String s, int col) {}

    static void hud(GuiGraphics g, Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        List<Line> lines = new ArrayList<>();
        int white = 0xFFFFFFFF;
        if (ON[26]) {
            int f = mc.getFps();
            lines.add(new Line(f + " FPS", f >= 120 ? 0xFF6BFF8A : f >= 60 ? 0xFFFFE066 : 0xFFFF6B6B));
        }
        if (ON[0]) lines.add(new Line(String.format("Yön %.0f°", ((p.getYRot() % 360f) + 360f) % 360f), white));
        if (ON[1]) lines.add(new Line(String.format("Eğim %.0f°", p.getXRot()), white));
        if (ON[2]) lines.add(new Line("Işık " + mc.level.getMaxLocalRawBrightness(p.blockPosition()), white));
        if (ON[3]) lines.add(new Line(String.format("Can %.1f", p.getHealth() + p.getAbsorptionAmount()), 0xFFFF8A8A));
        if (ON[4]) lines.add(new Line("Açlık " + p.getFoodData().getFoodLevel(), 0xFFE8B96B));
        if (ON[5]) lines.add(new Line("Seviye " + p.experienceLevel, 0xFF9BFF7A));
        if (ON[6]) {
            ItemStack h = p.getMainHandItem();
            if (!h.isEmpty()) lines.add(new Line(h.getHoverName().getString() + (h.getCount() > 1 ? " x" + h.getCount() : ""), white));
        }
        if (ON[7]) lines.add(new Line("Boş slot " + freeSlots, white));
        if (ON[8]) {
            long s = (System.currentTimeMillis() - startMs) / 1000L;
            lines.add(new Line(String.format("Süre %d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60), white));
        }
        if (ON[9]) lines.add(new Line(String.format("Dikey %.1f b/sn", p.getDeltaMovement().y * 20.0), white));
        if (ON[10] && mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
            lines.add(new Line(mc.level.getBlockState(bh.getBlockPos()).getBlock().getName().getString(), white));
        }
        if (ON[11]) lines.add(new Line(mc.level.isThundering() ? "Fırtına" : mc.level.isRaining() ? "Yağmur" : "Açık hava", white));
        if (ON[12]) {
            long t = mc.level.getDayTime() % 24000L;
            long hh = (t / 1000L + 6L) % 24L, mm = (t % 1000L) * 60L / 1000L;
            lines.add(new Line(String.format("Dünya %02d:%02d", hh, mm), white));
        }
        if (ON[13]) lines.add(new Line("Zırh " + p.getArmorValue(), white));
        if (ON[14]) {
            ServerData sd = mc.getCurrentServer();
            lines.add(new Line(sd == null ? "Tek oyunculu" : sd.ip, white));
        }
        if (ON[15]) lines.add(new Line(String.format("Yürüyüş %.0f blok", dist), white));
        if (ON[16]) lines.add(new Line("Totem " + totems, totems == 0 ? 0xFFFF8A8A : white));
        if (ON[17]) lines.add(new Line("Ok " + arrows, white));
        if (ON[18]) lines.add(new Line("Yemek " + foods, white));
        if (ON[19]) lines.add(new Line("Altın elma " + gapples, 0xFFFFE066));
        if (ON[20]) lines.add(new Line(String.format("Saldırı %%%.0f", p.getAttackStrengthScale(0f) * 100f), white));
        if (ON[21] && p.getAirSupply() < p.getMaxAirSupply()) lines.add(new Line("Hava " + Math.max(0, p.getAirSupply() / 20) + " sn", 0xFF7FD3FF));

        int y = 6;
        for (Line l : lines) {
            int w = mc.font.width(l.s());
            int x = g.guiWidth() - w - 10;
            g.fill(x - 3, y - 2, x + w + 3, y + 10, 0x66000000);
            g.drawString(mc.font, l.s(), x, y, l.col(), true);
            y += 13;
        }

        int W = g.guiWidth(), H = g.guiHeight();
        if (ON[25]) { g.fill(W / 2 - 2, H / 2 - 2, W / 2 + 2, H / 2 + 2, 0xFF000000); g.fill(W / 2 - 1, H / 2 - 1, W / 2 + 1, H / 2 + 1, 0xFFFFFFFF); }
        if (ON[22] && p.getHealth() > 0f && p.getHealth() <= 6f) {
            int a = (int) (60 + 50 * Math.sin(System.currentTimeMillis() / 180.0)) & 0xFF;
            int c = (a << 24) | 0xFF0000;
            g.fill(0, 0, W, 14, c); g.fill(0, H - 14, W, H, c); g.fill(0, 14, 14, H - 14, c); g.fill(W - 14, 14, W, H - 14, c);
        }
        int wy = H / 2 + 34;
        if (ON[23] && p.getFoodData().getFoodLevel() <= 6) { g.drawCenteredString(mc.font, "! Açlık düşük", W / 2, wy, 0xFFFFB347); wy += 12; }
        if (ON[24]) {
            ItemStack[] chk = { p.getMainHandItem(), p.getItemBySlot(EquipmentSlot.HEAD), p.getItemBySlot(EquipmentSlot.CHEST),
                    p.getItemBySlot(EquipmentSlot.LEGS), p.getItemBySlot(EquipmentSlot.FEET) };
            for (ItemStack s : chk) {
                if (s.isEmpty() || !s.isDamageableItem()) continue;
                int left = s.getMaxDamage() - s.getDamageValue();
                if (left * 10 < s.getMaxDamage()) {
                    g.drawCenteredString(mc.font, "! Dayanıklılık düşük: " + s.getHoverName().getString(), W / 2, wy, 0xFFFF6B6B);
                    wy += 12;
                }
            }
        }
    }
}
