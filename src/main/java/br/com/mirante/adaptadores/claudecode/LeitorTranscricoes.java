package br.com.mirante.adaptadores.claudecode;

import static br.com.mirante.adaptadores.claudecode.DescricaoFerramenta.texto;
import static br.com.mirante.ingestao.domain.TipoEvento.*;

import br.com.mirante.adaptadores.claudecode.MapeadorTranscricao.Contexto;
import br.com.mirante.adaptadores.claudecode.MapeadorTranscricao.Subagente;
import br.com.mirante.ingestao.app.Ingestao;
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
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

@Component
@DependsOnDatabaseInitialization
@ConditionalOnProperty(prefix = "mirante.claude-code.transcricoes", name = "ativo", havingValue = "true")
public class LeitorTranscricoes {

    private static final Logger log = LoggerFactory.getLogger(LeitorTranscricoes.class);

    private record Posicao(long bytes, Instant atualizadaEm) {}

    private record Metadados(Subagente subagente, boolean finalizado, Instant modificadoEm) {}

    private record Estado(
            long posicao, Set<String> idsContados, boolean temTitulo, JsonNode ultimaLinha, Metadados meta) {}

    private final ConfiguracaoTranscricoes config;
    private final FonteRepository fontes;
    private final Ingestao ingestao;
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final TransactionTemplate transacao;
    private final Map<Path, Estado> estados = new HashMap<>();
    private long fonteId;

    LeitorTranscricoes(
            ConfiguracaoTranscricoes config,
            FonteRepository fontes,
            Ingestao ingestao,
            JdbcClient jdbc,
            ObjectMapper mapper,
            PlatformTransactionManager transacoes) {
        this.config = config;
        this.fontes = fontes;
        this.ingestao = ingestao;
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.transacao = new TransactionTemplate(transacoes);
    }

    @PostConstruct
    void garantirFonte() {
        fonteId = fontes.findByNome(config.fonte())
                .orElseGet(() -> fontes.save(
                        new Fonte(config.fonte(), TipoFonte.CLAUDE_CODE, "Transcrições locais do Claude Code")))
                .getId();
    }

    @Scheduled(
            fixedDelayString = "${mirante.claude-code.transcricoes.intervalo-segundos:5}",
            timeUnit = java.util.concurrent.TimeUnit.SECONDS)
    public synchronized void ler() {
        Path raiz = config.diretorio().toAbsolutePath().normalize();
        if (!Files.isDirectory(raiz)) {
            return;
        }
        try (var caminhos = Files.find(
                raiz, 4, (arquivo, atributos) -> atributos.isRegularFile() && transcricao(raiz.relativize(arquivo)))) {
            List<Path> arquivos = caminhos.sorted(
                            Comparator.comparingInt(Path::getNameCount).thenComparing(Comparator.naturalOrder()))
                    .toList();
            estados.keySet().retainAll(arquivos);
            for (Path arquivo : arquivos) {
                try {
                    processar(arquivo, raiz.relativize(arquivo));
                } catch (IOException | RuntimeException e) {
                    log.warn(
                            "Falha ao ler a transcrição {} ({})",
                            arquivo,
                            e.getClass().getSimpleName());
                }
            }
        } catch (IOException | UncheckedIOException e) {
            log.warn("Falha ao listar transcrições em {}", raiz, e);
        }
    }

    private static boolean transcricao(Path relativo) {
        String nome = relativo.getFileName().toString();
        return nome.endsWith(".jsonl")
                && (relativo.getNameCount() == 2
                        || (relativo.getNameCount() == 4
                                && "subagents".equals(relativo.getName(2).toString())
                                && nome.startsWith("agent-")));
    }

    private void processar(Path arquivo, Path relativo) throws IOException {
        BasicFileAttributes atributos = Files.readAttributes(arquivo, BasicFileAttributes.class);
        Instant modificadoEm = atributos.lastModifiedTime().toInstant();
        Posicao salva = jdbc.sql("SELECT posicao, atualizado_em FROM posicoes_leitura WHERE caminho = ?")
                .param(arquivo.toString())
                .query((rs, numero) ->
                        new Posicao(rs.getLong(1), rs.getTimestamp(2).toInstant()))
                .optional()
                .orElse(null);
        if (salva == null && modificadoEm.isBefore(Instant.now().minus(config.importarDias(), ChronoUnit.DAYS))) {
            salvarPosicao(arquivo, atributos.size());
            return;
        }
        boolean encolheu = salva != null && atributos.size() < salva.bytes();
        long inicio = salva == null || encolheu ? 0 : salva.bytes();
        String nome = arquivo.getFileName().toString();
        boolean subagente = relativo.getNameCount() == 4;
        String sessao = subagente ? relativo.getName(1).toString() : nome.substring(0, nome.length() - 6);
        Metadados meta = subagente ? metadados(arquivo, nome.substring(6, nome.length() - 6)) : null;
        Estado anterior = estados.get(arquivo);
        if (anterior != null && (anterior.posicao() != inicio || inicio == 0)) {
            anterior = null;
        }
        boolean metaMudou = meta != null
                && meta.modificadoEm() != null
                && (anterior != null
                        ? !meta.equals(anterior.meta())
                        : inicio == 0 || meta.modificadoEm().isAfter(salva.atualizadaEm()));
        if (inicio == atributos.size() && !metaMudou && !encolheu) {
            return;
        }
        Contexto contexto = new Contexto(sessao, meta == null ? null : meta.subagente(), modificadoEm);
        List<EventoNormalizado> lote = new ArrayList<>();
        Estado novo = lerLinhas(arquivo, inicio, atributos.size(), contexto, anterior, meta, lote);
        if (metaMudou && novo.ultimaLinha() != null) {
            String agente = idSubagente(novo.ultimaLinha(), meta.subagente());
            lote.add(contexto.evento(
                            novo.ultimaLinha(),
                            meta.finalizado() ? SUBAGENTE_FIM : METADADOS,
                            meta.finalizado() ? "subagente:" + agente + ":fim" : "meta",
                            meta.modificadoEm())
                    .build());
        }
        if (encolheu || novo.posicao() != inicio || !lote.isEmpty()) {
            transacao.executeWithoutResult(status -> {
                ingestao.receber(fonteId, lote);
                salvarPosicao(arquivo, novo.posicao());
            });
            estados.put(arquivo, novo);
        }
    }

    private Estado lerLinhas(
            Path arquivo,
            long inicio,
            long tamanho,
            Contexto contexto,
            Estado anterior,
            Metadados meta,
            List<EventoNormalizado> lote)
            throws IOException {
        Set<String> ids = anterior == null ? new HashSet<>() : new HashSet<>(anterior.idsContados());
        boolean temTitulo = anterior != null && anterior.temTitulo();
        JsonNode ultimaLinha = anterior == null ? null : anterior.ultimaLinha();
        long completa = inicio;
        long posicao = anterior == null ? 0 : inicio;
        try (var canal = Files.newByteChannel(arquivo)) {
            canal.position(posicao);
            try (var entrada = new BufferedInputStream(Channels.newInputStream(canal))) {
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
                        if (linha == null || !linha.isObject()) {
                            log.debug("Linha inválida em {} até o byte {}", arquivo, posicao);
                        } else {
                            var resultado = MapeadorTranscricao.mapear(linha, contexto, ids, temTitulo);
                            if (posicao > inicio) {
                                if (meta != null && inicio == 0 && ultimaLinha == null) {
                                    String agente = idSubagente(linha, meta.subagente());
                                    lote.add(contexto.evento(
                                                    linha,
                                                    SUBAGENTE_INICIO,
                                                    "subagente:" + agente + ":inicio",
                                                    contexto.quando(linha))
                                            .build());
                                }
                                lote.addAll(resultado.eventos());
                            }
                            temTitulo = resultado.temTituloPersonalizado();
                            // Guarda o contexto da última linha do agente para concluir pelo arquivo de metadados.
                            if (ultimaLinha == null || texto(linha, "cwd") != null || texto(linha, "agentId") != null) {
                                ultimaLinha = linha;
                            }
                        }
                    } catch (JacksonException | DateTimeParseException e) {
                        log.debug("Linha inválida em {} até o byte {}", arquivo, posicao);
                    }
                    completa = Math.max(completa, posicao);
                    bytes.reset();
                }
            }
        }
        return new Estado(completa, ids, temTitulo, ultimaLinha, meta);
    }

    private Metadados metadados(Path arquivo, String id) throws IOException {
        Path caminho = arquivo.resolveSibling("agent-" + id + ".meta.json");
        if (!Files.exists(caminho)) {
            return new Metadados(new Subagente(id, null, null, null, null), false, null);
        }
        Instant modificadoEm = Files.getLastModifiedTime(caminho).toInstant();
        JsonNode meta = mapper.readTree(Files.readAllBytes(caminho));
        return new Metadados(
                new Subagente(
                        id,
                        texto(meta, "agentType"),
                        texto(meta, "description"),
                        texto(meta, "toolUseId"),
                        texto(meta, "model")),
                meta.path("finished").asBoolean(false),
                modificadoEm);
    }

    private static String idSubagente(JsonNode linha, Subagente subagente) {
        String id = texto(linha, "agentId");
        return id == null ? subagente.id() : id;
    }

    private void salvarPosicao(Path arquivo, long posicao) {
        jdbc.sql("""
                INSERT INTO posicoes_leitura (caminho, posicao) VALUES (?, ?)
                ON CONFLICT (caminho) DO UPDATE SET posicao = EXCLUDED.posicao, atualizado_em = now()
                """).params(arquivo.toString(), posicao).update();
    }
}
