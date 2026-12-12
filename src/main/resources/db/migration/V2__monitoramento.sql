-- Fontes: cada ferramenta/máquina que envia eventos. A API autentica pelo token (guardado como hash).
CREATE TABLE fontes (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id    UUID         NOT NULL UNIQUE DEFAULT uuidv7(),
    nome         VARCHAR(60)  NOT NULL UNIQUE,
    tipo         VARCHAR(20)  NOT NULL CHECK (tipo IN ('CLAUDE_CODE', 'OTEL', 'GENERICO')),
    descricao    VARCHAR(255),
    token_hash   VARCHAR(64)  UNIQUE,          -- SHA-256 em hex; nulo = fonte local sem API (ex.: leitor de transcrições)
    ativa        BOOLEAN      NOT NULL DEFAULT TRUE,
    ultimo_evento_em TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Frentes de trabalho: agrupam sessões. Uma sessão entra na frente cujo padrão casa com o diretório dela.
CREATE TABLE frentes (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id        UUID         NOT NULL UNIQUE DEFAULT uuidv7(),
    nome             VARCHAR(80)  NOT NULL UNIQUE,
    descricao        VARCHAR(255),
    cor              VARCHAR(7)   NOT NULL DEFAULT '#2f6f4f' CHECK (cor ~ '^#[0-9a-fA-F]{6}$'),
    padrao_diretorio VARCHAR(500),             -- prefixo do diretório; ex.: /home/ana/projetos/loja
    ordem            INTEGER      NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE sessoes (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id           UUID         NOT NULL UNIQUE DEFAULT uuidv7(),
    fonte_id            BIGINT       NOT NULL REFERENCES fontes (id),
    frente_id           BIGINT       REFERENCES frentes (id) ON DELETE SET NULL,
    id_externo          VARCHAR(120) NOT NULL,
    titulo              VARCHAR(200),
    diretorio           VARCHAR(500),
    branch              VARCHAR(200),
    modelo              VARCHAR(80),
    status              VARCHAR(20)  NOT NULL DEFAULT 'ATIVA'
                        CHECK (status IN ('ATIVA', 'AGUARDANDO', 'OCIOSA', 'INATIVA', 'ENCERRADA')),
    arquivada           BOOLEAN      NOT NULL DEFAULT FALSE,
    iniciada_em         TIMESTAMPTZ  NOT NULL,
    ultima_atividade_em TIMESTAMPTZ  NOT NULL,
    encerrada_em        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT sessoes_fonte_externo_uk UNIQUE (fonte_id, id_externo)
);
CREATE INDEX sessoes_atividade_idx ON sessoes (ultima_atividade_em DESC);
CREATE INDEX sessoes_frente_idx ON sessoes (frente_id);

CREATE TABLE agentes (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id           UUID         NOT NULL UNIQUE DEFAULT uuidv7(),
    sessao_id           BIGINT       NOT NULL REFERENCES sessoes (id) ON DELETE CASCADE,
    agente_pai_id       BIGINT       REFERENCES agentes (id) ON DELETE SET NULL,
    id_externo          VARCHAR(120) NOT NULL,          -- 'principal' para o agente da sessão
    tipo                VARCHAR(20)  NOT NULL CHECK (tipo IN ('PRINCIPAL', 'SUBAGENTE')),
    nome                VARCHAR(120),
    tarefa              VARCHAR(500),
    modelo              VARCHAR(80),
    status              VARCHAR(20)  NOT NULL DEFAULT 'PENSANDO'
                        CHECK (status IN ('PENSANDO', 'EXECUTANDO', 'AGUARDANDO', 'OCIOSO', 'CONCLUIDO', 'ERRO')),
    atividade_atual     VARCHAR(500),
    tokens_entrada      BIGINT       NOT NULL DEFAULT 0,
    tokens_saida        BIGINT       NOT NULL DEFAULT 0,
    iniciado_em         TIMESTAMPTZ  NOT NULL,
    ultima_atividade_em TIMESTAMPTZ  NOT NULL,
    encerrado_em        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT agentes_sessao_externo_uk UNIQUE (sessao_id, id_externo)
);

CREATE TABLE eventos (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sessao_id    BIGINT       NOT NULL REFERENCES sessoes (id) ON DELETE CASCADE,
    agente_id    BIGINT       NOT NULL REFERENCES agentes (id) ON DELETE CASCADE,
    tipo         VARCHAR(30)  NOT NULL CHECK (tipo IN ('SESSAO_INICIO', 'SESSAO_FIM', 'PROMPT', 'FERRAMENTA_INICIO',
                              'FERRAMENTA_FIM', 'MENSAGEM', 'AGUARDANDO', 'OCIOSO', 'SUBAGENTE_INICIO',
                              'SUBAGENTE_FIM', 'ERRO')),
    ferramenta   VARCHAR(120),
    resumo       VARCHAR(1000),
    dados        JSONB        NOT NULL DEFAULT '{}'::jsonb,
    ocorrido_em  TIMESTAMPTZ  NOT NULL,
    chave_dedup  VARCHAR(200) NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT eventos_dedup_uk UNIQUE (sessao_id, chave_dedup)
);
CREATE INDEX eventos_sessao_tempo_idx ON eventos (sessao_id, ocorrido_em DESC);
CREATE INDEX eventos_agente_tempo_idx ON eventos (agente_id, ocorrido_em DESC);
CREATE INDEX eventos_tempo_idx ON eventos (ocorrido_em DESC);

-- Até onde o leitor de transcrições já leu cada arquivo.
CREATE TABLE posicoes_leitura (
    caminho        VARCHAR(1000) PRIMARY KEY,
    posicao        BIGINT       NOT NULL,
    atualizado_em  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
