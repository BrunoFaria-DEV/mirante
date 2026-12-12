package br.com.mirante.monitoramento.admin;

import br.com.mirante.monitoramento.domain.Frente;
import br.com.mirante.monitoramento.domain.FrenteRepository;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;

@Component
class FrenteValidator {
    private final FrenteRepository frentes;

    FrenteValidator(FrenteRepository frentes) {
        this.frentes = frentes;
    }

    void validar(FrenteForm form, Frente registro, Errors erros) {
        Long ignorarId = registro == null ? null : registro.getId();
        if (!erros.hasFieldErrors("nome") && frentes.nomeEmUso(form.nome(), ignorarId)) {
            erros.rejectValue("nome", "emUso", "Este nome já está em uso.");
        }
    }
}
