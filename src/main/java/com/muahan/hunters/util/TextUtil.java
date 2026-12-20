/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver$Single
 */
package com.muahan.hunters.util;

import java.util.ArrayList;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

public final class TextUtil {
    private TextUtil() {
    }

    public static TagResolver[] tags(String ... keyValues) {
        ArrayList<TagResolver.Single> resolvers = new ArrayList<TagResolver.Single>(keyValues.length / 2);
        int i = 0;
        while (i + 1 < keyValues.length) {
            resolvers.add(Placeholder.unparsed((String)keyValues[i], (String)keyValues[i + 1]));
            i += 2;
        }
        return (TagResolver[])resolvers.toArray(TagResolver[]::new);
    }

    public static net.kyori.adventure.text.Component line(String text, net.kyori.adventure.text.format.TextColor color) {
        return net.kyori.adventure.text.Component.text(text, color)
            .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false);
    }

    public static String bar(int value, int max, int width) {
        int filled = max <= 0 ? 0 : (int) Math.round((double) Math.max(0, Math.min(value, max)) / max * width);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < width; i++) {
            sb.append(i < filled ? '▮' : '▯');
        }
        return sb.toString();
    }

    public static String formatClock(int totalSeconds) {
        if (totalSeconds < 0) {
            totalSeconds = 0;
        }
        return "%d:%02d".formatted(totalSeconds / 60, totalSeconds % 60);
    }

    public static String formatDuration(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        if (minutes <= 0) {
            return seconds + "s";
        }
        if (seconds == 0) {
            return minutes + "dk";
        }
        return minutes + "dk " + seconds + "s";
    }
}

