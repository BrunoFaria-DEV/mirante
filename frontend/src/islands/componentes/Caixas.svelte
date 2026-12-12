<script>
  import { componenteDaCaixa } from '../caixas/index.js';

  let { caixas, agora, aoMudar } = $props();
</script>

{#if caixas.length}
  <div class="mapa-caixas">
    {#each caixas as caixa (caixa.tipo)}
      {@const Componente = componenteDaCaixa(caixa.tipo)}
      <section class="mapa-caixa" aria-label={caixa.titulo}>
        <div class="mapa-caixa-titulo"><span aria-hidden="true"><i class="fa-solid fa-{caixa.icone ?? 'circle'}"></i></span> {caixa.titulo}</div>
        <div class="mapa-caixa-corpo"><Componente dados={caixa.dados} {agora} {aoMudar} /></div>
      </section>
    {/each}
  </div>
{/if}
