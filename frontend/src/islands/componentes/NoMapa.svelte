<script>
  import NoMapa from './NoMapa.svelte';
  import Caixas from './Caixas.svelte';
  import { nomesFerramenta, rotulosStatus } from '../lib/status.js';
  import { relativo } from '../lib/datas.js';

  let { no, filhosDe, agora, aoMudar } = $props();
  let filhos = $derived(filhosDe(no.id));

  function idCurto(id) {
    if (!id) return '';
    return id.length > 12 ? id.slice(0, 8) : id;
  }
</script>

<div class="mapa-ramo">
  {#if no.tipo === 'MAQUINA'}
    <div class="mapa-no no-MAQUINA" data-no={no.id}><span aria-hidden="true"><i class="fa-solid fa-gauge"></i></span> {no.titulo}</div>
  {:else}
    <article class="mapa-no st-{no.status}" data-no={no.id} aria-label={no.titulo}>
      <div class="mapa-no-cabeca">
        <span class="text-truncate fw-semibold">
          <span aria-hidden="true"><i class="fa-solid {no.tipo === 'PRINCIPAL' ? 'fa-user' : 'fa-robot'}"></i></span>
          {#if no.tipo === 'PRINCIPAL'}<a href="/sessoes/{no.sessao}">{no.titulo}</a>{:else}{no.titulo}{/if}
        </span>
        <span class="status status-{no.status}">{rotulosStatus[no.status] ?? no.status}</span>
      </div>
      <div class="mapa-no-corpo">
        <div class="d-flex justify-content-between">
          <span class="mapa-no-id" title={no.idExterno}>#{idCurto(no.idExterno)}</span>
          <span class="text-muted">{nomesFerramenta[no.ferramenta] ?? ''}</span>
        </div>
        {#if no.subtitulo && no.tipo !== 'PRINCIPAL'}<div class="text-muted text-truncate" title={no.subtitulo}>{no.subtitulo}</div>{/if}
        <div class="mapa-no-atividade" title={no.atividade}>{no.atividade ?? '—'}</div>
        <div class="d-flex justify-content-between text-muted small">
          <span>{no.modelo ?? ''}</span>
          <span>{no.ultimaAtividade ? relativo(no.ultimaAtividade, agora) : ''}</span>
        </div>
      </div>
    </article>
  {/if}
  {#if filhos.length}
    <div class="mapa-filhos">
      {#each filhos as f (f.no.id)}
        <div class="mapa-filho">
          <Caixas caixas={f.caixas} {agora} {aoMudar} />
          <NoMapa no={f.no} {filhosDe} {agora} {aoMudar} />
        </div>
      {/each}
    </div>
  {/if}
</div>
