<script>
  import { onMount } from 'svelte';
  import { aoVivo, buscarDados } from '../lib/aoVivo.js';
  import { atualizarRelogio, relativo } from '../lib/datas.js';

  let dados = $state(null);
  let conectado = $state(false);
  let erro = $state(false);
  let agora = $state(Date.now());
  let requisicao;
  let atualizacaoPendente = false;

  atualizarRelogio((instante) => agora = instante);

  async function atualizar() {
    if (requisicao) {
      atualizacaoPendente = true;
      return;
    }
    const atual = new AbortController();
    requisicao = atual;
    try {
      const novosDados = await buscarDados('/painel/dados', atual.signal);
      if (!atual.signal.aborted) {
        dados = novosDados;
        erro = false;
      }
    } catch {
      if (!atual.signal.aborted) erro = true;
    } finally {
      requisicao = null;
      if (atualizacaoPendente) {
        atualizacaoPendente = false;
        atualizar();
      }
    }
  }

  function aplicarCor(el, cor) {
    function atualizarCor(valor) {
      if (valor) el.style.setProperty('--cor-frente', valor);
      else el.style.removeProperty('--cor-frente');
    }
    atualizarCor(cor);
    return { update: atualizarCor };
  }

  onMount(() => {
    const fechar = aoVivo('/painel/stream', atualizar, (aberta) => conectado = aberta);
    atualizar();
    return () => {
      fechar();
      atualizacaoPendente = false;
      requisicao?.abort();
    };
  });
</script>

<p class="small text-muted" aria-live="polite">{conectado ? 'Ao vivo' : 'Reconectando…'}</p>

{#if erro}
  <div class="alert alert-warning" role="status">
    Não foi possível atualizar o painel.
    <button type="button" class="btn btn-sm btn-outline-secondary" onclick={atualizar}>Tentar novamente</button>
  </div>
{/if}

{#if dados}
  <dl class="row row-cols-2 row-cols-md-3 row-cols-xl-5 g-2 mb-4">
    {#each dados.contadores as contador (contador.status)}
      <div class="col">
        <div class="card card-body h-100">
          <dt><span class="status status-{contador.status}">{contador.rotulo}</span></dt>
          <dd class="h3 mt-2 mb-0">{contador.total}</dd>
        </div>
      </div>
    {/each}
  </dl>

  {#if dados.aguardando.length}
    <section class="alert alert-warning mb-4" aria-labelledby="painel-aguardando">
      <h2 id="painel-aguardando" class="h5">Aguardando você</h2>
      <ul class="mb-0">
        {#each dados.aguardando as sessao (sessao.publicId)}
          <li class="text-break">
            <a class="alert-link" href="/sessoes/{sessao.publicId}">{sessao.nome}</a>
            <time class="small" datetime={sessao.ultimaAtividadeEm}>{relativo(sessao.ultimaAtividadeEm, agora)}</time>
          </li>
        {/each}
      </ul>
    </section>
  {/if}

  {#each dados.frentes as frente (frente.publicId)}
    <section class="mb-4" use:aplicarCor={frente.cor}>
      <h2 class="h5"><span class="frente-ponto" aria-hidden="true"></span> {frente.nome}</h2>
      <div class="row row-cols-1 row-cols-lg-2 row-cols-xxl-3 g-3">
        {#each frente.sessoes as sessao (sessao.publicId)}
          <div class="col">
            <article class="card card-body frente-cor h-100">
              <div class="d-flex flex-wrap align-items-start gap-2 justify-content-between mb-2">
                <h3 class="h6 text-break mb-0"><a href="/sessoes/{sessao.publicId}">{sessao.nome}</a></h3>
                <span class="status status-{sessao.status}">{sessao.rotuloStatus}</span>
              </div>
              {#if sessao.diretorio}<div class="mono text-break">{sessao.diretorio}</div>{/if}
              {#if sessao.branch}<div class="mono text-break">Branch {sessao.branch}</div>{/if}
              <p class="small text-muted mb-0">
                {#if sessao.fonte}{sessao.fonte} · {/if}
                <time datetime={sessao.ultimaAtividadeEm}>{relativo(sessao.ultimaAtividadeEm, agora)}</time>
              </p>
              {#if sessao.agentes.length}
                <ul class="list-unstyled border-top pt-2 mt-2 mb-0 small">
                  {#each sessao.agentes as agente (agente.publicId)}
                    <li class="mb-1 text-break">
                      <span class="status status-{agente.status}">{agente.rotuloStatus}</span>
                      <strong>{agente.nome || (agente.tipo === 'PRINCIPAL' ? 'Agente principal' : 'Subagente')}</strong>
                      {#if agente.atividade} · {agente.atividade}{/if}
                    </li>
                  {/each}
                </ul>
              {/if}
            </article>
          </div>
        {:else}
          <p class="col text-muted mb-0">Nenhuma sessão nesta frente.</p>
        {/each}
      </div>
    </section>
  {/each}
{:else if !erro}
  <p>Carregando painel…</p>
{/if}
