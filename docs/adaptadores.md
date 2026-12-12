# Adaptadores

Mirante recebe eventos de ferramentas de IA pelo contrato `EventoNormalizado` (v1). Cada evento informa
`tipo`, `sessao`, `chave` e `ocorridoEm` em ISO 8601. `sessao` é o identificador externo dentro de
uma fonte. Omitir `agente` indica o agente principal. Para ligar um subagente ao seu pai, informe em
`chamadaOrigem` o ID da chamada de ferramenta que o criou. Campos opcionais descrevem o diretório,
branch, modelo, ferramenta, resumo, título, tokens e outros dados específicos da integração.

```json
{
  "eventos": [
    {
      "tipo": "PROMPT",
      "sessao": "sessao-exemplo",
      "chave": "prompt:exemplo-1",
      "ocorridoEm": "2026-12-01T14:00:00Z",
      "diretorio": "/home/ana/projetos/loja",
      "resumo": "Revise os testes da loja"
    }
  ]
}
```

Para criar um adaptador, traduza a entrada com um mapeador puro, preserve os IDs externos e escolha
chaves estáveis para fatos que possam chegar mais de uma vez. Envie lotes de até 1000 eventos para
`POST /api/ingestao/eventos` com o token da fonte em `Authorization: Bearer ...`. Adaptadores internos
chamam `Ingestao.receber(fonteId, eventos)` diretamente. A ingestão limita o tamanho dos resumos e
registra a atividade da fonte. Os eventos da linha do tempo são deduplicados por sessão e chave.
`METADADOS` atualiza título, modelo ou contadores e não entra na linha do tempo. Quem envia
incrementos de tokens deve garantir que cada incremento seja aplicado uma vez.

## Claude Code

Os hooks dão visibilidade imediata a prompts, ferramentas, notificações e ao ciclo de vida da sessão
e dos subagentes. O endpoint `POST /api/adaptadores/claude-code/hooks` exige o token de uma fonte e
responde 202. Como os hooks chegam sem timestamp, o servidor usa a hora do recebimento.

1. Com o leitor local ativo, gere um token para a fonte `claude-code-local` na administração de fontes.
   Use a mesma fonte para o leitor e os hooks, pois a identidade da sessão inclui a fonte.
2. Exporte `MIRANTE_TOKEN` no ambiente do Claude Code ou guarde o token em `~/.config/mirante/token`
   com permissões restritas. Se necessário, configure `MIRANTE_URL` (padrão `http://127.0.0.1:8090`).
3. Mescle `hooks/settings-exemplo.json` à configuração do Claude Code e ajuste o caminho absoluto
   de `hooks/mirante-hook.sh`. O script envia em segundo plano e tem timeout de três segundos.

O leitor local busca transcrições JSONL em `~/.claude/projects` por padrão. A configuração
`mirante.claude-code.transcricoes` define ativação, diretório, intervalo em segundos, idade máxima
para a importação inicial e nome da fonte. O leitor guarda a posição em bytes e espera o fim da
linha antes de avançar. Também lê os arquivos `agent-<id>.meta.json` para vincular e concluir
subagentes quando seus metadados mudam.

Hooks e transcrições compartilham a chave de prompts (primeiros 32 caracteres do SHA-256 do texto
sem espaços nas pontas), os identificadores das chamadas de ferramenta e as chaves de início e
fim dos subagentes. A transcrição também fornece respostas, modelos, tokens e títulos. A combinação
das duas entradas registra esses fatos adicionais na mesma sessão.

## OpenTelemetry

Os endpoints autenticados `POST /api/adaptadores/otel/v1/traces` e `/api/adaptadores/otel/v1/logs`
respondem 501. Na v2, o receptor deve usar `gen_ai.conversation.id` como sessão e
`gen_ai.agent.id` e `gen_ai.agent.name` como identificador e nome do agente. Spans `execute_tool`
com `gen_ai.tool.name` devem gerar eventos de início e fim. Os atributos
`gen_ai.usage.input_tokens` e `gen_ai.usage.output_tokens` devem alimentar os contadores.

## Codex CLI

`LeitorCodex` lê `~/.codex/sessions/AAAA/MM/DD/rollout-*.jsonl` de forma incremental e salva a posição em
`posicoes_leitura`. `MapeadorCodex` traduz:

| Linha do rollout | Evento |
|---|---|
| `session_meta` | `SESSAO_INICIO` (diretório, origem) |
| `item_completed` / `UserMessage` | `PROMPT` (o primeiro vira título) |
| `item_completed` / `AgentMessage` | `MENSAGEM` |
| `item_completed` / `CommandExecution` | `FERRAMENTA_INICIO` + `FERRAMENTA_FIM` (`shell`, código de saída) |
| `token_count` | tokens (incremento) e **limites de uso** (`rate_limits.primary/secondary`) |
| `task_complete` com `usage_limit_exceeded` | `LIMITE_USO`, com `dados.retomarEm` tirado de "try again at 6:05 PM" |
| `task_complete` sem erro | `OCIOSO` |

## Limite de uso e retomada

Qualquer adaptador sinaliza parada por cota com o tipo `LIMITE_USO` e, se souber, `dados.retomarEm` em
ISO 8601. O agente fica **Sem cota**, e só sai desse estado quando volta a trabalhar (prompt ou comando novo).
A sessão fica **Aguardando cota**. O módulo `retomada` agenda a continuação. Para a sua ferramenta ser retomada,
implemente:

- `processos.domain.ReconhecedorDeAgente`: reconhece o processo da ferramenta pela linha de comando e, se
  possível, o id da sessão. Serve para medir CPU/memória, ligar sessões entre ferramentas e não retomar algo
  que ainda está aberto.
- `retomada.domain.ComandoDeRetomada`: executável e argumentos fixos para continuar a sessão.

## Caixinhas do Mapa

Uma caixinha é desenhada sobre a linha que chega num agente. Para criar uma:

1. Implemente `mapa.app.CaixaDoMapa` como `@Component`. `montar(alvo)` devolve os dados ou vazio, se a
   caixinha não se aplica àquele agente.
2. Crie o componente Svelte em `frontend/src/islands/caixas/` e registre-o em `caixas/index.js` com o mesmo
   `tipo()`. Sem registro, os dados aparecem numa caixinha genérica.
