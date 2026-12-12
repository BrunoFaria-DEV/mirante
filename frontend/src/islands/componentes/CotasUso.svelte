<script>
  import { horaCurta, nomesFerramenta } from '../lib/status.js';

  let { cotas = [] } = $props();

  let grupos = $derived.by(() => {
    const porFonte = new Map();
    for (const c of cotas) {
      if (!porFonte.has(c.fonte)) porFonte.set(c.fonte, { fonte: c.fonte, tipo: c.tipoFonte, limites: [] });
      porFonte.get(c.fonte).limites.push(c);
    }
    return [...porFonte.values()];
  });

  function nivel(p) {
    if (p >= 100) return 'esgotado';
    if (p >= 80) return 'alto';
    return '';
  }
</script>

{#if grupos.length}
  <section class="mapa-limites mb-3" aria-label="Limites de uso">
    {#each grupos as g (g.fonte)}
      <div class="mapa-limite">
        <div class="mapa-limite-titulo">Limites de uso · {nomesFerramenta[g.tipo] ?? g.fonte}</div>
        {#each g.limites as l (l.limite)}
          <div class="mapa-limite-linha">
            <span>{l.rotulo}</span>
            <span><span class="mapa-limite-reset">{l.resetaEm ? `Redefine ${horaCurta(l.resetaEm)}` : ''}</span>
              {Math.round(l.percentualUsado)}%</span>
          </div>
          <div class="progress" role="progressbar" aria-label={l.rotulo} aria-valuenow={Math.round(l.percentualUsado)}
               aria-valuemin="0" aria-valuemax="100">
            <div class="progress-bar {nivel(l.percentualUsado)}" style:width="{Math.min(100, l.percentualUsado)}%"></div>
          </div>
        {/each}
      </div>
    {/each}
  </section>
{/if}
