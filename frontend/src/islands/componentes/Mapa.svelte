<script>
  import { onMount, tick } from 'svelte';
  import NoMapa from './NoMapa.svelte';
  import CotasUso from './CotasUso.svelte';
  import Caixas from './Caixas.svelte';
  import { nomesFerramenta } from '../lib/status.js';
  import { aoVivo, buscarDados } from '../lib/aoVivo.js';

  // url: dados do mapa; stream: SSE que avisa mudanças. Métricas de processo não geram evento,
  // então também atualiza a cada `intervalo` ms.
  let { url, stream, intervalo = 5000 } = $props();

  let dados = $state(null);
  let erro = $state(false);
  let conectado = $state(false);
  let agora = $state(Date.now());
  let tela = $state();
  let linhas = $state([]);
  let largura = $state(0);
  let altura = $state(0);
  let requisicao;

  let porId = $derived(new Map((dados?.mapa.nos ?? []).map((n) => [n.id, n])));
  let filhosPorPai = $derived.by(() => {
    const mapa = new Map();
    for (const l of dados?.mapa.ligacoes ?? []) {
      const no = porId.get(l.para);
      if (!no) continue;
      if (!mapa.has(l.de)) mapa.set(l.de, []);
      mapa.get(l.de).push({ no, caixas: l.caixas });
    }
    return mapa;
  });
  const ATIVOS = ['PENSANDO', 'EXECUTANDO', 'AGUARDANDO', 'SEM_COTA'];
  // Cada sessão de topo é um grupo; os grupos quebram linha para caber na largura.
  let grupos = $derived(
    [...(filhosPorPai.get('maquina') ?? [])].sort(
      (a, b) =>
        Number(ATIVOS.includes(b.no.status)) - Number(ATIVOS.includes(a.no.status)) ||
        Date.parse(b.no.ultimaAtividade ?? 0) - Date.parse(a.no.ultimaAtividade ?? 0),
    ),
  );
  let vazio = $derived((dados?.mapa.nos.length ?? 0) <= 1);

  const filhosDe = (id) => filhosPorPai.get(id) ?? [];

  async function atualizar() {
    if (requisicao) return;
    const atual = new AbortController();
    requisicao = atual;
    try {
      dados = await buscarDados(url, atual.signal);
      agora = Date.now();
      erro = false;
      await tick();
      desenhar();
    } catch {
      if (!atual.signal.aborted) erro = true;
    } finally {
      requisicao = null;
    }
  }

  // Curvas no estilo de editores de nós: da base do cartão pai ao topo do cartão filho.
  function desenhar() {
    if (!tela || !dados) return;
    const base = tela.getBoundingClientRect();
    const pos = (id) => tela.querySelector(`[data-no="${CSS.escape(id)}"]`)?.getBoundingClientRect();
    const novas = [];
    for (const l of dados.mapa.ligacoes) {
      const a = pos(l.de === 'maquina' ? `grupo:${l.para}` : l.de);
      const b = pos(l.para);
      if (!a || !b || !a.width || !b.width) continue;
      const x1 = a.left + a.width / 2 - base.left + tela.scrollLeft;
      const y1 = a.bottom - base.top + tela.scrollTop;
      const x2 = b.left + b.width / 2 - base.left + tela.scrollLeft;
      const y2 = b.top - base.top + tela.scrollTop;
      const dy = Math.max(30, (y2 - y1) / 2);
      const st = porId.get(l.para)?.status;
      const classe = st === 'PENSANDO' || st === 'EXECUTANDO' ? 'ativo' : st === 'SEM_COTA' ? 'cota' : st === 'ERRO' ? 'erro' : '';
      novas.push({ id: `${l.de}>${l.para}`, d: `M ${x1} ${y1} C ${x1} ${y1 + dy}, ${x2} ${y2 - dy}, ${x2} ${y2}`, x1, y1, x2, y2, classe });
    }
    linhas = novas;
    largura = tela.scrollWidth;
    altura = tela.scrollHeight;
  }

  onMount(() => {
    const fechar = stream ? aoVivo(stream, atualizar, (aberta) => (conectado = aberta)) : () => {};
    const timer = setInterval(atualizar, intervalo);
    const observador = new ResizeObserver(() => desenhar());
    if (tela) observador.observe(tela);
    atualizar();
    return () => {
      fechar();
      clearInterval(timer);
      observador.disconnect();
      requisicao?.abort();
    };
  });
</script>

{#if erro}<div class="alert alert-warning" role="alert">Não foi possível atualizar o mapa.</div>{/if}
<CotasUso cotas={dados?.cotas ?? []} />
<div class="mapa-tela" bind:this={tela}>
  <svg class="mapa-linhas" width={largura} height={altura} aria-hidden="true">
    {#each linhas as l (l.id)}
      <path d={l.d} class={l.classe}></path>
      <circle cx={l.x1} cy={l.y1} r="4"></circle>
      <circle cx={l.x2} cy={l.y2} r="4"></circle>
    {/each}
  </svg>
  <div class="mapa-grupos">
    {#each grupos as g (g.no.id)}
      <div class="mapa-grupo">
        <div class="mapa-porta" data-no="grupo:{g.no.id}">
          {nomesFerramenta[g.no.ferramenta] ?? 'Agente'} · #{(g.no.idExterno ?? '').slice(0, 8)}
        </div>
        <Caixas caixas={g.caixas} {agora} aoMudar={atualizar} />
        <NoMapa no={g.no} {filhosDe} {agora} aoMudar={atualizar} />
      </div>
    {/each}
  </div>
  {#if dados && vazio}<p class="text-muted text-center mt-3">Nenhum agente ativo nas últimas horas.</p>{/if}
  {#if !dados}<p role="status">Carregando mapa…</p>{/if}
</div>
<p class="small text-muted mt-2" aria-live="polite">{stream ? (conectado ? 'Ao vivo' : 'Reconectando…') : ''}</p>
