package br.com.mirante.mapa.app;

import java.util.Optional;
import java.util.UUID;

/**
 * Ponto de extensão do Mapa: uma "caixinha" desenhada sobre a linha que liga um nó ao nó de cima. Para criar uma
 * nova, implemente esta interface como {@code @Component} e registre um componente Svelte com o mesmo {@link #tipo()}
 * em {@code frontend/src/islands/caixas/index.js}. O usuário não cria caixinhas; elas vêm do código.
 */
public interface CaixaDoMapa {

    /** Identificador estável, usado pelo frontend para escolher o componente (ex.: {@code processo}). */
    String tipo();

    /** Ordem de exibição na linha (menor primeiro). */
    default int ordem() {
        return 100;
    }

    /** Dados da caixinha para a ligação que chega em {@code alvo}, ou vazio se ela não se aplica ali. */
    Optional<Caixa> montar(Alvo alvo);

    /** O nó que recebe a ligação: um agente de uma sessão. */
    record Alvo(
            long sessaoId,
            UUID sessao,
            String tipoFonte,
            String idExterno,
            String diretorio,
            String statusSessao,
            boolean retomadaAtiva,
            long agenteId,
            UUID agente,
            boolean principal) {}

    /** O que vai para a tela: título curto e os dados que o componente Svelte entende. */
    record Caixa(String tipo, String titulo, String icone, Object dados) {}
}
