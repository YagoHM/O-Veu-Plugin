package com.player.veumort.enchants;

public enum CustomEnchant {

    PARALISAR(
            "Paralisador",
            "Tem chance de imobilizar o alvo ao atacar.",
            3   // nível máximo
    ),
    DRENAR(
            "Drenagem",
            "Rouba vida do alvo a cada golpe.",
            3
    ),
    FRAGMENTAR(
            "Fragmentação",
            "Causa dano adicional baseado na armadura do alvo.",
            3
    ),
    ESPECTRAL(
            "Espectral",
            "Seus projéteis atravessam parte da proteção do alvo.",
            2
    );

    private final String displayName;
    private final String description;
    private final int maxLevel;

    CustomEnchant(String displayName, String description, int maxLevel) {
        this.displayName = displayName;
        this.description = description;
        this.maxLevel = maxLevel;
    }

    public String getDisplayName() { return displayName; }
    public String getDescription()  { return description; }
    public int    getMaxLevel()     { return maxLevel; }
    public String getPdcKey()       { return "ce_" + name().toLowerCase(); }
}