package com.grimoire.config;

/**
 * Independent incantation subtitle language setting (decoupled from Minecraft's game language).
 * Supports Chinese (ZH), Japanese (JA), and English (EN) selectable from the Grimoire config screen.
 */
public enum IncantationLanguage {
    ZH("中文", new String[]{
            "银穹垂幕。",
            "万籁归寂。",
            "远近无界。",
            "一线断界！"
    }),
    JA("日本語", new String[]{
            "銀の帳。",
            "万象よ、静まれ。",
            "遠近は消え、",
            "世界を断て。"
    }),
    EN("English", new String[]{
            "Silver veil.",
            "All falls silent.",
            "Distance dissolves.",
            "World, divide."
    });

    private final String nativeLabel;
    private final String[] lines;

    IncantationLanguage(String nativeLabel, String[] lines) {
        this.nativeLabel = nativeLabel;
        this.lines = lines;
    }

    public String getNativeLabel() {
        return nativeLabel;
    }

    public String[] getLines() {
        return lines;
    }

    public String getLine(int index) {
        if (index < 0 || index >= lines.length) return "";
        return lines[index];
    }

    public IncantationLanguage next() {
        IncantationLanguage[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
