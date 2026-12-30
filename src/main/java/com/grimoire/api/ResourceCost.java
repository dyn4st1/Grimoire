package com.grimoire.api;

/**
 * Reserved resource consumption contract (mana / stamina / future authority charges).
 * v0.4.0 spells use ResourceCost.ZERO; future mana systems validate and deduct via this record.
 */
public record ResourceCost(float mana, float stamina) {
    public static final ResourceCost ZERO = new ResourceCost(0.0F, 0.0F);

    public boolean isFree() {
        return mana <= 0.0F && stamina <= 0.0F;
    }
}
