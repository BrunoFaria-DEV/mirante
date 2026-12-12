package br.com.mirante.ingestao.app;

import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.FonteRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CatalogoFontes {
    public record Opcao(Long id, String nome, UUID publicId) {
        static Opcao de(Fonte fonte) {
            return new Opcao(fonte.getId(), fonte.getNome(), fonte.getPublicId());
        }
    }

    private final FonteRepository fontes;

    public CatalogoFontes(FonteRepository fontes) {
        this.fontes = fontes;
    }

    public Map<Long, String> nomes() {
        return fontes.findAllByOrderByNome().stream()
                .collect(Collectors.toUnmodifiableMap(Fonte::getId, Fonte::getNome));
    }

    public List<Opcao> opcoes() {
        return fontes.findAllByOrderByNome().stream().map(Opcao::de).toList();
    }
}
