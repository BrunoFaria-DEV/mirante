# Roadmap do Mirante

## Feito em 12/12/2026 (v2)
- Mapa de agentes em diagrama (cartões ligados por linhas, com caixinhas nas ligações).
- Adaptador do Codex CLI, cotas de uso ("Limite de 5 horas", "Semanal") no estilo da tela de limites do plano.
- Monitor de processos (CPU/memória por agente) e caixinha de scripts.
- Sentinela de retomada: ao parar por limite de uso, espera a cota voltar e retoma a sessão sozinho (ligado por padrão).

## Próxima vez que mexer: o Mirante como "mini pipeline" consultada pelos próprios agentes
Intenção registrada pelo Bruno em 12/12/2026:
- Um módulo para **cadastrar agentes** (ou reconhecê-los pelo que já é lido) e dar a eles acesso à própria aplicação.
- Os agentes **consultam o Mirante** de forma organizada e padronizada, em vez de manter tudo no contexto ou depender
  de avisos manuais: como estão os limites de uso, o estado das outras sessões/subagentes, retomadas agendadas etc.
- Uma **skill** (Claude Code e equivalentes) que acessa a API do Mirante e vira um ciclo: o agente consulta, decide,
  continua. Isso economiza contexto e evita o usuário ter que avisar o agente toda hora.
- Base técnica já existente: API com token por fonte (`/api/**`); falta a API de **leitura** para agentes
  (ex.: `GET /api/agentes/limites`, `GET /api/sessoes/ativas`, `GET /api/retomadas`), escopos de token
  (ingestão × consulta) e a skill/documentação de uso.

## Depois
- Receptor OpenTelemetry (`gen_ai.*`).
- Outros adaptadores (outras CLIs de agentes).
- Alertas (agente aguardando há X min, cota acima de N%).
- Suporte a Mac/Windows no monitor de processos (biblioteca OSHI).
