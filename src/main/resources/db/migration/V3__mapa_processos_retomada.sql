-- Mapa de agentes, cotas de uso, processos e retomada automática.

-- Nova ferramenta: Codex CLI
ALTER TABLE fontes DROP CONSTRAINT fontes_tipo_check;
ALTER TABLE fontes ADD CONSTRAINT fontes_tipo_check CHECK (tipo IN ('CLAUDE_CODE', 'CODEX', 'OTEL', 'GENERICO'));

-- Parada por limite de uso (cota)
ALTER TABLE eventos DROP CONSTRAINT eventos_tipo_check;
ALTER TABLE eventos ADD CONSTRAINT eventos_tipo_check CHECK (tipo IN ('SESSAO_INICIO', 'SESSAO_FIM', 'PROMPT',
    'FERRAMENTA_INICIO', 'FERRAMENTA_FIM', 'MENSAGEM', 'AGUARDANDO', 'OCIOSO', 'SUBAGENTE_INICIO', 'SUBAGENTE_FIM',
    'ERRO', 'LIMITE_USO'));

ALTER TABLE agentes DROP CONSTRAINT agentes_status_check;
ALTER TABLE agentes ADD CONSTRAINT agentes_status_check CHECK (status IN ('PENSANDO', 'EXECUTANDO', 'AGUARDANDO',
    'OCIOSO', 'SEM_COTA', 'CONCLUIDO', 'ERRO'));

ALTER TABLE sessoes DROP CONSTRAINT sessoes_status_check;
ALTER TABLE sessoes ADD CONSTRAINT sessoes_status_check CHECK (status IN ('ATIVA', 'AGUARDANDO', 'AGUARDANDO_COTA',
    'OCIOSA', 'INATIVA', 'ENCERRADA'));

-- Ligação entre ferramentas (ex.: sessão do Codex disparada por um agente do Claude Code) e retomada por sessão
ALTER TABLE sessoes
    ADD COLUMN sessao_pai_id  BIGINT REFERENCES sessoes (id) ON DELETE SET NULL,
    ADD COLUMN agente_pai_id  BIGINT REFERENCES agentes (id) ON DELETE SET NULL,
    ADD COLUMN retomada_ativa BOOLEAN NOT NULL DEFAULT TRUE;
CREATE INDEX sessoes_pai_idx ON sessoes (sessao_pai_id);

-- Limites de uso por fonte (ex.: "5 horas" e "Semanal"), como a ferramenta informa
CREATE TABLE cotas (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fonte_id          BIGINT       NOT NULL REFERENCES fontes (id) ON DELETE CASCADE,
    limite            VARCHAR(60)  NOT NULL,          -- id estável do limite (ex.: codex:primary)
    rotulo            VARCHAR(80)  NOT NULL,          -- texto exibido (ex.: Limite de 5 horas)
    janela_minutos    INTEGER,
    percentual_usado  NUMERIC(5,2) NOT NULL CHECK (percentual_usado BETWEEN 0 AND 100),
    reseta_em         TIMESTAMPTZ,
    atualizado_em     TIMESTAMPTZ  NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT cotas_fonte_limite_uk UNIQUE (fonte_id, limite)
);

-- Retomadas automáticas depois que a cota volta
CREATE TABLE retomadas (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id      UUID          NOT NULL UNIQUE DEFAULT uuidv7(),
    sessao_id      BIGINT        NOT NULL REFERENCES sessoes (id) ON DELETE CASCADE,
    status         VARCHAR(20)   NOT NULL CHECK (status IN ('AGUARDANDO', 'EXECUTANDO', 'CONCLUIDA', 'FALHOU', 'CANCELADA')),
    motivo         VARCHAR(500),
    retomar_em     TIMESTAMPTZ   NOT NULL,
    tentativa      INTEGER       NOT NULL DEFAULT 1,
    comando        VARCHAR(1000),
    saida          VARCHAR(4000),
    codigo_saida   INTEGER,
    pid            BIGINT,
    iniciada_em    TIMESTAMPTZ,
    concluida_em   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX retomadas_status_idx ON retomadas (status, retomar_em);
CREATE INDEX retomadas_sessao_idx ON retomadas (sessao_id, created_at DESC);

-- Amostras de CPU/memória dos processos dos agentes (retenção curta)
CREATE TABLE processos_amostras (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sessao_id    BIGINT        NOT NULL REFERENCES sessoes (id) ON DELETE CASCADE,
    pid          BIGINT        NOT NULL,
    cpu          NUMERIC(7,2)  NOT NULL,     -- % de um núcleo (pode passar de 100 com vários núcleos)
    memoria_kb   BIGINT        NOT NULL,
    processos    INTEGER       NOT NULL,     -- processo principal + descendentes
    coletado_em  TIMESTAMPTZ   NOT NULL
);
CREATE INDEX processos_amostras_sessao_idx ON processos_amostras (sessao_id, coletado_em DESC);

-- Execuções de comandos locais (retomada) vão para a auditoria
ALTER TABLE auditoria DROP CONSTRAINT auditoria_acao_check;
ALTER TABLE auditoria ADD CONSTRAINT auditoria_acao_check CHECK (acao IN ('CRIACAO', 'ALTERACAO', 'EXCLUSAO', 'EXECUCAO'));

-- Novas permissões: retomada (Administrador) e processos (Administrador e Observador)
INSERT INTO perfis_permissoes (perfil_id, permissao)
SELECT p.id, x.permissao FROM perfis p CROSS JOIN (VALUES ('RETOMADA_GERENCIAR'), ('PROCESSO_VER')) AS x(permissao)
WHERE p.nome = 'Administrador'
ON CONFLICT DO NOTHING;
INSERT INTO perfis_permissoes (perfil_id, permissao)
SELECT p.id, 'PROCESSO_VER' FROM perfis p WHERE p.nome = 'Observador'
ON CONFLICT DO NOTHING;
