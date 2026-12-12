// EventSource gerencia a reconexão. A abertura também atualiza os dados para
// recuperar alterações feitas antes de conectar ou durante uma interrupção.
export function aoVivo(url, atualizar, indicarConexao) {
  const stream = new EventSource(url);
  let debounce;
  let prazo;

  function cancelar() {
    clearTimeout(debounce);
    clearTimeout(prazo);
    prazo = undefined;
  }

  function disparar() {
    cancelar();
    atualizar();
  }

  function agendar() {
    clearTimeout(debounce);
    debounce = setTimeout(disparar, 400);
    prazo ??= setTimeout(disparar, 1200);
  }

  stream.onopen = () => {
    indicarConexao(true);
    agendar();
  };
  stream.onerror = () => indicarConexao(false);
  stream.addEventListener('atividade', agendar);

  return () => {
    cancelar();
    stream.close();
  };
}

export async function buscarDados(url, signal) {
  const resposta = await fetch(url, {
    headers: { Accept: 'application/json' },
    cache: 'no-store',
    signal,
  });
  if (!resposta.ok) throw new Error('Falha ao carregar os dados.');
  return resposta.json();
}
