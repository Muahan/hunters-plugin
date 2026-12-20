package com.muahan.hunters.hud;

/** 1.21.11 (resource pack format 75) core shader kaynaklari: rendertype_text override. */
public final class HudShaders {
    private HudShaders() {
    }

    public static final String CONFIG = """
        // Hunters HUD shader sabitleri
        #define HUD_DEPTH -0.9999
        """;

    public static final String VERTEX = """
        #version 330

        #moj_import <hunters:hud_config.glsl>
        #moj_import <minecraft:fog.glsl>
        #moj_import <minecraft:dynamictransforms.glsl>
        #moj_import <minecraft:globals.glsl>
        #moj_import <minecraft:projection.glsl>

        in vec3 Position;
        in vec4 Color;
        in vec2 UV0;
        in ivec2 UV2;

        uniform sampler2D Sampler0;
        uniform sampler2D Sampler2;

        out float sphericalVertexDistance;
        out float cylindricalVertexDistance;
        out vec4 vertexColor;
        out vec2 texCoord0;
        flat out int hudMode;

        #moj_import <hunters:hud_vertex.glsl>

        void main() {
            hudMode = 0;

            gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

            sphericalVertexDistance = fog_spherical_distance(Position);
            cylindricalVertexDistance = fog_cylindrical_distance(Position);
            vertexColor = Color * texelFetch(Sampler2, UV2 / 16, 0);
            texCoord0 = UV0;

            if (hud_apply()) {
                hudMode = 1;
            }
        }
        """;

    public static final String FRAGMENT = """
        #version 330

        #moj_import <minecraft:fog.glsl>
        #moj_import <minecraft:dynamictransforms.glsl>

        uniform sampler2D Sampler0;

        in float sphericalVertexDistance;
        in float cylindricalVertexDistance;
        in vec4 vertexColor;
        in vec2 texCoord0;
        flat in int hudMode;

        out vec4 fragColor;

        void main() {
            vec4 color = texture(Sampler0, texCoord0);

            if (hudMode != 0) {
                // HUD glifi: renk dogrudan atlastan gelir, vertex rengi konum tasir.
                color *= ColorModulator;
                if (color.a < 0.02) {
                    discard;
                }
                fragColor = color;
                return;
            }

            color *= vertexColor * ColorModulator;
            if (color.a < 0.1) {
                discard;
            }

            fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
        }
        """;

    public static final String VERTEX_BODY = """
        // Hunters HUD: ozel font gliflerini (kose magic pixel'li) ekran konumuna tasir.
        // 1.21.11 metin quad sirasi (NMinimap ile ayni): 0=TL, 1=BL, 2=BR, 3=TR
        const vec2[] HUD_CORNERS = vec2[](vec2(0.0, 0.0), vec2(0.0, 1.0), vec2(1.0, 1.0), vec2(1.0, 0.0));

        bool hud_apply() {
            ivec2 texSize = textureSize(Sampler0, 0);
            if (texSize.x <= 0 || texSize.y <= 0) {
                return false;
            }

            vec2 corner = HUD_CORNERS[gl_VertexID % 4];
            ivec2 edge = ivec2(round(UV0 * vec2(texSize)));
            ivec2 texel = edge - ivec2(corner);
            if (texel.x < 0 || texel.y < 0 || texel.x >= texSize.x || texel.y >= texSize.y) {
                return false;
            }

            vec4 meta = texelFetch(Sampler0, texel, 0);
            if (round(meta.a * 255.0) != 3.0) {
                return false;
            }

            int r = int(round(Color.r * 255.0));
            if (r < 128) {
                // Golge gecisi (renk 1/4'e dusurulur): HUD gliflerinin golgesini gizle.
                gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                return true;
            }

            int g = int(round(Color.g * 255.0));
            int b = int(round(Color.b * 255.0));
            int payload = ((r - 128) << 16) | (g << 8) | b;
            int mode = (payload >> 21) & 3;
            int xBits = (payload >> 10) & 0x7FF;
            int yBits = payload & 0x3FF;

            // Mantiksal piksel birimi (1080p'de 2 ekran px = 1 mantiksal px)
            float unit = max(1.0, floor(ScreenSize.y / 450.0 + 0.5));
            vec2 logicalScreen = ScreenSize / unit;

            float xOff = float(xBits) * 0.5;
            float yOff = float(yBits);
            vec2 pos;
            if (mode == 0) {
                // sag ust: x sag kenardan sola, y tepeden asagi
                pos = vec2(logicalScreen.x - xOff, yOff);
            } else if (mode == 1) {
                // ust orta: x ekran merkezinden isaretli, y tepeden asagi
                pos = vec2(logicalScreen.x * 0.5 + (xOff - 512.0), yOff);
            } else if (mode == 2) {
                // alt orta: x ekran merkezinden isaretli, y alttan yukari
                pos = vec2(logicalScreen.x * 0.5 + (xOff - 512.0), logicalScreen.y - yOff);
            } else {
                // sol ust
                pos = vec2(xOff, yOff);
            }

            vec2 glyphSize = max(vec2(1.0), floor(meta.rg * 255.0 + 0.5));
            float scale = max(1.0, floor(meta.b * 255.0 + 0.5));
            pos += corner * glyphSize * scale;

            vec2 ndc = pos * unit * vec2(2.0, -2.0) / ScreenSize + vec2(-1.0, 1.0);
            gl_Position = vec4(ndc, HUD_DEPTH, 1.0);
            vertexColor = vec4(1.0);
            sphericalVertexDistance = 0.0;
            cylindricalVertexDistance = 0.0;
            return true;
        }
        """;
}
