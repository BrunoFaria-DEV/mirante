package br.com.mirante.adaptadores.codex;

import br.com.mirante.adaptadores.codex.MapeadorCodex.Estado;
import br.com.mirante.adaptadores.codex.MapeadorCodex.LeituraCota;
import br.com.mirante.ingestao.app.Ingestao;
import br.com.mirante.ingestao.app.RegistroCotas;
import br.com.mirante.ingestao.domain.EventoNormalizado;
import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.FonteRepository;
import br.com.mirante.ingestao.domain.TipoFonte;
import jakarta.annotation.PostConstruct;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.Channels;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Lê as sessões do Codex CLI em {@code ~/.codex/sessions/AAAA/MM/DD/rollout-*.jsonl} de forma incremental (posição
 * salva em {@code posicoes_leitura}), envia os eventos à ingestão e registra os limites de uso.
 */
@Component
@DependsOnDatabaseInitialization
@ConditionalOnProperty(prefix = "mirante.codex", name = "ativo", havingValue = "true")
public class LeitorCodex {

    private static final Logger log = LoggerFactory.getLogger(LeitorCodex.class);

    private record Posicao(long bytes) {}

    private record EstadoArquivo(long posicao, Estado mapeador) {}

    private final ConfiguracaoCodex config;
    private final FonteRepository fontes;
    private final Ingestao ingestao;
    private final RegistroCotas cotas;
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final TransactionTemplate transacao;
    private final Map<Path, EstadoArquivo> estados = new HashMap<>();
    private final ZoneId fuso = ZoneId.systemDefault();
    private long fonteId;

    LeitorCodex(
            ConfiguracaoCodex config,
            FonteRepository fontes,
            Ingestao ingestao,
            RegistroCotas cotas,
            JdbcClient jdbc,
            ObjectMapper mapper,
            PlatformTransactionManager transacoes) {
        this.config = config;
        this.fontes = fontes;
        this.ingestao = ingestao;
        this.cotas = cotas;
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.transacao = new TransactionTemplate(transacoes);
    }

    @PostConstruct
    void garantirFonte() {
        fonteId = fontes.findByNome(config.fonte())
                .orElseGet(() -> fontes.save(new Fonte(config.fonte(), TipoFonte.CODEX, "Sessões locais do Codex CLI")))
                .getId();
    }

    @Scheduled(fixedDelayString = "${mirante.codex.intervalo-segundos:5}", timeUnit = TimeUnit.SECONDS)
    public synchronized void ler() {
        Path raiz = config.diretorio().toAbsolutePath().normalize();
        if (!Files.isDirectory(raiz)) {
            return;
        }
        try (var caminhos = Files.find(
                raiz,
                4,
                (arquivo, atributos) -> atributos.isRegularFile()
                        && arquivo.getFileName().toString().startsWith("rollout-")
                        && arquivo.getFileName().toString().endsWith(".jsonl"))) {
            List<Path> arquivos = caminhos.sorted().toList();
            estados.keySet().retainAll(arquivos);
            for (Path arquivo : arquivos) {
                try {
                    processar(arquivo);
                } catch (IOException | RuntimeException e) {
                    log.warn(
                            "Falha ao ler a sessão do Codex {} ({})",
                            arquivo,
                            e.getClass().getSimpleName());
                }
            }
        } catch (IOException | UncheckedIOException e) {
            log.warn("Falha ao listar sessões do Codex em {}", raiz, e);
        }
    }

    /** Id da sessão pelo nome do arquivo: rollout-AAAA-MM-DDTHH-MM-SS-&lt;uuid&gt;.jsonl. */
    static String sessaoDoArquivo(String nome) {
        String base = nome.substring(0, nome.length() - ".jsonl".length());
        return base.length() >= 36 ? base.substring(base.length() - 36) : base;
    }

    private void processar(Path arquivo) throws IOException {
        BasicFileAttributes atributos = Files.readAttributes(arquivo, BasicFileAttributes.class);
        Posicao salva = jdbc.sql("SELECT posicao FROM posicoes_leitura WHERE caminho = ?")
                .param(arquivo.toString())
                .query((rs, n) -> new Posicao(rs.getLong(1)))
                .optional()
                .orElse(null);
        if (salva == null
                && atributos
                        .lastModifiedTime()
                        .toInstant()
                        .isBefore(Instant.now().minus(config.importarDias(), ChronoUnit.DAYS))) {
            salvarPosicao(arquivo, atributos.size());
            return;
        }
        boolean encolheu = salva != null && atributos.size() < salva.bytes();
        long inicio = salva == null || encolheu ? 0 : salva.bytes();
        if (inicio == atributos.size()) {
            return;
        }
        EstadoArquivo anterior = estados.get(arquivo);
        if (anterior != null && anterior.posicao() != inicio) {
            anterior = null;
        }
        List<EventoNormalizado> lote = new ArrayList<>();
        Map<String, LeituraCota> leituras = new LinkedHashMap<>();
        EstadoArquivo novo = lerLinhas(arquivo, inicio, atributos.size(), anterior, lote, leituras);
        if (novo.posicao() == inicio && lote.isEmpty()) {
            return;
        }
        transacao.executeWithoutResult(status -> {
            ingestao.receber(fonteId, lote);
            for (LeituraCota l : leituras.values()) {
                cotas.registrar(
                        fonteId,
                        l.limite(),
                        RegistroCotas.rotuloJanela(l.janelaMinutos()),
                        l.janelaMinutos(),
                        l.percentual(),
                        l.resetaEm(),
                        l.quando());
            }
            salvarPosicao(arquivo, novo.posicao());
        });
        estados.put(arquivo, novo);
    }

    private EstadoArquivo lerLinhas(
            Path arquivo,
            long inicio,
            long tamanho,
            EstadoArquivo anterior,
            List<EventoNormalizado> lote,
            Map<String, LeituraCota> leituras)
            throws IOException {
        // Sem estado em memória (ex.: reinício), relê desde o começo para reconstruir tokens e título,
        // mas só envia o que vem depois da posição salva.
        Estado estado = anterior == null ? new Estado() : anterior.mapeador();
        String sessao = sessaoDoArquivo(arquivo.getFileName().toString());
        long posicao = anterior == null ? 0 : inicio;
        long completa = inicio;
        try (var canal = Files.newByteChannel(arquivo)) {
            canal.position(posicao);
            try (var entrada = new BufferedInputStream(Channels.newInputStream(canal), 1 << 16)) {
                var bytes = new ByteArrayOutputStream();
                int b;
                while (posicao < tamanho && (b = entrada.read()) != -1) {
                    posicao++;
                    if (b != '\n') {
                        bytes.write(b);
                        continue;
                    }
                    try {
                        JsonNode linha = mapper.readTree(bytes.toByteArray());
                        if (linha != null && linha.isObject()) {
                            var resultado = MapeadorCodex.mapear(linha, estado, sessao, fuso);
                            if (posicao > inicio) {
                                lote.addAll(resultado.eventos());
                            }
                            resultado.cotas().forEach(c -> leituras.put(c.limite(), c));
                        }
                    } catch (JacksonException e) {
                        log.debug("Linha inválida em {} até o byte {}", arquivo, posicao);
                    }
                    completa = Math.max(completa, posicao);
                    bytes.reset();
                }
            }
        }
        return new EstadoArquivo(completa, estado);
    }

    private void salvarPosicao(Path arquivo, long posicao) {
        jdbc.sql("""
                INSERT INTO posicoes_leitura (caminho, posicao) VALUES (?, ?)
                ON CONFLICT (caminho) DO UPDATE SET posicao = EXCLUDED.posicao, atualizado_em = now()
                """).params(arquivo.toString(), posicao).update();
    }
}
