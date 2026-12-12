package br.com.mirante.ingestao.app;

import br.com.mirante.ingestao.domain.DestinoEventos;
import br.com.mirante.ingestao.domain.EventoNormalizado;
import br.com.mirante.ingestao.domain.FonteRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Porta de entrada única para os adaptadores: aplica as regras comuns (truncar resumos, marcar a fonte) e
 * repassa cada evento ao {@link DestinoEventos}. Cada evento é gravado em transação própria.
 */
@Service
public class Ingestao {

    public record Resultado(int aceitos, int repetidos) {}

    private final DestinoEventos destino;
    private final FonteRepository fontes;
    private final int tamanhoMaximoResumo;

    Ingestao(
            DestinoEventos destino,
            FonteRepository fontes,
            @Value("${mirante.monitoramento.tamanho-maximo-resumo:500}") int tamanhoMaximoResumo) {
        this.destino = destino;
        this.fontes = fontes;
        this.tamanhoMaximoResumo = tamanhoMaximoResumo;
    }

    public Resultado receber(long fonteId, List<EventoNormalizado> eventos) {
        int aceitos = 0;
        Instant ultimo = null;
        for (EventoNormalizado e : eventos) {
            if (destino.registrar(fonteId, e.comResumo(truncar(e.resumo())))) {
                aceitos++;
            }
            if (ultimo == null || e.ocorridoEm().isAfter(ultimo)) {
                ultimo = e.ocorridoEm();
            }
        }
        if (ultimo != null) {
            fontes.marcarEvento(fonteId, ultimo);
        }
        return new Resultado(aceitos, eventos.size() - aceitos);
    }

    String truncar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.strip().replaceAll("\\s+", " ");
        return limpo.length() <= tamanhoMaximoResumo ? limpo : limpo.substring(0, tamanhoMaximoResumo - 1) + "…";
    }
}
