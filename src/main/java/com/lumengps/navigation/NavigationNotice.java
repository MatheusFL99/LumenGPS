package com.lumengps.navigation;

/** Portuguese fallbacks preserve the server's existing language for unmodified vanilla clients. */
public enum NavigationNotice {
    SEARCHING("searching", "Buscando portais ativos próximos em chunks carregados..."),
    ESTIMATE("estimate", "Nenhum portal ativo encontrado em chunks carregados num raio horizontal de 64 blocos. Estimativa 8:1 para '%s' em X %s / Z %s nesta dimensão. A passagem segura depende do terreno. Atravesse um portal manualmente para retomar a rota automaticamente."),
    PORTAL("portal", "Portal ativo mais próximo para '%s' em X %s / Y %s / Z %s, entre os chunks carregados num raio horizontal de 64 blocos. Atravesse manualmente para retomar a rota automaticamente. O vínculo com o destino depende do Minecraft."),
    READY("ready", "Rota de aproximação calculada. Atravesse um portal para retomar a navegação até o waypoint."),
    ARRIVED("arrived", "Estimativa de travessia alcançada. A rota até '%s' será retomada automaticamente ao mudar para a dimensão do destino."),
    PORTAL_ARRIVED("portal_arrived", "Portal próximo alcançado. Atravesse para retomar automaticamente a rota até '%s'."),
    HUD("hud", "LumenGPS: estimativa de travessia %sm (%s)"),
    PORTAL_HUD("portal_hud", "LumenGPS: portal %sm (%s)"),
    DISABLED("disabled", "Waypoint está em uma dimensão diferente (%s). A assistência entre dimensões está desativada."),
    UNSUPPORTED("unsupported", "Dimensão incompatível (%s). A assistência atende Overworld e Nether. Nenhuma nova rota foi iniciada."),
    OUT_OF_RANGE("out_of_range", "Nenhum portal ativo encontrado na busca local. A estimativa 8:1 está fora dos limites ou da borda desta dimensão. Nenhuma rota assistida foi iniciada."),
    DIMENSION_CHANGED("dimension_changed", "Dimensão alterada. Rota cancelada. Use /gps go para iniciar outra rota."),
    STOPPED("stopped", "Assistência entre dimensões desativada. Rota assistida cancelada."),
    RESUMING("resuming", "Retomando automaticamente a rota até '%s' nesta dimensão..."),
    MISSING("missing", "Waypoint '%s' removido ou alterado durante a travessia. Rota cancelada."),
    FAILED("failed", "Não foi possível calcular a rota assistida. Use /gps go para tentar novamente."),
    HELP("help", "Assistência opcional Overworld/Nether (OP /gps config set enableDimensionAssist true). Busca portais ativos em chunks carregados num raio horizontal de 64 blocos. Usa estimativa 8:1 quando nenhum é encontrado. A rota retoma automaticamente após a travessia."),
    CONFIG_LABEL("config_label", "Assistência entre Dimensões (portais e retomada)");

    private final String key;
    private final String fallback;
    NavigationNotice(String suffix, String fallback) {
        this.key = "lumengps.command.dimension_assist." + suffix;
        this.fallback = fallback;
    }
    public String key() { return key; }
    public String fallback() { return fallback; }
}
