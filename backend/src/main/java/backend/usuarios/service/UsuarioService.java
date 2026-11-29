package backend.usuarios.service;

import backend.auth.service.ConfirmacaoEmailService;

import backend.comum.Paginas;
import backend.comum.TextoBusca;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import java.util.ArrayList;

import backend.usuarios.model.Perfil;
import backend.usuarios.model.Usuario;
import backend.usuarios.repository.UsuarioRepository;
import backend.termos.repository.TermoUsoRepository;
import backend.termos.repository.AceiteTermoRepository;
import backend.termos.model.AceiteTermo;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

import backend.aop.SomenteAdmin;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class UsuarioService {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final UsuarioRepository repository;
    private final TermoUsoRepository termos;
    private final AceiteTermoRepository aceites;
    private final ConfirmacaoEmailService confirmacaoEmail;

    public UsuarioService(UsuarioRepository repository, TermoUsoRepository termos, AceiteTermoRepository aceites,
            ConfirmacaoEmailService confirmacaoEmail) {
        this.confirmacaoEmail = confirmacaoEmail;
        this.repository = repository;
        this.termos = termos;
        this.aceites = aceites;
    }

    @Transactional
    public Usuario cadastrar(Usuario usuario) {

        if (repository.existsByEmail(usuario.getEmail())) {
            throw new IllegalArgumentException(
                    "Este e-mail já está cadastrado"
            );
        }

        if (usuario.getSenha() == null || usuario.getSenha().length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A senha deve ter pelo menos 8 caracteres");
        }

        usuario.setTelefone(normalizarTelefone(usuario.getTelefone()));

        var termoAtual = termos.findFirstByAtivoTrueOrderByDataAtualizacaoDesc().orElse(null);
        if (termoAtual != null && !Boolean.TRUE.equals(usuario.getAceitouTermos())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "É necessário aceitar os termos de uso atuais");
        }
        usuario.setId(null);
        usuario.setAtivo(true);
        usuario.setPerfil(Perfil.USUARIO);
        usuario.setSenha(passwordEncoder.encode(usuario.getSenha()));
        boolean confirmar = confirmacaoEmail.exigida();
        usuario.setEmailConfirmado(!confirmar);

        Usuario salvo = repository.save(usuario);
        if (termoAtual != null) {
            AceiteTermo aceite = new AceiteTermo();
            aceite.setUsuario(salvo);
            aceite.setTermo(termoAtual);
            aceite.setDataAceite(LocalDateTime.now());
            aceites.save(aceite);
        }
        if (confirmar) {
            confirmacaoEmail.enviar(salvo);
        }
        return salvo;
    }

    @SomenteAdmin
    public List<Usuario> listar() {

        return repository.findAll();
    }

    public Usuario buscarPorId(Long id) {

        exigirProprietarioOuAdmin(id);

        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));
    }

    public Usuario atualizar(Long id, Usuario dados) {

        exigirProprietarioOuAdmin(id);

        Usuario usuario = buscarPorId(id);

        if (!usuario.getEmail().equals(dados.getEmail())
                && repository.existsByEmail(dados.getEmail())) {

            throw new IllegalArgumentException(
                    "Este e-mail já está cadastrado"
            );
        }

        usuario.setNome(dados.getNome());
        usuario.setEmail(dados.getEmail());
        usuario.setRegiao(dados.getRegiao());

        if (dados.getTelefone() != null) {
            usuario.setTelefone(normalizarTelefone(dados.getTelefone()));
        }

        return repository.save(usuario);
    }

    public Usuario atualizarPerfil(String nome, String email, String regiao, String telefone) {

        Usuario dados = new Usuario();
        dados.setNome(nome);
        dados.setEmail(email);
        dados.setRegiao(regiao);
        dados.setTelefone(telefone);

        return atualizar(Long.valueOf(obterJwt().getSubject()), dados);
    }

    static String normalizarTelefone(String bruto) {

        String digitos = bruto == null ? "" : bruto.replaceAll("\\D", "");

        if (digitos.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O telefone é obrigatório"
            );
        }

        boolean valido = (digitos.length() == 10 || digitos.length() == 11)
                && Integer.parseInt(digitos.substring(0, 2)) >= 11
                && (digitos.length() == 10 || digitos.charAt(2) == '9');

        if (!valido) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Telefone inválido. Informe o DDD e o número, por exemplo (85) 99999-9999"
            );
        }

        return digitos;
    }

    @SomenteAdmin
    public void excluir(Long id) {

        Usuario usuario = buscarPorId(id);
        if (id.toString().equals(obterJwt().getSubject())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Não é permitido excluir a própria conta administrativa");
        }
        usuario.setAtivo(false);
        repository.save(usuario);
    }

    public void alterarSenha(
            Long id,
            String senhaAtual,
            String novaSenha) {

        Long usuarioAutenticadoId =
                Long.valueOf(obterJwt().getSubject());

        if (!usuarioAutenticadoId.equals(id)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Você não pode alterar a senha de outro usuário"
            );
        }

        Usuario usuario = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        if (senhaAtual == null ||
                !passwordEncoder.matches(
                        senhaAtual,
                        usuario.getSenha()
                )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Senha atual incorreta"
            );
        }

        if (novaSenha == null || novaSenha.length() < 8) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A nova senha deve ter pelo menos 8 caracteres"
            );
        }

        if (passwordEncoder.matches(
                novaSenha,
                usuario.getSenha()
        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A nova senha deve ser diferente da senha atual"
            );
        }

        usuario.setSenha(
                passwordEncoder.encode(novaSenha)
        );

        repository.save(usuario);
    }

    @SomenteAdmin
    public Page<Usuario> buscarUsuariosAdmin(String busca, String perfil, Boolean ativo, Pageable pageable) {
        String termo = TextoBusca.normalizar(busca);
        Perfil filtro = null;
        if (perfil != null && !perfil.isBlank()) {
            try {
                filtro = Perfil.valueOf(perfil.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Perfil inválido");
            }
        }
        Perfil perfilFiltro = filtro;
        Specification<Usuario> spec = (root, query, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();
            if (!termo.isEmpty()) {
                String padrao = TextoBusca.contem(termo);
                condicoes.add(cb.or(
                        cb.like(TextoBusca.semAcento(cb, root.get("nome")), padrao, '\\'),
                        cb.like(TextoBusca.semAcento(cb, root.get("email")), padrao, '\\')));
            }
            if (perfilFiltro != null) condicoes.add(cb.equal(root.get("perfil"), perfilFiltro));
            if (ativo != null) condicoes.add(cb.equal(root.get("ativo"), ativo));
            return cb.and(condicoes.toArray(Predicate[]::new));
        };
        return repository.findAll(spec, Paginas.ordenado(pageable, Sort.by(Sort.Direction.DESC, "id")));
    }

    @SomenteAdmin
    public ResumoUsuarios resumoAdmin() {
        return new ResumoUsuarios(repository.count(), repository.countByAtivoTrue(),
                repository.countByPerfil(Perfil.ADMIN));
    }

    public record ResumoUsuarios(long total, long ativos, long administradores) {}

    @SomenteAdmin
    public Usuario alterarPerfilAdmin(Long id, Perfil novoPerfil) {
        if (novoPerfil == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Perfil obrigatório");
        }
        Usuario usuario = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
        if (id.toString().equals(obterJwt().getSubject()) && novoPerfil != Perfil.ADMIN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Não é permitido remover o próprio acesso administrativo");
        }
        usuario.setPerfil(novoPerfil);
        return repository.save(usuario);
    }

    @SomenteAdmin
    public Usuario alterarAtivoAdmin(Long id, boolean ativo) {
        Usuario usuario = repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
        if (!ativo && id.toString().equals(obterJwt().getSubject())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Não é permitido desativar a própria conta administrativa");
        }
        usuario.setAtivo(ativo);
        return repository.save(usuario);
    }

    private void exigirProprietarioOuAdmin(Long usuarioId) {

        Jwt jwt = obterJwt();

        boolean admin =
                "ADMIN".equals(jwt.getClaimAsString("perfil"));

        boolean proprietario =
                jwt.getSubject().equals(usuarioId.toString());

        if (!admin && !proprietario) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Você não tem permissão para acessar este usuário"
            );
        }
    }

    private Jwt obterJwt() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !(authentication.getPrincipal() instanceof Jwt jwt)) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autenticação necessária"
            );
        }

        return jwt;
    }
}
