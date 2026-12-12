<script>
  import { csrf, faltaPara, horaCurta } from '../lib/status.js';

  let { dados, agora, aoMudar } = $props();
  let enviando = $state(false);
  let erro = $state('');

  const rotulos = {
    AGUARDANDO: 'Aguardando a cota voltar',
    EXECUTANDO: 'Retomando…',
    CONCLUIDA: 'Retomada concluída',
    FALHOU: 'Retomada falhou',
    CANCELADA: 'Retomada cancelada',
  };

  async function enviar(acao, corpo = {}) {
    enviando = true;
    erro = '';
    try {
      const resposta = await fetch(`/sessoes/${dados.sessao}/retomada/${acao}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded', ...csrf() },
        body: new URLSearchParams(corpo),
      });
      if (!resposta.ok) throw new Error();
      aoMudar?.();
    } catch {
      erro = 'Não foi possível salvar.';
    } finally {
      enviando = false;
    }
  }
</script>

<div class="d-flex justify-content-between align-items-center gap-2">
  <span>{dados.ativa ? 'Ligada' : 'Desligada'}{#if dados.simulacao} <span class="badge text-bg-secondary">simulação</span>{/if}</span>
  {#if dados.podeGerenciar}
    <button type="button" class="btn btn-outline-light" disabled={enviando}
            onclick={() => enviar('ativa', { ativa: String(!dados.ativa) })}>
      {dados.ativa ? 'Desligar' : 'Ligar'}
    </button>
  {/if}
</div>
{#if dados.status}
  <div class="mt-1">
    <strong>{rotulos[dados.status] ?? dados.status}</strong>
    {#if dados.status === 'AGUARDANDO'}
      <div class="text-secondary">às {horaCurta(dados.retomarEm)} ({faltaPara(dados.retomarEm, agora)}) ·
        tentativa {dados.tentativa}/{dados.maxTentativas}</div>
    {:else if dados.concluidaEm}
      <div class="text-secondary">{horaCurta(dados.concluidaEm)}{dados.codigoSaida != null ? ` · código ${dados.codigoSaida}` : ''}</div>
    {/if}
    {#if dados.saida}<div class="mono text-secondary text-truncate" title={dados.saida}>{dados.saida}</div>{/if}
  </div>
  {#if dados.podeGerenciar && dados.status === 'AGUARDANDO'}
    <div class="d-flex gap-1 mt-1">
      <button type="button" class="btn btn-light" disabled={enviando} onclick={() => enviar('agora')}>Retomar agora</button>
      <button type="button" class="btn btn-outline-light" disabled={enviando} onclick={() => enviar('cancelar')}>Cancelar</button>
    </div>
  {/if}
{:else}
  <div class="text-secondary mt-1">Sem parada por cota. Se a cota acabar, retoma quando ela voltar.</div>
{/if}
{#if erro}<div class="falha mt-1" role="alert">{erro}</div>{/if}
