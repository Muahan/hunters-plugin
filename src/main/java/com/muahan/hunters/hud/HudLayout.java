package com.muahan.hunters.hud;

/**
 * HUD resource pack sabitleri: ozel font kod noktalari, paletler ve shader ile
 * paylasilan ekran konum kodlamasi.
 *
 * Renk kodlamasi (vertex Color.rgb -> 23 bit payload):
 *   payload = (mode << 21) | (x 11 bit << 10) | (y 10 bit)
 *   R = 128 | (payload >> 16)   (R >= 128 -> golge gecisi R/4 < 128 oldugu icin ayirt edilir)
 *   G = (payload >> 8) & 0xFF
 *   B = payload & 0xFF
 * Konum birimleri "mantiksal piksel"dir: shader unit = round(ScreenSize.y / 450) ile
 * fiziksel piksele cevirir (1080p'de unit = 2, yani 1 mantiksal px = 2 ekran px).
 *
 * Mode: 0 = sag ust (x: sag kenardan sola, y: tepeden asagi)
 *       1 = ust orta (x: ekran merkezinden isaretli, y: tepeden asagi)
 *       2 = alt orta (x: ekran merkezinden isaretli, y: alttan yukari)
 *       3 = sol ust (x: sol kenardan saga, y: tepeden asagi)
 * Merkez modlarinda xHalf = 2 * (merkezden yatay kayma px), digerlerinde xHalf = 2 * (kenardan uzaklik px).
 */
public final class HudLayout {
    private HudLayout() {
    }

    public static final int MODE_TOP_RIGHT = 0;
    public static final int MODE_TOP_CENTER = 1;
    public static final int MODE_BOTTOM_CENTER = 2;
    public static final int MODE_TOP_LEFT = 3;

    // Ozel font kod noktalari (BMP Private Use Area)
    public static final int TEXT_BASE = 0xE000;      // normal metin (7x9 hucre), 9 palet
    public static final int SPRITE_BASE = 0xE400;    // 16x16 marker sprite'lari (56 hucre)
    public static final int PANEL_CHAR = 0xE500;     // 96x96 minimap paneli
    public static final int TEXT_BIG_BASE = 0xE600;  // buyuk metin (14x18 hucre), 9 palet

    public static final int CELL_W = 7;
    public static final int CELL_H = 9;
    public static final int LINE_H = 11;
    public static final int BIG_CELL_W = 14;
    public static final int BIG_CELL_H = 18;
    public static final int BIG_LINE_H = 22;
    public static final int SPRITE_SIZE = 16;
    public static final int PANEL_SIZE = 96;
    public static final int PANEL_MARGIN = 8;
    public static final int PANEL_CENTER_FROM_RIGHT = PANEL_MARGIN + PANEL_SIZE / 2;
    public static final int PANEL_CENTER_Y = PANEL_MARGIN + PANEL_SIZE / 2;
    public static final int PANEL_RADIUS = 38;

    /** Desteklenen karakterler (HUD fontu buyuk harf; kucuk harfler buyuge cevrilir). */
    public static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,:!?-+/()[]<>%*=#@&$^~;'\"|\\_ ★✈⚔●○▮▯";
    public static final int ALPHA_SIZE = ALPHABET.length();
    public static final int PALETTE_COUNT = 9;

    public static final int[] PALETTE_RGB = {
        0xFFFFFF, // 0 beyaz
        0xCFCFCF, // 1 acik gri
        0x8A8A8A, // 2 gri
        0xFF5555, // 3 kirmizi
        0xFFB52D, // 4 altin
        0x57E898, // 5 yesil
        0x68C7FF, // 6 acik mavi
        0xFFFF55, // 7 sari
        0x10141C  // 8 golge / koyu
    };
    public static final int P_WHITE = 0;
    public static final int P_LIGHT = 1;
    public static final int P_GRAY = 2;
    public static final int P_RED = 3;
    public static final int P_GOLD = 4;
    public static final int P_GREEN = 5;
    public static final int P_AQUA = 6;
    public static final int P_YELLOW = 7;
    public static final int P_SHADOW = 8;

    // Marker sprite indeksleri
    public static final int SPRITE_SELF_BASE = 0;   // 0..15 yon oklari (0 = kuzey/yukari, saat yonunde)
    public static final int SPRITE_SELF_DIRS = 16;
    public static final int SPRITE_ENEMY = 16;
    public static final int SPRITE_LEADER = 17;
    public static final int SPRITE_AIRDROP_FALLING = 18;
    public static final int SPRITE_AIRDROP_LANDED = 19;
    public static final int SPRITE_COUNT = 56; // 20..52: arazi şeritleri

    public static char textChar(int palette, char ch) {
        int idx = ALPHABET.indexOf(ch);
        if (idx < 0) {
            idx = ALPHABET.indexOf('?');
        }
        return (char) (TEXT_BASE + palette * ALPHA_SIZE + idx);
    }

    public static char bigTextChar(int palette, char ch) {
        int idx = ALPHABET.indexOf(ch);
        if (idx < 0) {
            idx = ALPHABET.indexOf('?');
        }
        return (char) (TEXT_BIG_BASE + palette * ALPHA_SIZE + idx);
    }

    public static char spriteChar(int spriteIndex) {
        return (char) (SPRITE_BASE + Math.max(0, Math.min(SPRITE_COUNT - 1, spriteIndex)));
    }

    /** Vertex Color degerine (0xRRGGBB) donusturur. */
    public static int color(int mode, int xHalf, int yPx) {
        int xBits;
        if (mode == MODE_TOP_CENTER || mode == MODE_BOTTOM_CENTER) {
            xBits = clamp(1024 + xHalf, 0, 2047);
        } else {
            xBits = clamp(xHalf, 0, 2047);
        }
        int yBits = clamp(yPx, 0, 1023);
        int payload = ((mode & 3) << 21) | (xBits << 10) | yBits;
        int r = 128 | ((payload >> 16) & 0x7F);
        int g = (payload >> 8) & 0xFF;
        int b = payload & 0xFF;
        return (r << 16) | (g << 8) | b;
    }

    private static int clamp(int v, int min, int max) {
        return v < min ? min : Math.min(v, max);
    }

    /** Metni HUD fontunun destekledigi buyuk harfli karsiligina cevirir. */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            sb.append(mapChar(text.charAt(i)));
        }
        return sb.toString();
    }

    private static char mapChar(char c) {
        if (ALPHABET.indexOf(c) >= 0) {
            return c;
        }
        if (c == 'İ' || c == 'ı') {
            return 'I';
        }
        if (c == 'Ş' || c == 'ş') {
            return 'S';
        }
        if (c == 'Ğ' || c == 'ğ') {
            return 'G';
        }
        if (c == 'Ü' || c == 'ü') {
            return 'U';
        }
        if (c == 'Ö' || c == 'ö') {
            return 'O';
        }
        if (c == 'Ç' || c == 'ç') {
            return 'C';
        }
        if (c == '\n' || c == '\r' || c == '\t') {
            return ' ';
        }
        switch (c) {
            case '⟳': return '~';
            case '→': return '>';
            case '←': return '<';
            case '•': return '*';
            case '✚': return '+';
            case '—': return '-';
            case '–': return '-';
            case '…': return '.';
            case '█': return '▮';
            case '░': return '▯';
            case '☠': return '!';
            case '»': return '>';
            case '«': return '<';
            case '×': return '*';
            default:
                break;
        }
        char up = Character.toUpperCase(c);
        if (ALPHABET.indexOf(up) >= 0) {
            return up;
        }
        // Turkce disi aksanli harfleri temel harfe indir
        String decomposed = java.text.Normalizer.normalize(String.valueOf(up), java.text.Normalizer.Form.NFD);
        char base = decomposed.charAt(0);
        if (ALPHABET.indexOf(base) >= 0) {
            return base;
        }
        return '?';
    }
}
