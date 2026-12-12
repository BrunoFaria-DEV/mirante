export const rotulosStatus = {
  PENSANDO: 'Pensando',
  EXECUTANDO: 'Executando',
  AGUARDANDO: 'Aguardando você',
  OCIOSO: 'Ocioso',
  SEM_COTA: 'Sem cota',
  CONCLUIDO: 'Concluído',
  ERRO: 'Erro',
};

export const nomesFerramenta = { CLAUDE_CODE: 'Claude Code', CODEX: 'Codex CLI', OTEL: 'OpenTelemetry', GENERICO: 'Genérico' };

export function horaCurta(data) {
  if (!data) return '';
  const d = new Date(data);
  const hoje = new Date();
  const hora = d.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
  if (d.toDateString() === hoje.toDateString()) return hora;
  return `${d.toLocaleDateString('pt-BR', { weekday: 'short' })}, ${hora}`;
}

export function faltaPara(data, agora) {
  const ms = Date.parse(data) - agora;
  if (ms <= 0) return 'agora';
  const min = Math.ceil(ms / 60_000);
  if (min < 60) return `em ${min} min`;
  return `em ${Math.floor(min / 60)} h ${String(min % 60).padStart(2, '0')}`;
}

export function csrf() {
  const token = document.querySelector('meta[name="_csrf"]')?.content;
  const cabecalho = document.querySelector('meta[name="_csrf_header"]')?.content;
  return token && cabecalho ? { [cabecalho]: token } : {};
}
