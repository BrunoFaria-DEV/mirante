package br.com.mirante.acesso.domain;

/** Permissões granulares no formato ENTIDADE_ACAO, agrupadas em perfis editáveis no admin. */
public enum Permissao {
    SESSAO_VER("Sessões", "Ver painel, sessões e histórico"),
    SESSAO_ARQUIVAR("Sessões", "Arquivar e reabrir sessões"),
    PROCESSO_VER("Sessões", "Ver CPU e memória dos agentes"),
    RETOMADA_GERENCIAR("Sessões", "Ligar, desligar e disparar a retomada automática"),
    FRENTE_VER("Frentes", "Ver"),
    FRENTE_CRIAR("Frentes", "Criar"),
    FRENTE_EDITAR("Frentes", "Editar"),
    FRENTE_EXCLUIR("Frentes", "Excluir"),
    FONTE_VER("Fontes", "Ver"),
    FONTE_CRIAR("Fontes", "Criar"),
    FONTE_EDITAR("Fontes", "Editar e gerar token"),
    FONTE_EXCLUIR("Fontes", "Excluir"),
    USUARIO_VER("Usuários", "Ver"),
    USUARIO_CRIAR("Usuários", "Criar"),
    USUARIO_EDITAR("Usuários", "Editar"),
    USUARIO_EXCLUIR("Usuários", "Excluir"),
    PERFIL_VER("Perfis", "Ver"),
    PERFIL_CRIAR("Perfis", "Criar"),
    PERFIL_EDITAR("Perfis", "Editar"),
    PERFIL_EXCLUIR("Perfis", "Excluir"),
    AUDITORIA_VER("Auditoria", "Ver");

    private final String grupo;
    private final String descricao;

    Permissao(String grupo, String descricao) {
        this.grupo = grupo;
        this.descricao = descricao;
    }

    public String getGrupo() {
        return grupo;
    }

    public String getDescricao() {
        return descricao;
    }
}
