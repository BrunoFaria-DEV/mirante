<script>
  let { dados } = $props();

  function memoria(kb) {
    if (kb >= 1048576) return `${(kb / 1048576).toFixed(1)} GB`;
    return `${Math.round(kb / 1024)} MB`;
  }

  let pontos = $derived.by(() => {
    const serie = dados.historico ?? [];
    if (serie.length < 2) return '';
    const max = Math.max(100, ...serie.map((a) => a.cpu));
    return serie
      .map((a, i) => `${(i / (serie.length - 1)) * 100},${28 - (a.cpu / max) * 26}`)
      .join(' ');
  });
</script>

{#if dados.vivo}
  <div class="metricas">
    <div><strong>{Math.round(dados.cpu)}%</strong><span>CPU</span></div>
    <div><strong>{memoria(dados.memoriaKb)}</strong><span>Memória</span></div>
    <div><strong>{dados.processos}</strong><span>Processos</span></div>
  </div>
  {#if pontos}
    <svg class="grafico" viewBox="0 0 100 28" preserveAspectRatio="none" aria-label="CPU nos últimos minutos">
      <polyline points={pontos}></polyline>
    </svg>
  {/if}
  <div class="text-secondary mono mt-1">PID {dados.pid}</div>
{:else}
  <div class="text-secondary">Processo não encontrado (encerrado ou em outra máquina).</div>
{/if}
