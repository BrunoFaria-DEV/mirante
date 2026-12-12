export const iconesEvento = {
  SESSAO_INICIO: 'bolt',
  SESSAO_FIM: 'circle-check',
  PROMPT: 'user',
  FERRAMENTA_INICIO: 'terminal',
  FERRAMENTA_FIM: 'circle-check',
  MENSAGEM: 'comment',
  AGUARDANDO: 'hourglass-half',
  OCIOSO: 'moon',
  SUBAGENTE_INICIO: 'robot',
  SUBAGENTE_FIM: 'circle-check',
  ERRO: 'circle-exclamation',
};

export function arvoreDeAgentes(agentes) {
  const porId = new Map(agentes.map((agente) => [agente.id, { ...agente, filhos: [] }]));
  const raizes = [];
  for (const no of porId.values()) {
    const visitados = new Set([no.id]);
    let pai = porId.get(no.pai);
    while (pai && !visitados.has(pai.id)) {
      visitados.add(pai.id);
      pai = porId.get(pai.pai);
    }
    const paiDireto = porId.get(no.pai);
    if (pai || !paiDireto) raizes.push(no);
    else paiDireto.filhos.push(no);
  }
  return raizes;
}
