package br.com.mirante.mapa.web;

import br.com.mirante.ingestao.app.RegistroCotas;
import br.com.mirante.mapa.app.MontarMapa;
import br.com.mirante.monitoramento.app.SessoesPublicas;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
class MapaController {

    record MapaDados(MontarMapa.Mapa mapa, List<RegistroCotas.Cota> cotas, Instant geradoEm) {}

    private final MontarMapa mapa;
    private final RegistroCotas cotas;
    private final SessoesPublicas sessoes;

    MapaController(MontarMapa mapa, RegistroCotas cotas, SessoesPublicas sessoes) {
        this.mapa = mapa;
        this.cotas = cotas;
        this.sessoes = sessoes;
    }

    @GetMapping("/mapa")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    String pagina() {
        return "mapa/mapa";
    }

    @GetMapping("/mapa/dados")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    @ResponseBody
    MapaDados dados() {
        return new MapaDados(mapa.daMaquina(Duration.ofHours(6)), cotas.todas(), Instant.now());
    }

    @GetMapping("/sessoes/{id}/mapa/dados")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    @ResponseBody
    MapaDados daSessao(@PathVariable UUID id) {
        var sessao = sessoes.obter(id);
        return new MapaDados(mapa.daSessao(id), cotas.daFonte(sessao.fonteId()), Instant.now());
    }
}
