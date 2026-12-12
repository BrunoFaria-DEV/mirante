<script>
  let { dados } = $props();
  let pares = $derived(Object.entries(dados ?? {}).filter(([, v]) => v === null || typeof v !== 'object'));
</script>

<dl class="mb-0">
  {#each pares as [chave, valor] (chave)}
    <div class="d-flex justify-content-between gap-2"><dt class="fw-normal text-secondary">{chave}</dt><dd class="mb-0">{valor ?? '—'}</dd></div>
  {/each}
</dl>
