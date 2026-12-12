// Ilhas Svelte: <div data-island="Painel" data-props='{"x":1}'></div> monta o componente
// frontend/src/islands/componentes/Painel.svelte com essas props.
import { mount } from 'svelte';

const componentes = import.meta.glob('./componentes/*.svelte');

export async function montarIlhas() {
  for (const el of document.querySelectorAll('[data-island]')) {
    const carregar = componentes[`./componentes/${el.dataset.island}.svelte`];
    if (!carregar) {
      console.error(`Ilha "${el.dataset.island}" não encontrada`);
      continue;
    }
    const { default: Componente } = await carregar();
    const props = el.dataset.props ? JSON.parse(el.dataset.props) : {};
    el.replaceChildren();
    mount(Componente, { target: el, props });
  }
}
