package br.com.mirante.acesso.admin;

import br.com.mirante.acesso.domain.Perfil;
import br.com.mirante.acesso.domain.PerfilRepository;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;

@Component
class PerfilValidator {
    private final PerfilRepository perfis;

    PerfilValidator(PerfilRepository perfis) {
        this.perfis = perfis;
    }

    void validar(PerfilForm form, Perfil registro, Errors erros) {
        Long ignorarId = registro == null ? null : registro.getId();
        if (!erros.hasFieldErrors("nome")
                && (registro == null || !registro.isSistema())
                && perfis.nomeEmUso(form.nome(), ignorarId)) {
            erros.rejectValue("nome", "emUso", "Este nome já está em uso.");
        }
    }
}
