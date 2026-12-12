// Comportamentos por atributo (sem <script> inline):
//  - <form data-confirm="Excluir?">  pede confirmação antes de enviar
//  - todo <form>                      bloqueia o duplo envio
//  - <button data-copiar="#id">       copia o texto do elemento para a área de transferência
//  - <span data-cor="#2f6f4f">        aplica a cor de fundo (a CSP não permite style inline)
export function iniciarComportamentos() {
  document.addEventListener('submit', (ev) => {
    const form = ev.target;
    const msg = form.dataset.confirm;
    if (msg && !window.confirm(msg)) {
      ev.preventDefault();
      return;
    }
    if (form.dataset.enviando) {
      ev.preventDefault();
      return;
    }
    form.dataset.enviando = '1';
    form.querySelectorAll('button[type=submit]').forEach((b) => b.setAttribute('disabled', ''));
  });

  document.addEventListener('click', async (ev) => {
    const botao = ev.target.closest('[data-copiar]');
    if (!botao) return;
    const alvo = document.querySelector(botao.dataset.copiar);
    if (!alvo) return;
    await navigator.clipboard.writeText(alvo.textContent.trim());
    const original = botao.textContent;
    botao.textContent = 'Copiado!';
    setTimeout(() => { botao.textContent = original; }, 1500);
  });

  aplicarCores(document);
}

export function aplicarCores(raiz) {
  raiz.querySelectorAll('[data-cor]').forEach((el) => {
    el.style.setProperty('--cor-frente', el.dataset.cor);
  });
}
