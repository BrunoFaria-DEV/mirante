package br.com.mirante.processos.app;

import br.com.mirante.mapa.app.CaixaDoMapa;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Caixinha "Processo": CPU, memória e quantidade de processos do agente principal de cada sessão. */
@Component
class CaixaProcesso implements CaixaDoMapa {

    record Dados(
            boolean vivo,
            Long pid,
            double cpu,
            long memoriaKb,
            int processos,
            List<MonitorProcessos.Amostra> historico) {}

    private static final Set<String> VIVAS = Set.of("ATIVA", "AGUARDANDO", "AGUARDANDO_COTA", "OCIOSA");
    private final MonitorProcessos monitor;

    CaixaProcesso(MonitorProcessos monitor) {
        this.monitor = monitor;
    }

    @Override
    public String tipo() {
        return "processo";
    }

    @Override
    public int ordem() {
        return 10;
    }

    @Override
    public Optional<Caixa> montar(Alvo alvo) {
        if (!alvo.principal() || !monitor.ativo() || !podeVer()) {
            return Optional.empty();
        }
        var metrica = monitor.daSessao(alvo.sessaoId());
        if (metrica.isEmpty()) {
            return VIVAS.contains(alvo.statusSessao())
                    ? Optional.of(
                            new Caixa(tipo(), "Processo", "microchip", new Dados(false, null, 0, 0, 0, List.of())))
                    : Optional.empty();
        }
        var m = metrica.get();
        return Optional.of(new Caixa(
                tipo(),
                "Processo",
                "microchip",
                new Dados(true, m.pid(), m.cpu(), m.memoriaKb(), m.processos(), m.historico())));
    }

    private static boolean podeVer() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "PROCESSO_VER".equals(a.getAuthority()));
    }
}
