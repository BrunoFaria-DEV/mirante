package br.com.mirante.retomada.app;

import br.com.mirante.mapa.app.CaixaDoMapa;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Caixinha "Retomada": se está ligada, se há parada por cota e quando/como vai retomar. */
@Component
class CaixaRetomada implements CaixaDoMapa {

    record Dados(
            UUID sessao,
            boolean ativa,
            boolean podeGerenciar,
            boolean simulacao,
            String status,
            String motivo,
            Instant retomarEm,
            Integer tentativa,
            int maxTentativas,
            String comando,
            String saida,
            Integer codigoSaida,
            Instant concluidaEm) {}

    private final SentinelaRetomada sentinela;
    private final ConfiguracaoRetomada config;

    CaixaRetomada(SentinelaRetomada sentinela, ConfiguracaoRetomada config) {
        this.sentinela = sentinela;
        this.config = config;
    }

    @Override
    public String tipo() {
        return "retomada";
    }

    @Override
    public int ordem() {
        return 30;
    }

    @Override
    public Optional<Caixa> montar(Alvo alvo) {
        if (!alvo.principal() || !config.ativo()) {
            return Optional.empty();
        }
        var s = sentinela.situacao(alvo.sessaoId()).orElse(null);
        String motivo = s == null ? null : s.motivo();
        return Optional.of(new Caixa(
                tipo(),
                "Retomada",
                "rotate",
                new Dados(
                        alvo.sessao(),
                        alvo.retomadaAtiva(),
                        podeGerenciar(),
                        !sentinela.executaComandos(),
                        s == null ? null : s.status().name(),
                        motivo,
                        s == null ? null : s.retomarEm(),
                        s == null ? null : s.tentativa(),
                        sentinela.maxTentativas(),
                        s == null ? null : s.comando(),
                        s == null ? null : (s.saida() != null ? s.saida() : motivo),
                        s == null ? null : s.codigoSaida(),
                        s == null ? null : s.concluidaEm())));
    }

    private static boolean podeGerenciar() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null
                && auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch("RETOMADA_GERENCIAR"::equals);
    }
}
