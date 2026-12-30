package com.grimoire.spell;

import com.grimoire.config.IncantationLanguage;

/**
 * Universal trilingual incantation lines for CHANTED spells (v0.4.1).
 * Honors the independent ClientConfig.incantationLanguage() setting (ZH / JA / EN).
 */
public record SpellIncantation(String[] zh, String[] ja, String[] en) {
    public static final SpellIncantation NONE = new SpellIncantation(new String[0], new String[0], new String[0]);

    public String[] getLines(IncantationLanguage language) {
        if (language == null) return zh;
        return switch (language) {
            case ZH -> zh;
            case JA -> ja;
            case EN -> en;
        };
    }

    public boolean isEmpty() {
        return zh == null || zh.length == 0;
    }
}
