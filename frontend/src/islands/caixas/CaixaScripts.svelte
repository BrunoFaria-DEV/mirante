<script>
  let { dados } = $props();
</script>

<ul>
  {#each dados.scripts as s, i (i)}
    <li title={s.resultado ?? s.comando}>
      {#if s.rodando}<span class="rodando" role="img" aria-label="Rodando"><i class="fa-solid fa-circle"></i></span>
      {:else if s.erro}<span class="falha" role="img" aria-label="Falhou"><i class="fa-solid fa-circle-exclamation"></i></span>
      {:else}<span class="ok" role="img" aria-label="Concluído"><i class="fa-solid fa-circle-check"></i></span>{/if}
      <span class="cmd mono">{s.comando}</span>
    </li>
  {/each}
</ul>
{#if dados.total > dados.scripts.length}
  <div class="text-secondary mt-1">+{dados.total - dados.scripts.length} anteriores</div>
{/if}
