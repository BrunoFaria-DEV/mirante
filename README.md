# Mirante

Painel para acompanhar várias frentes de trabalho com IA ao mesmo tempo: sessões abertas, agentes e
subagentes de cada uma, o que cada um está fazendo agora, status e histórico.

É **agnóstico de modelo e de fornecedor**. Cada ferramenta entra por um adaptador que traduz o que ela emite
para um evento normalizado. Na v1 vêm um adaptador para o Claude Code (hooks e transcrições) e um endpoint
JSON genérico. O receptor OpenTelemetry está previsto para a v2.

Open source, sob a marca **Bruno Faria**.

## Stack

Java 25 · Spring Boot 4.2 (Web MVC, Data JPA, Security, Validation) · Thymeleaf · Vite + Bootstrap + Font Awesome
· Svelte 5 só como ilhas (painel e detalhe da sessão) · PostgreSQL 18 + Flyway · Testcontainers.
O projeto segue o guia de padrões do autor. Há uma exceção, a **instalação única**: cada pessoa hospeda o seu
Mirante, e por isso não existe `conta_id`.

## Como rodar (dev)

```bash
cd frontend && npm install && npm run build && cd ..
JAVA_HOME=~/.jdks/jdk-25.0.5.1+2 mvn spring-boot:run      # sobe o Docker (Postgres/pgAdmin) sozinho
```

Abra <http://localhost:8090>. No primeiro acesso, a tela pede para criar o administrador.

| Serviço | Endereço |
|---|---|
| Aplicação | http://localhost:8090 (por padrão escuta só em 127.0.0.1) |
| PostgreSQL | localhost:5438 (mirante/mirante) |
| pgAdmin | http://localhost:8088 |

Para recompilar o frontend a cada alteração: `cd frontend && npm run dev`.

## Variáveis de ambiente

| Variável | Padrão | Para quê |
|---|---|---|
| `MIRANTE_PORTA` | 8090 | Porta HTTP |
| `MIRANTE_ENDERECO` | 127.0.0.1 | Interface de rede (use `0.0.0.0` para expor; ponha um proxy com TLS na frente) |
| `MIRANTE_FUSO` | America/Sao_Paulo | Fuso para exibir datas |
| `MIRANTE_CC_TRANSCRICOES` | true | Liga o leitor de transcrições do Claude Code |
| `MIRANTE_CC_DIRETORIO` | ~/.claude/projects | Onde estão as transcrições |
| `MIRANTE_DB_URL` / `_USUARIO` / `_SENHA` | — | Banco no perfil `prod` |

As outras opções ficam em `src/main/resources/application.yaml` (`mirante.*`): tempo até a sessão ficar inativa,
dias de retenção dos eventos e tamanho máximo dos resumos.

## Ligando o Claude Code

1. Em **Administração → Fontes**, abra a fonte `claude-code-local`, que é criada automaticamente pelo leitor
   de transcrições, e clique em **Gerar token**.
2. Siga as instruções da tela: salve o token em `~/.config/mirante/token`, copie `hooks/mirante-hook.sh` e
   acrescente os hooks ao `~/.claude/settings.json`. O exemplo completo está em `hooks/settings-exemplo.json`.

Os **hooks** dão o tempo real: prompt enviado, ferramenta em uso, aguardando você e fim da sessão. As
**transcrições** em `~/.claude/projects` completam o resto: título, modelo, tokens, mensagens e a árvore de
subagentes. Também importam as sessões dos últimos 7 dias. Os dois caminhos contam os mesmos fatos com a mesma
chave, e o banco descarta o que vier repetido. Se o painel estiver fora do ar, o hook não trava o Claude Code
e a transcrição preenche a lacuna depois.

Privacidade: o Mirante guarda só **resumos truncados**. São 500 caracteres de prompts, comandos e mensagens,
sem a saída completa das ferramentas. Os eventos são apagados depois de 90 dias.

## Outras ferramentas

- **JSON genérico**: `POST /api/ingestao/eventos` com `Authorization: Bearer <token da fonte>` e
  `{"eventos": [ ... ]}` no formato `EventoNormalizado`. Veja `docs/adaptadores.md`.
- **OpenTelemetry** (v2): `POST /api/adaptadores/otel/v1/traces`. Por enquanto responde 501.

## Módulos (`br.com.mirante`)

| Módulo | Conteúdo |
|---|---|
| `shared` | Segurança (login, token de API, CSP), erros + ProblemDetails, auditoria, tempo real (SSE), utilitários de tela |
| `acesso` | Usuários, perfis e permissões granulares, primeiro acesso |
| `ingestao` | Contrato `EventoNormalizado`, fontes e tokens, endpoint genérico |
| `adaptadores` | `claudecode` (hooks + transcrições), `otel` (esqueleto) |
| `monitoramento` | Frentes, sessões, agentes, eventos, máquina de status, painel, histórico |

## Rotas

| Rota | Tela | Permissão |
|---|---|---|
| `/painel` | Visão geral ao vivo por frente | `SESSAO_VER` |
| `/sessoes`, `/sessoes/{id}` | Lista com filtros; detalhe com árvore de agentes e linha do tempo ao vivo | `SESSAO_VER` |
| `/historico` | Busca de eventos | `SESSAO_VER` |
| `/admin/frentes` | Frentes de trabalho (agrupam sessões pelo diretório) | `FRENTE_*` |
| `/admin/fontes` | Fontes e tokens de API | `FONTE_*` |
| `/admin/usuarios`, `/admin/perfis` | Usuários, perfis e permissões | `USUARIO_*`, `PERFIL_*` |
| `/admin/auditoria` | Quem alterou o quê | `AUDITORIA_VER` |
| `/api/**` | Ingestão (token da fonte) | — |

## Testes

```bash
mvn verify        # unidade + integração (Testcontainers; precisa de Docker) + checagem de formatação
mvn spotless:apply
```

## Licença

MIT. Veja `LICENSE`.
