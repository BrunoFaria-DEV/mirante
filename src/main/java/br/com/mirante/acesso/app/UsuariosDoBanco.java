package br.com.mirante.acesso.app;

import br.com.mirante.acesso.domain.UsuarioRepository;
import br.com.mirante.shared.security.EstadoInstalacao;
import br.com.mirante.shared.security.SucessoLogin.LoginRealizado;
import br.com.mirante.shared.security.UsuarioLogado;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Carrega o usuário do login com as permissões do perfil e registra o último acesso. */
@Service
class UsuariosDoBanco implements UserDetailsService, EstadoInstalacao {

    private final UsuarioRepository usuarios;

    UsuariosDoBanco(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return usuarios.findByEmail(email)
                .map(u -> new UsuarioLogado(
                        u.getId(),
                        u.getNome(),
                        u.getEmail(),
                        u.getSenhaHash(),
                        u.isAtivo(),
                        u.getPerfil().getPermissoes().stream().map(Enum::name).collect(Collectors.toSet())))
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean configurada() {
        return usuarios.count() > 0;
    }

    @EventListener
    @Transactional
    void registrarAcesso(LoginRealizado e) {
        usuarios.findById(e.usuarioId()).ifPresent(u -> u.registrarAcesso());
    }
}
