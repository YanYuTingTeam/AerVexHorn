package com.aermini.vexhorn;

import org.bukkit.configuration.ConfigurationSection;

final class FlowLayout {
    private static final double DEFAULT_TRANSPARENCY = 0.525;
    final int height;
    final boolean background;
    private final String suffix;

    FlowLayout(ConfigurationSection config) {
        height = Math.max(0, Math.min(100, config.getInt("flowview.height", 15)));
        int pixels = Math.max(10, config.getInt("flowview.background-height", 14));
        double transparency = config.getDouble("flowview.background-transparency", DEFAULT_TRANSPARENCY);
        if (!Double.isFinite(transparency)) transparency = DEFAULT_TRANSPARENCY;
        int alpha = (int) Math.round((1 - Math.max(0, Math.min(1, transparency))) * 255);
        background = alpha > 0;
        // 旧客户端只读取正文和紧随其后的背景开关. API 会在末尾再追加一次开关.
        suffix = "<#>" + background + "<#>aervexhorn:1:" + alpha + ":" + pixels;
    }

    String format(String text) {
        return safeText(text) + suffix;
    }

    static String safeText(String text) {
        return text.replace("<S>", "＜S>")
                .replace("<#>", "＜#>")
                .replace("<##>", "＜##>")
                .replace("<#&>", "＜#&>")
                .replace("<&>", "＜&>");
    }
}
