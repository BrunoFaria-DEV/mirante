package br.com.mirante.acesso;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.mirante.TestcontainersConfiguration;
import br.com.mirante.acesso.domain.Perfil;
import br.com.mirante.acesso.domain.PerfilRepository;
import br.com.mirante.acesso.domain.Usuario;
import br.com.mirante.acesso.domain.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "mirante.claude-code.transcricoes.ativo=false",
            "mirante.codex.ativo=false",
            "mirante.processos.ativo=false",
            "mirante.retomada.executar=false",
            "spring.docker.compose.enabled=false"
        })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SegurancaIT {

    private final MockMvc mvc;
    private final UsuarioRepository usuarios;
    private final PerfilRepository perfis;
    private final PasswordEncoder senhas;
    private final UserDetailsService detalhes;

    @Autowired
    SegurancaIT(
            MockMvc mvc,
            UsuarioRepository usuarios,
            PerfilRepository perfis,
            PasswordEncoder senhas,
            UserDetailsService detalhes) {
        this.mvc = mvc;
        this.usuarios = usuarios;
        this.perfis = perfis;
        this.senhas = senhas;
        this.detalhes = detalhes;
    }

    @Test
    void painelExigeInstalacaoLoginEPermissao() throws Exception {
        mvc.perform(get("/painel")).andExpect(redirectedUrl("/primeiro-acesso"));

        String email = "leitor@example.invalid";
        Perfil perfil = perfis.save(new Perfil("Perfil sem permissões"));
        usuarios.save(new Usuario("Usuário de teste", email, senhas.encode("senha-sintetica"), perfil));

        mvc.perform(get("/painel")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/entrar"));
        mvc.perform(get("/painel").with(user(detalhes.loadUserByUsername(email))))
                .andExpect(status().isForbidden());
    }
}
