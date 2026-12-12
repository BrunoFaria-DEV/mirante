-- Instalação única (exceção do guia, seção 4): sem conta_id; todas as tabelas são globais.

CREATE TABLE perfis (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id   UUID         NOT NULL UNIQUE DEFAULT uuidv7(),
    nome        VARCHAR(60)  NOT NULL UNIQUE,
    descricao   VARCHAR(255),
    sistema     BOOLEAN      NOT NULL DEFAULT FALSE,   -- perfil criado pela aplicação; não pode ser excluído
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE perfis_permissoes (
    perfil_id   BIGINT      NOT NULL REFERENCES perfis (id) ON DELETE CASCADE,
    permissao   VARCHAR(60) NOT NULL,
    PRIMARY KEY (perfil_id, permissao)
);

CREATE TABLE usuarios (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id       UUID         NOT NULL UNIQUE DEFAULT uuidv7(),
    nome            VARCHAR(120) NOT NULL,
    email           VARCHAR(160) NOT NULL,
    senha_hash      VARCHAR(255) NOT NULL,
    ativo           BOOLEAN      NOT NULL DEFAULT TRUE,
    perfil_id       BIGINT       NOT NULL REFERENCES perfis (id),
    ultimo_acesso_em TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX usuarios_email_uk ON usuarios (lower(email));

CREATE TABLE auditoria (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id   BIGINT       REFERENCES usuarios (id) ON DELETE SET NULL,
    entidade     VARCHAR(60)  NOT NULL,
    entidade_id  BIGINT       NOT NULL,
    acao         VARCHAR(20)  NOT NULL CHECK (acao IN ('CRIACAO', 'ALTERACAO', 'EXCLUSAO')),
    alteracoes   JSONB        NOT NULL DEFAULT '{}'::jsonb,
    ip           VARCHAR(45),
    criado_em    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX auditoria_entidade_idx ON auditoria (entidade, entidade_id);
CREATE INDEX auditoria_criado_em_idx ON auditoria (criado_em DESC);

-- Perfis padrão
INSERT INTO perfis (nome, descricao, sistema) VALUES
    ('Administrador', 'Acesso total', TRUE),
    ('Observador', 'Só acompanha sessões e histórico', TRUE)
ON CONFLICT (nome) DO NOTHING;

INSERT INTO perfis_permissoes (perfil_id, permissao)
SELECT p.id, x.permissao
FROM perfis p
CROSS JOIN (VALUES
    ('SESSAO_VER'), ('SESSAO_ARQUIVAR'),
    ('FRENTE_VER'), ('FRENTE_CRIAR'), ('FRENTE_EDITAR'), ('FRENTE_EXCLUIR'),
    ('FONTE_VER'), ('FONTE_CRIAR'), ('FONTE_EDITAR'), ('FONTE_EXCLUIR'),
    ('USUARIO_VER'), ('USUARIO_CRIAR'), ('USUARIO_EDITAR'), ('USUARIO_EXCLUIR'),
    ('PERFIL_VER'), ('PERFIL_CRIAR'), ('PERFIL_EDITAR'), ('PERFIL_EXCLUIR'),
    ('AUDITORIA_VER')
) AS x (permissao)
WHERE p.nome = 'Administrador'
ON CONFLICT DO NOTHING;

INSERT INTO perfis_permissoes (perfil_id, permissao)
SELECT p.id, 'SESSAO_VER' FROM perfis p WHERE p.nome = 'Observador'
ON CONFLICT DO NOTHING;
