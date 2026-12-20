package com.muahan.hunters.hud;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Tek bir HUD karesi: ozel font karakterleri + vertex renkleri (konum kodlu).
 * Shader bu glifleri ekranin ilgili kosesine/merkezine yerlestirir.
 */
public final class HudFrame {
    public static final net.kyori.adventure.key.Key FONT = net.kyori.adventure.key.Key.key("hunters", "hud");

    /** Renkli metin parcasi. */
    public record Seg(String text, int palette) {
    }

    private final StringBuilder chars = new StringBuilder(512);
    private int[] colors = new int[512];
    private int size;

    public boolean isEmpty() {
        return this.size == 0;
    }

    public int glyphCount() {
        return this.size;
    }

    private void add(char pua, int rgb) {
        if (this.size == this.colors.length) {
            int[] bigger = new int[this.colors.length * 2];
            System.arraycopy(this.colors, 0, bigger, 0, this.colors.length);
            this.colors = bigger;
        }
        this.chars.append(pua);
        this.colors[this.size++] = rgb;
    }

    // ------------------------------------------------------------------ temel glifler

    /** 96x96 minimap paneli; xFromRight = panelin SOL kenarinin sag kenardan uzakligi. */
    public void panel(int xFromRight, int yFromTop) {
        this.add((char) HudLayout.PANEL_CHAR, HudLayout.color(HudLayout.MODE_TOP_RIGHT, xFromRight * 2, yFromTop));
    }

    /** 16x16 marker sprite'i; xFromRight = sol kenarin sag kenardan uzakligi (yarim px hassasiyet). */
    public void sprite(int spriteIndex, double xFromRight, double yFromTop) {
        int rgb = HudLayout.color(HudLayout.MODE_TOP_RIGHT, (int) Math.round(xFromRight * 2.0), (int) Math.round(yFromTop));
        this.add(HudLayout.spriteChar(spriteIndex), rgb);
    }

    // ------------------------------------------------------------------ metin cizimleri

    private static String[] norm(List<Seg> segs) {
        String[] texts = new String[segs.size()];
        for (int i = 0; i < segs.size(); i++) {
            texts[i] = HudLayout.normalize(segs.get(i).text());
        }
        return texts;
    }

    private static int totalLen(String[] texts) {
        int total = 0;
        for (String t : texts) {
            total += t.length();
        }
        return total;
    }

    private void emit(String[] texts, int[] pals, int mode, int baseHalf, int y,
                      int cellW, boolean big, int shadowPalette, int shadowXHalf, int shadowY) {
        if (mode == HudLayout.MODE_TOP_RIGHT) {
            cellW = -cellW;
            shadowXHalf = -shadowXHalf;
        }
        // Golge once (arkada kalsin), sonra asil metin
        if (shadowPalette >= 0) {
            int k = 0;
            for (int s = 0; s < texts.length; s++) {
                String t = texts[s];
                for (int i = 0; i < t.length(); i++, k++) {
                    int xHalf = baseHalf + k * 2 * cellW + shadowXHalf;
                    int rgb = HudLayout.color(mode, xHalf, shadowY);
                    this.add(big ? HudLayout.bigTextChar(HudLayout.P_SHADOW, t.charAt(i)) : HudLayout.textChar(HudLayout.P_SHADOW, t.charAt(i)), rgb);
                }
            }
        }
        int k = 0;
        for (int s = 0; s < texts.length; s++) {
            String t = texts[s];
            int pal = pals[s];
            for (int i = 0; i < t.length(); i++, k++) {
                int xHalf = baseHalf + k * 2 * cellW;
                int rgb = HudLayout.color(mode, xHalf, y);
                this.add(big ? HudLayout.bigTextChar(pal, t.charAt(i)) : HudLayout.textChar(pal, t.charAt(i)), rgb);
            }
        }
    }

    private static int[] palettes(List<Seg> segs) {
        int[] p = new int[segs.size()];
        for (int i = 0; i < p.length; i++) {
            p[i] = segs.get(i).palette();
        }
        return p;
    }

    public void left(List<Seg> segments, int y) {
        this.emit(norm(segments), palettes(segments), HudLayout.MODE_TOP_LEFT, 18, y,
            HudLayout.CELL_W, false, 1, 2, y + 1);
    }

    /** Sag ust kosesine yasli metin. */
    public void right(List<Seg> segs, int xMarginFromRight, int yFromTop, boolean shadow) {
        if (segs.isEmpty()) {
            return;
        }
        String[] texts = norm(segs);
        int total = totalLen(texts);
        if (total == 0) {
            return;
        }
        int[] pals = palettes(segs);
        int w = total * HudLayout.CELL_W;
        int baseHalf = (xMarginFromRight + w) * 2;
        this.emit(texts, pals, HudLayout.MODE_TOP_RIGHT, baseHalf, yFromTop, HudLayout.CELL_W, false,
            shadow ? 1 : -1, 2, yFromTop + 1);
    }

    /** Ust ortada yatay ortalanmis normal metin. */
    public void centerTop(List<Seg> segs, int yFromTop, boolean shadow) {
        if (segs.isEmpty()) {
            return;
        }
        String[] texts = norm(segs);
        int total = totalLen(texts);
        if (total == 0) {
            return;
        }
        int[] pals = palettes(segs);
        int baseHalf = -total * HudLayout.CELL_W;
        this.emit(texts, pals, HudLayout.MODE_TOP_CENTER, baseHalf, yFromTop, HudLayout.CELL_W, false,
            shadow ? 1 : -1, 2, yFromTop + 1);
    }

    /** Alt ortada yatay ortalanmis normal metin. */
    public void centerBottom(List<Seg> segs, int yFromBottom, boolean shadow) {
        if (segs.isEmpty()) {
            return;
        }
        String[] texts = norm(segs);
        int total = totalLen(texts);
        if (total == 0) {
            return;
        }
        int[] pals = palettes(segs);
        int baseHalf = -total * HudLayout.CELL_W;
        this.emit(texts, pals, HudLayout.MODE_BOTTOM_CENTER, baseHalf, yFromBottom, HudLayout.CELL_W, false,
            shadow ? 1 : -1, 2, yFromBottom - 1);
    }

    /** Ust ortada yatay ortalanmis buyuk (2x) baslik metni. */
    public void bigCenterTop(List<Seg> segs, int yFromTop, boolean shadow) {
        if (segs.isEmpty()) {
            return;
        }
        String[] texts = norm(segs);
        int total = totalLen(texts);
        if (total == 0) {
            return;
        }
        int[] pals = palettes(segs);
        int baseHalf = -total * HudLayout.BIG_CELL_W;
        this.emit(texts, pals, HudLayout.MODE_TOP_CENTER, baseHalf, yFromTop, HudLayout.BIG_CELL_W, true,
            shadow ? 1 : -1, 2, yFromTop + 1);
    }

    // ------------------------------------------------------------------ Adventure Component -> Seg

    public static List<Seg> single(String text, int palette) {
        List<Seg> list = new ArrayList<>(1);
        list.add(new Seg(text == null ? "" : text, palette));
        return list;
    }

    public static List<Seg> fromComponent(Component component) {
        List<Seg> segs = new ArrayList<>();
        if (component != null) {
            collect(component, null, segs);
        }
        return segs;
    }

    private static void collect(Component component, TextColor inherited, List<Seg> segs) {
        TextColor color = component.color() != null ? component.color() : inherited;
        String content = component instanceof net.kyori.adventure.text.TextComponent text ? text.content() : "";
        if (!content.isEmpty()) {
            segs.add(new Seg(content, paletteOf(color)));
        }
        for (Component child : component.children()) {
            collect(child, color, segs);
        }
    }

    /** Adventure rengini en yakin HUD paletine cevirir. */
    public static int paletteOf(TextColor color) {
        if (color == null || color == NamedTextColor.WHITE) {
            return HudLayout.P_WHITE;
        }
        if (color == NamedTextColor.GRAY) {
            return HudLayout.P_LIGHT;
        }
        if (color == NamedTextColor.DARK_GRAY || color == NamedTextColor.BLACK) {
            return HudLayout.P_GRAY;
        }
        if (color == NamedTextColor.RED || color == NamedTextColor.DARK_RED) {
            return HudLayout.P_RED;
        }
        if (color == NamedTextColor.GOLD) {
            return HudLayout.P_GOLD;
        }
        if (color == NamedTextColor.GREEN || color == NamedTextColor.DARK_GREEN) {
            return HudLayout.P_GREEN;
        }
        if (color == NamedTextColor.AQUA || color == NamedTextColor.DARK_AQUA || color == NamedTextColor.BLUE) {
            return HudLayout.P_AQUA;
        }
        if (color == NamedTextColor.YELLOW) {
            return HudLayout.P_YELLOW;
        }
        int r = color.red();
        int g = color.green();
        int b = color.blue();
        int best = HudLayout.P_WHITE;
        int bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < HudLayout.P_SHADOW; i++) {
            int rgb = HudLayout.PALETTE_RGB[i];
            int dr = r - ((rgb >> 16) & 0xFF);
            int dg = g - ((rgb >> 8) & 0xFF);
            int db = b - (rgb & 0xFF);
            int dist = dr * dr + dg * dg + db * db;
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ cikti

    /** Kareyi tek bir Adventure bilesenine cevirir (her glif kendi rengiyle). */
    public Component toComponent() {
        net.kyori.adventure.text.ComponentBuilder builder = Component.text();
        for (int i = 0; i < this.size; i++) {
            builder.append(Component.text(this.chars.charAt(i)).font(FONT).color(TextColor.color(this.colors[i])));
        }
        return builder.build();
    }

    /** Ayni kare mi diye karsilastirmak icin ham imza. */
    public String signature() {
        StringBuilder sb = new StringBuilder(this.size * 8);
        sb.append(this.chars).append('|');
        for (int i = 0; i < this.size; i++) {
            sb.append(Integer.toHexString(this.colors[i])).append(',');
        }
        return sb.toString();
    }
}
