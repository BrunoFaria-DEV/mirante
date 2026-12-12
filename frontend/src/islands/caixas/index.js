// Registro das caixinhas do Mapa: tipo (CaixaDoMapa.tipo() no backend) → componente.
// Para uma caixinha nova: crie a classe Java que implementa CaixaDoMapa e registre o componente aqui.
import CaixaScripts from './CaixaScripts.svelte';
import CaixaProcesso from './CaixaProcesso.svelte';
import CaixaRetomada from './CaixaRetomada.svelte';
import CaixaGenerica from './CaixaGenerica.svelte';

const registro = {
  scripts: CaixaScripts,
  processo: CaixaProcesso,
  retomada: CaixaRetomada,
};

export function componenteDaCaixa(tipo) {
  return registro[tipo] ?? CaixaGenerica;
}
