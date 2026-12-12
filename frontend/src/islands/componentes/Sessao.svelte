<script>
  import { onMount } from 'svelte';
  import { aoVivo, buscarDados } from '../lib/aoVivo.js';
  import { atualizarRelogio, relativo } from '../lib/datas.js';
  import { arvoreDeAgentes, iconesEvento } from '../lib/eventos.js';

  let { id } = $props();
  let dados = $state(null);
  let eventos = $state([]);
  let antes = $state(null);
  let selecionado = $state(null);
  let conectado = $state(false);
  let erro = $state(false);
  let erroMais = $state(false);
  let carregandoMais = $state(false);
  let agora = $state(Date.now());
  let arvore = $derived(arvoreDeAgentes(dados?.agentes ?? []));
  let formatador = $derived(new Intl.DateTimeFormat('pt-BR', {
    timeZone: dados?.fuso,
    dateStyle: 'short',
    timeStyle: 'medium',
  }));

  let requisicao;
  let requisicaoMais;
  let atualizacaoPendente = false;
  let paginou = false;
  let base = $derived(`/sessoes/${encodeURIComponent(id)}`);

  atualizarRelogio((instante) => agora = instante);

  function urlDados(cursor) {
    const params = new URLSearchParams();
    if (selecionado) params.set('agente', selecionado);
    if (cursor != null) params.set('antes', cursor);
    return `${base}/dados?${params}`;
  }

  async function atualizar() {
    if (carregandoMais || requisicao) {
      atualizacaoPendente = true;
      return;
    }
    const atual = new AbortController();
    requisicao = atual;
    try {
      const pagina = await buscarDados(urlDados(), atual.signal);
      if (atual.signal.aborted) return;

      const ultimo = pagina.eventos.at(-1)?.id;
      const corte = eventos.findIndex((evento) => evento.id === ultimo);
      if (paginou && corte !== -1 && pagina.antes != null) {
        const vistos = new Set(pagina.eventos.map((evento) => evento.id));
        eventos = [...pagina.eventos, ...eventos.slice(corte + 1).filter((evento) => !vistos.has(evento.id))];
      } else {
        eventos = pagina.eventos;
        antes = pagina.antes;
        paginou = false;
      }
      dados = pagina;
      erro = false;
    } catch {
      if (!atual.signal.aborted) erro = true;
    } finally {
      if (requisicao === atual) {
        requisicao = null;
        aplicarAtualizacaoPendente();
      }
    }
  }

  async function carregarAnteriores() {
    if (antes == null || carregandoMais || requisicao) return;
    const atual = new AbortController();
    requisicaoMais = atual;
    carregandoMais = true;
    erroMais = false;
    try {
      const pagina = await buscarDados(urlDados(antes), atual.signal);
      if (atual.signal.aborted) return;
      const vistos = new Set(eventos.map((evento) => evento.id));
      eventos = [...eventos, ...pagina.eventos.filter((evento) => !vistos.has(evento.id))];
      antes = pagina.antes;
      paginou = true;
    } catch {
      if (!atual.signal.aborted) erroMais = true;
    } finally {
      if (requisicaoMais === atual) {
        requisicaoMais = null;
        carregandoMais = false;
        aplicarAtualizacaoPendente();
      }
    }
  }

  function aplicarAtualizacaoPendente() {
    if (!atualizacaoPendente) return;
    atualizacaoPendente = false;
    atualizar();
  }

  function selecionar(agente) {
    if (agente === selecionado) return;
    requisicao?.abort();
    requisicaoMais?.abort();
    requisicao = null;
    requisicaoMais = null;
    atualizacaoPendente = false;
    carregandoMais = false;
    selecionado = agente;
    eventos = [];
    antes = null;
    paginou = false;
    erro = false;
    erroMais = false;
    atualizar();
  }

  onMount(() => {
    const fechar = aoVivo(`${base}/stream`, atualizar, (aberta) => conectado = aberta);
    atualizar();
    return () => {
      fechar();
      atualizacaoPendente = false;
      requisicao?.abort();
      requisicaoMais?.abort();
    };
  });
</script>

{#snippet ramo(agentes)}
  <ul class="list-unstyled arvore-agentes">
    {#each agentes as agente (agente.id)}
      <li class="mb-2">
        <button type="button" class="btn btn-sm text-start w-100 text-break"
                class:btn-outline-secondary={selecionado !== agente.id}
                class:btn-outline-primary={selecionado === agente.id}
                aria-pressed={selecionado === agente.id} onclick={() => selecionar(agente.id)}>
          <strong>{agente.nome || (agente.tipo === 'PRINCIPAL' ? 'Agente principal' : 'Subagente')}</strong>
          <span class="status status-{agente.status}">{agente.rotuloStatus}</span>
          {#if agente.atividade}<span class="d-block">{agente.atividade}</span>{/if}
          {#if agente.tarefa}<span class="d-block small text-muted">{agente.tarefa}</span>{/if}
        </button>
        {#if agente.filhos.length}{@render ramo(agente.filhos)}{/if}
      </li>
    {/each}
  </ul>
{/snippet}

<p class="small text-muted" aria-live="polite">
  {conectado ? 'Ao vivo' : 'Reconectando…'}
  {#if dados}
    · <span class="status status-{dados.sessao.status}">{dados.sessao.rotuloStatus}</span>
    · <time datetime={dados.sessao.ultimaAtividadeEm}>{relativo(dados.sessao.ultimaAtividadeEm, agora)}</time>
  {/if}
</p>

{#if erro}
  <div class="alert alert-warning" role="status">
    Não foi possível atualizar a atividade.
    <button type="button" class="btn btn-sm btn-outline-secondary" onclick={atualizar}>Tentar novamente</button>
  </div>
{/if}

{#if dados}
  <div class="row g-3">
    <aside class="col-lg-4 col-xl-3" aria-labelledby="sessao-agentes">
      <div class="card card-body">
        <h2 id="sessao-agentes" class="h5">Agentes</h2>
        <button type="button" class="btn btn-sm btn-outline-primary mb-3"
                aria-pressed={selecionado === null} onclick={() => selecionar(null)}>Todos os agentes</button>
        {#if arvore.length}{@render ramo(arvore)}{:else}<p class="text-muted mb-0">Nenhum agente registrado.</p>{/if}
      </div>
    </aside>
    <section class="col-lg-8 col-xl-9" aria-labelledby="sessao-eventos">
      <div class="card card-body">
        <h2 id="sessao-eventos" class="h5">Linha do tempo</h2>
        <ol class="list-unstyled mb-0 linha-do-tempo">
          {#each eventos as evento (evento.id)}
            {@const icone = iconesEvento[evento.tipo] ?? 'circle'}
            <li class="d-flex gap-3 py-3 border-bottom">
              <span class="text-primary" aria-hidden="true"><i class="fa-solid fa-{icone}"></i></span>
              <div class="text-break">
                <div class="d-flex flex-wrap align-items-baseline gap-2">
                  <strong>{evento.rotulo}</strong>
                  <time datetime={evento.ocorridoEm} class="small text-muted">
                    {formatador.format(new Date(evento.ocorridoEm))}
                  </time>
                  <span class="small text-muted">{relativo(evento.ocorridoEm, agora)}</span>
                </div>
                {#if evento.ferramenta}<div class="mono">{evento.ferramenta}</div>{/if}
                {#if evento.resumo}<div class="evento-resumo">{evento.resumo}</div>{/if}
              </div>
            </li>
          {:else}
            <li class="text-muted">{erro ? 'Eventos indisponíveis.' : 'Nenhum evento para o filtro selecionado.'}</li>
          {/each}
        </ol>
        {#if antes != null}
          <div class="mt-3">
            <button type="button" class="btn btn-sm btn-outline-primary" disabled={carregandoMais}
                    onclick={carregarAnteriores}>
              {carregandoMais ? 'Carregando…' : 'Carregar eventos anteriores'}
            </button>
            {#if erroMais}<p class="text-danger small mb-0" role="status">Não foi possível carregar os eventos anteriores.</p>{/if}
          </div>
        {/if}
      </div>
    </section>
  </div>
{:else if !erro}
  <p>Carregando atividade…</p>
{/if}
