import { onMount } from 'svelte';

export function atualizarRelogio(atualizar) {
  onMount(() => {
    const timer = setInterval(() => atualizar(Date.now()), 30_000);
    return () => clearInterval(timer);
  });
}

export function relativo(data, agora) {
  const minutos = Math.max(0, Math.floor((agora - Date.parse(data)) / 60_000));
  if (minutos < 1) return 'agora';
  if (minutos < 60) return `há ${minutos} min`;
  if (minutos < 1440) return `há ${Math.floor(minutos / 60)} h`;
  const dias = Math.floor(minutos / 1440);
  return `há ${dias} ${dias === 1 ? 'dia' : 'dias'}`;
}
