package br.com.mirante.ingestao.admin;

import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.FonteRepository;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;

@Component
class FonteValidator {
    private final FonteRepository fontes;

    FonteValidator(FonteRepository fontes) {
        this.fontes = fontes;
    }

    void validar(FonteForm form, Fonte registro, Errors erros) {
        Long ignorarId = registro == null ? null : registro.getId();
        if (!erros.hasFieldErrors("nome") && fontes.nomeEmUso(form.nome(), ignorarId)) {
            erros.rejectValue("nome", "emUso", "Este nome já está em uso.");
        }
    }
}
