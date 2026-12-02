package com.lumengps.navigation;

/** Portuguese fallbacks preserve the server's existing language for unmodified vanilla clients. */
public enum NavigationNotice {
    ESTIMATE("estimate", "Estimativa de travessia para '%s': X %s / Z %s nesta dimensão. Nenhum portal ou passagem segura é garantido. Atravesse um portal manualmente e use /gps go novamente na dimensão do destino."),
    READY("ready", "Rota para a estimativa de travessia calculada. Nenhum portal ou passagem segura é garantido."),
    ARRIVED("arrived", "Você alcançou apenas a estimativa de travessia, não o waypoint '%s'. Nenhum portal ou passagem segura é garantido. Atravesse manualmente e use /gps go novamente."),
    HUD("hud", "LumenGPS: estimativa de travessia %sm (%s); portal/passagem segura não garantidos"),
    DISABLED("disabled", "Waypoint está em uma dimensão diferente (%s). A assistência entre dimensões está desativada."),
    UNSUPPORTED("unsupported", "Waypoint está em uma dimensão diferente (%s). A assistência só oferece estimativas entre Overworld e Nether."),
    OUT_OF_RANGE("out_of_range", "A coordenada equivalente está fora dos limites ou da borda desta dimensão. Nenhuma rota de estimativa foi iniciada."),
    DIMENSION_CHANGED("dimension_changed", "Dimensão alterada. Rota cancelada; use /gps go novamente para recalcular."),
    STOPPED("stopped", "Assistência entre dimensões desativada. Rota de estimativa cancelada."),
    HELP("help", "Assistência opcional Overworld/Nether (OP: /gps config set enableDimensionAssist true): estimativa 8:1, sem portal/passagem segura garantidos; atravesse manualmente e use /gps go novamente."),
    CONFIG_LABEL("config_label", "Assistência entre Dimensões (estimativa 8:1)");

    private final String key;
    private final String fallback;
    NavigationNotice(String suffix, String fallback) {
        this.key = "lumengps.command.dimension_assist." + suffix;
        this.fallback = fallback;
    }
    public String key() { return key; }
    public String fallback() { return fallback; }
}
