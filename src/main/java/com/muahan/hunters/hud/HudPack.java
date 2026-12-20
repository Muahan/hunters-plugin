package com.muahan.hunters.hud;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

/**
 * Hunters HUD resource pack'ini (bitmap font + core shader) bellekte uretir.
 * Paket: pack.mcmeta, hunters:hud fontu, minimap paneli, marker sprite'lari,
 * metin atlasi (normal + buyuk) ve rendertype_text.vsh/.fsh override'lari.
 */
public final class HudPack {
    private static final int TEXT_COLS = 32;
    private final Map<Character, String[]> font5x7 = new HashMap<>();

    private byte[] zipBytes = new byte[0];
    private byte[] sha1 = new byte[20];
    private int packFormat = 75;

    public HudPack() {
        this.registerFont();
    }

    public byte[] zipBytes() {
        return this.zipBytes;
    }

    public byte[] sha1() {
        return this.sha1;
    }

    public int packFormat() {
        return this.packFormat;
    }

    public boolean generated() {
        return this.zipBytes.length > 0;
    }

    // ------------------------------------------------------------------ 5x7 font

    private void g(char c, String rows) {
        this.font5x7.put(c, rows.split(" "));
    }

    private void registerFont() {
        this.g('A', "01110 10001 10001 11111 10001 10001 10001");
        this.g('B', "11110 10001 10001 11110 10001 10001 11110");
        this.g('C', "01110 10001 10000 10000 10000 10001 01110");
        this.g('D', "11110 10001 10001 10001 10001 10001 11110");
        this.g('E', "11111 10000 10000 11110 10000 10000 11111");
        this.g('F', "11111 10000 10000 11110 10000 10000 10000");
        this.g('G', "01110 10001 10000 10111 10001 10001 01111");
        this.g('H', "10001 10001 10001 11111 10001 10001 10001");
        this.g('I', "11111 00100 00100 00100 00100 00100 11111");
        this.g('J', "00111 00010 00010 00010 00010 10010 01100");
        this.g('K', "10001 10010 10100 11000 10100 10010 10001");
        this.g('L', "10000 10000 10000 10000 10000 10000 11111");
        this.g('M', "10001 11011 10101 10101 10001 10001 10001");
        this.g('N', "10001 11001 10101 10011 10001 10001 10001");
        this.g('O', "01110 10001 10001 10001 10001 10001 01110");
        this.g('P', "11110 10001 10001 11110 10000 10000 10000");
        this.g('Q', "01110 10001 10001 10001 10101 10010 01101");
        this.g('R', "11110 10001 10001 11110 10100 10010 10001");
        this.g('S', "01111 10000 10000 01110 00001 00001 11110");
        this.g('T', "11111 00100 00100 00100 00100 00100 00100");
        this.g('U', "10001 10001 10001 10001 10001 10001 01110");
        this.g('V', "10001 10001 10001 10001 10001 01010 00100");
        this.g('W', "10001 10001 10001 10101 10101 11011 10001");
        this.g('X', "10001 10001 01010 00100 01010 10001 10001");
        this.g('Y', "10001 10001 01010 00100 00100 00100 00100");
        this.g('Z', "11111 00001 00010 00100 01000 10000 11111");
        this.g('0', "01110 10001 10011 10101 11001 10001 01110");
        this.g('1', "00100 01100 00100 00100 00100 00100 01110");
        this.g('2', "01110 10001 00001 00110 01000 10000 11111");
        this.g('3', "11110 00001 00001 01110 00001 00001 11110");
        this.g('4', "00010 00110 01010 10010 11111 00010 00010");
        this.g('5', "11111 10000 11110 00001 00001 10001 01110");
        this.g('6', "00110 01000 10000 11110 10001 10001 01110");
        this.g('7', "11111 00001 00010 00100 01000 01000 01000");
        this.g('8', "01110 10001 10001 01110 10001 10001 01110");
        this.g('9', "01110 10001 10001 01111 00001 00010 01100");
        this.g('.', "00000 00000 00000 00000 00000 01100 01100");
        this.g(',', "00000 00000 00000 00000 01100 00100 01000");
        this.g(':', "00000 01100 01100 00000 01100 01100 00000");
        this.g('!', "00100 00100 00100 00100 00100 00000 00100");
        this.g('?', "01110 10001 00001 00110 00100 00000 00100");
        this.g('-', "00000 00000 00000 11111 00000 00000 00000");
        this.g('+', "00000 00100 00100 11111 00100 00100 00000");
        this.g('/', "00001 00010 00010 00100 01000 01000 10000");
        this.g('(', "00010 00100 01000 01000 01000 00100 00010");
        this.g(')', "01000 00100 00010 00010 00010 00100 01000");
        this.g('[', "01110 01000 01000 01000 01000 01000 01110");
        this.g(']', "01110 00010 00010 00010 00010 00010 01110");
        this.g('<', "00010 00100 01000 10000 01000 00100 00010");
        this.g('>', "01000 00100 00010 00001 00010 00100 01000");
        this.g('%', "11001 11010 00010 00100 01000 01011 10011");
        this.g('*', "00000 10101 01110 11111 01110 10101 00000");
        this.g('=', "00000 00000 11111 00000 11111 00000 00000");
        this.g('#', "01010 01010 11111 01010 11111 01010 01010");
        this.g('@', "01110 10001 10111 10101 10111 10000 01110");
        this.g('&', "01100 10010 10100 01000 10101 10010 01101");
        this.g('$', "00100 01111 10100 01110 00101 11110 00100");
        this.g('^', "00100 01010 10001 00000 00000 00000 00000");
        this.g('~', "00000 00000 01000 10101 00010 00000 00000");
        this.g(';', "00000 01100 01100 00000 01100 00100 01000");
        this.g('\'', "00100 00100 00000 00000 00000 00000 00000");
        this.g('"', "01010 01010 00000 00000 00000 00000 00000");
        this.g('|', "00100 00100 00100 00100 00100 00100 00100");
        this.g('\\', "10000 01000 01000 00100 00010 00010 00001");
        this.g('_', "00000 00000 00000 00000 00000 00000 11111");
        this.g(' ', "00000 00000 00000 00000 00000 00000 00000");
        // ozel semboller
        this.g('★', "00100 00100 11111 01110 01110 10001 00000");
        this.g('✈', "00100 00100 11111 00100 01110 01010 10001");
        this.g('⚔', "00001 00010 00100 01110 10100 01000 10000");
        this.g('●', "00000 01110 11111 11111 11111 01110 00000");
        this.g('○', "00000 01110 10001 10001 10001 01110 00000");
        this.g('▮', "11111 11111 11111 11111 11111 11111 11111");
        this.g('▯', "11111 10001 10001 10001 10001 10001 11111");
    }

    // ------------------------------------------------------------------ uretim

    /** Paketi yeniden uretir. */
    public void generate(int packFormat) throws IOException {
        this.packFormat = Math.max(1, packFormat);
        byte[] textPng = this.buildTextSheet(1);
        byte[] textBigPng = this.buildTextSheet(2);
        byte[] markerPng = this.buildMarkerSheet();
        byte[] panelPng = this.buildPanel();

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bos, StandardCharsets.UTF_8)) {
            this.put(zip, "pack.mcmeta", this.mcmeta());
            // Hide only player hearts. Mount HP keeps its vanilla sprites.
            byte[] blank = png(new BufferedImage(9, 9, BufferedImage.TYPE_INT_ARGB));
            String root = "assets/minecraft/textures/gui/sprites/hud/heart/";
            for (String blink : new String[]{"", "_blinking"}) {
                for (String hard : new String[]{"", "_hardcore"}) {
                    this.putBytes(zip, root + "container" + hard + blink + ".png", blank);
                    for (String kind : new String[]{"", "absorbing_", "frozen_", "poisoned_", "withered_"}) {
                        for (String fill : new String[]{"full", "half"}) {
                            String prefix = hard.isEmpty() ? "" : "hardcore_";
                            this.putBytes(zip, root + kind + prefix + fill + blink + ".png", blank);
                        }
                    }
                }
            }
            this.put(zip, "assets/hunters/font/hud.json", this.fontJson());
            this.putBytes(zip, "assets/hunters/textures/font/hud_text.png", textPng);
            this.putBytes(zip, "assets/hunters/textures/font/hud_text_big.png", textBigPng);
            this.putBytes(zip, "assets/hunters/textures/font/hud_markers.png", markerPng);
            this.putBytes(zip, "assets/hunters/textures/font/hud_panel.png", panelPng);
            this.put(zip, "assets/minecraft/shaders/core/rendertype_text.vsh", HudShaders.VERTEX);
            this.put(zip, "assets/minecraft/shaders/core/rendertype_text.fsh", HudShaders.FRAGMENT);
            this.put(zip, "assets/hunters/shaders/include/hud_config.glsl", HudShaders.CONFIG);
            this.put(zip, "assets/hunters/shaders/include/hud_vertex.glsl", HudShaders.VERTEX_BODY);
            zip.finish();
        }
        this.zipBytes = bos.toByteArray();
        try {
            this.sha1 = MessageDigest.getInstance("SHA-1").digest(this.zipBytes);
        } catch (NoSuchAlgorithmException ex) {
            this.sha1 = new byte[20];
        }
    }

    private void put(ZipOutputStream zip, String name, String content) throws IOException {
        this.putBytes(zip, name, content.getBytes(StandardCharsets.UTF_8));
    }

    private void putBytes(ZipOutputStream zip, String name, byte[] data) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTimeLocal(java.time.LocalDateTime.of(2000,1,1,0,0));
        zip.putNextEntry(entry);
        zip.write(data);
        zip.closeEntry();
    }

    private String mcmeta() {
        // 1.21.9+ (format 65+): min_format / max_format zorunlu; eski surumler icin pack_format da yazilir.
        return "{\n  \"pack\": {\n    \"pack_format\": " + this.packFormat
            + ",\n    \"min_format\": " + this.packFormat
            + ",\n    \"max_format\": " + this.packFormat
            + ",\n    \"description\": \"Hunters HUD (resource pack + core shader)\"\n  }\n}\n";
    }

    private static String escChar(char c) {
        return String.format("\\u%04X", (int) c);
    }

    private String fontJson() {
        int total = HudLayout.ALPHA_SIZE * HudLayout.PALETTE_COUNT;
        int rows = (total + TEXT_COLS - 1) / TEXT_COLS;

        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"providers\": [\n");
        this.bitmapTextProvider(sb, "hunters:font/hud_text.png", HudLayout.CELL_H - 1, HudLayout.CELL_H,
            HudLayout.TEXT_BASE, rows, true);
        this.bitmapTextProvider(sb, "hunters:font/hud_text_big.png", HudLayout.BIG_CELL_H - 1, HudLayout.BIG_CELL_H,
            HudLayout.TEXT_BIG_BASE, rows, true);

        int sCols = 8;
        int sRows = HudLayout.SPRITE_COUNT / sCols;
        sb.append("    {\n      \"type\": \"bitmap\",\n");
        sb.append("      \"file\": \"hunters:font/hud_markers.png\",\n");
        sb.append("      \"ascent\": ").append(HudLayout.SPRITE_SIZE - 1).append(",\n      \"height\": ")
            .append(HudLayout.SPRITE_SIZE).append(",\n");
        sb.append("      \"chars\": [\n");
        for (int r = 0; r < sRows; r++) {
            sb.append("        \"");
            for (int c = 0; c < sCols; c++) {
                sb.append(escChar((char) (HudLayout.SPRITE_BASE + r * sCols + c)));
            }
            sb.append(r + 1 < sRows ? "\",\n" : "\"\n");
        }
        sb.append("      ]\n    },\n");

        sb.append("    {\n      \"type\": \"bitmap\",\n");
        sb.append("      \"file\": \"hunters:font/hud_panel.png\",\n");
        sb.append("      \"ascent\": ").append(HudLayout.PANEL_SIZE - 1).append(",\n      \"height\": ")
            .append(HudLayout.PANEL_SIZE).append(",\n");
        sb.append("      \"chars\": [\n        \"").append(escChar((char) HudLayout.PANEL_CHAR)).append("\"\n      ]\n    }\n");
        sb.append("  ]\n}\n");
        return sb.toString();
    }

    private void bitmapTextProvider(StringBuilder sb, String file, int ascent, int height, int base, int rows, boolean comma) {
        sb.append("    {\n      \"type\": \"bitmap\",\n");
        sb.append("      \"file\": \"").append(file).append("\",\n");
        sb.append("      \"ascent\": ").append(ascent).append(",\n      \"height\": ").append(height).append(",\n");
        sb.append("      \"chars\": [\n");
        for (int r = 0; r < rows; r++) {
            sb.append("        \"");
            for (int c = 0; c < TEXT_COLS; c++) {
                sb.append(escChar((char) (base + r * TEXT_COLS + c)));
            }
            sb.append(r + 1 < rows ? "\",\n" : "\"\n");
        }
        sb.append("      ]\n    }").append(comma ? ",\n" : "\n");
    }

    private static int argb(int alpha, int rgb) {
        return ((alpha & 0xFF) << 24) | (rgb & 0xFFFFFF);
    }

    /** Shader'in HUD glifi olarak tanimasi icin kosse meta pikseli: R=genislik, G=yukseklik, B=olcek, A=3. */
    private static int metaPixel(int w, int h, int scale) {
        return argb(3, ((w & 0xFF) << 16) | ((h & 0xFF) << 8) | (scale & 0xFF));
    }

    private static void stampCorners(BufferedImage img, int w, int h, int meta) {
        img.setRGB(0, 0, meta);
        img.setRGB(w - 1, 0, meta);
        img.setRGB(0, h - 1, meta);
        img.setRGB(w - 1, h - 1, meta);
    }

    private static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    /** scale = 1: 7x9 hucre, scale = 2: 14x18 hucre (buyuk basliklar). */
    private byte[] buildTextSheet(int scale) throws IOException {
        int cellW = HudLayout.CELL_W * scale;
        int cellH = HudLayout.CELL_H * scale;
        int total = HudLayout.ALPHA_SIZE * HudLayout.PALETTE_COUNT;
        int rows = (total + TEXT_COLS - 1) / TEXT_COLS;
        int w = TEXT_COLS * cellW;
        int h = rows * cellH;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int meta = metaPixel(cellW, cellH, 1);
        // Hucre ici bosluk: normalde 1 px, buyukte 2 px
        int pad = scale;
        for (int cell = 0; cell < rows * TEXT_COLS; cell++) {
            int gx = (cell % TEXT_COLS) * cellW;
            int gy = (cell / TEXT_COLS) * cellH;
            if (cell < total) {
                int palette = cell / HudLayout.ALPHA_SIZE;
                char ch = HudLayout.ALPHABET.charAt(cell % HudLayout.ALPHA_SIZE);
                String[] glyph = this.font5x7.get(ch);
                int rgb = HudLayout.PALETTE_RGB[palette % HudLayout.PALETTE_RGB.length];
                if (glyph != null) {
                    for (int r = 0; r < glyph.length && r < 7; r++) {
                        String row = glyph[r];
                        for (int c = 0; c < row.length() && c < 5; c++) {
                            if (row.charAt(c) == '1') {
                                img.setRGB(gx + pad + c * scale, gy + pad + r * scale, argb(255, rgb));
                                if (scale > 1) {
                                    for (int ox = 0; ox < scale; ox++) {
                                        for (int oy = 0; oy < scale; oy++) {
                                            img.setRGB(gx + pad + c * scale + ox, gy + pad + r * scale + oy, argb(255, rgb));
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            stampCorners(img.getSubimage(gx, gy, cellW, cellH), cellW, cellH, meta);
        }
        return png(img);
    }

    private byte[] buildMarkerSheet() throws IOException {
        int cols = 8;
        int rows = HudLayout.SPRITE_COUNT / cols;
        int size = HudLayout.SPRITE_SIZE;
        BufferedImage sheet = new BufferedImage(cols * size, rows * size, BufferedImage.TYPE_INT_ARGB);
        int meta = metaPixel(size, size, 1);
        for (int i = 0; i < HudLayout.SPRITE_COUNT; i++) {
            BufferedImage sprite = this.buildSprite(i);
            stampCorners(sprite, size, size, meta);
            Graphics2D g = sheet.createGraphics();
            g.setComposite(java.awt.AlphaComposite.Src);
            g.drawImage(sprite, (i % cols) * size, (i / cols) * size, null);
            g.dispose();
        }
        return png(sheet);
    }

    private BufferedImage buildSprite(int index) {
        int s = HudLayout.SPRITE_SIZE;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        double cx = s / 2.0;
        double cy = s / 2.0;
        if (index >= 20) {
            // Aynı renkte en fazla üç komşu hücreyi tek glifle çiz.
            int[] colors = {0x30383f,0x386896,0x285335,0x678849,0x907252,0xb4a468,
                            0x73797d,0xbccbd4,0xd06128,0x424955,0xffbb42,0xffffff};
            g.setColor(new Color(colors[(index-20)/3]));
            g.fillRect(2,6,4*((index-20)%3+1),4);
        } else if (index < HudLayout.SPRITE_SELF_DIRS) {
            double angle = Math.toRadians(index * (360.0 / HudLayout.SPRITE_SELF_DIRS));
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            // Yukari bakan dart; saat yonunde dondurulur.
            double[][] pts = {{0, -6.4}, {-5.0, 6.0}, {0, 3.0}, {5.0, 6.0}};
            Path2D.Double outline = new Path2D.Double();
            Path2D.Double fill = new Path2D.Double();
            for (int i = 0; i < pts.length; i++) {
                double x = pts[i][0];
                double y = pts[i][1];
                double rx = x * cos - y * sin;
                double ry = x * sin + y * cos;
                if (i == 0) {
                    outline.moveTo(cx + rx * 1.12, cy + ry * 1.12);
                    fill.moveTo(cx + rx, cy + ry);
                } else {
                    outline.lineTo(cx + rx * 1.12, cy + ry * 1.12);
                    fill.lineTo(cx + rx, cy + ry);
                }
            }
            outline.closePath();
            fill.closePath();
            g.setColor(new Color(8, 10, 16, 235));
            g.fill(outline);
            g.setColor(new Color(0xFFFFFF));
            g.fill(fill);
        } else if (index == HudLayout.SPRITE_ENEMY || index == HudLayout.SPRITE_LEADER) {
            int rgb = index == HudLayout.SPRITE_ENEMY ? 0xFF4444 : 0xFFC233;
            Path2D.Double outer = new Path2D.Double();
            outer.moveTo(cx, 1.2);
            outer.lineTo(s - 1.2, cy);
            outer.lineTo(cx, s - 1.2);
            outer.lineTo(1.2, cy);
            outer.closePath();
            g.setColor(new Color(10, 10, 14, 235));
            g.fill(outer);
            Path2D.Double inner = new Path2D.Double();
            inner.moveTo(cx, 3.0);
            inner.lineTo(s - 3.0, cy);
            inner.lineTo(cx, s - 3.0);
            inner.lineTo(3.0, cy);
            inner.closePath();
            g.setColor(new Color(rgb));
            g.fill(inner);
            g.setColor(new Color(0xFFFFFF));
            if (index == HudLayout.SPRITE_LEADER) {
                g.fillRect(7, 6, 2, 4);
                g.fillRect(6, 7, 4, 2);
            } else {
                g.fillOval(6, 6, 4, 4);
            }
        } else if (index == HudLayout.SPRITE_AIRDROP_FALLING || index == HudLayout.SPRITE_AIRDROP_LANDED) {
            boolean falling = index == HudLayout.SPRITE_AIRDROP_FALLING;
            // Sandik govdesi
            int bodyY = falling ? 8 : 4;
            g.setColor(new Color(0xFFB02E));
            g.fillRoundRect(3, bodyY, 10, 9, 2, 2);
            g.setColor(new Color(80, 45, 5, 240));
            g.setStroke(new BasicStroke(1.2f));
            g.drawRoundRect(3, bodyY, 10, 9, 2, 2);
            g.drawLine(8, bodyY, 8, bodyY + 9);
            g.drawLine(3, bodyY + 4, 13, bodyY + 4);
            if (falling) {
                // Parasut kubbe ve ipler
                g.setColor(new Color(0xFFFFFF));
                g.fillArc(2, 0, 12, 8, 0, 180);
                g.setColor(new Color(40, 40, 50, 230));
                g.setStroke(new BasicStroke(1.0f));
                g.drawLine(3, 4, 6, 9);
                g.drawLine(13, 4, 10, 9);
            }
        }
        g.dispose();
        return img;
    }

    private byte[] buildPanel() throws IOException {
        int s = HudLayout.PANEL_SIZE;
        int c = s / 2;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // Arka plan (yarim saydam koyu lacivert)
        g.setColor(new Color(13, 23, 24, 210));
        g.fillRoundRect(0, 0, s, s, 12, 12);
        // Izgara cizgileri (4x4 bolme)
        g.setColor(new Color(150, 190, 255, 36));
        g.setStroke(new BasicStroke(1f));
        for (int i = 1; i < 4; i++) {
            int p = i * s / 4;
            g.drawLine(p, 5, p, s - 5);
            g.drawLine(5, p, s - 5, p);
        }
        // Kenarlik
        g.setColor(new Color(215, 224, 221, 125));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(1, 1, s - 3, s - 3, 11, 11);
        // Kose vurgulari
        g.setColor(new Color(255, 181, 45, 255));
        g.setStroke(new BasicStroke(2f));
        g.drawLine(3, 9, 3, 3);
        g.drawLine(3, 3, 9, 3);
        g.drawLine(s - 3, 9, s - 3, 3);
        g.drawLine(s - 3, 3, s - 9, 3);
        // Merkez nisangah
        g.setColor(new Color(255, 255, 255, 110));
        g.setStroke(new BasicStroke(1f));
        g.drawLine(c - 5, c, c - 2, c);
        g.drawLine(c + 2, c, c + 5, c);
        g.drawLine(c, c - 5, c, c - 2);
        g.drawLine(c, c + 2, c, c + 5);
        // Kuzey harfi (N) - ust orta
        g.setColor(new Color(255, 220, 120, 235));
        this.drawMiniLetter(g, 'N', c - 2, 4);
        g.dispose();
        stampCorners(img, s, s, metaPixel(s, s, 1));
        return png(img);
    }

    /** 5x7 mini harfi 1x olcekle cizer (panel icin). */
    private void drawMiniLetter(Graphics2D g, char c, int x, int y) {
        String[] glyph = this.font5x7.get(c);
        if (glyph == null) {
            return;
        }
        for (int r = 0; r < glyph.length; r++) {
            for (int col = 0; col < glyph[r].length(); col++) {
                if (glyph[r].charAt(col) == '1') {
                    g.fillRect(x + col, y + r, 1, 1);
                }
            }
        }
    }
}
