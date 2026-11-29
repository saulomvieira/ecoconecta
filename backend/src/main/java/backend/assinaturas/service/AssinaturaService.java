package backend.assinaturas.service;

import backend.comum.Paginas;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import java.util.ArrayList;

import org.springframework.transaction.annotation.Transactional;

import backend.assinaturas.dto.MinhaAssinaturaResponse;

import backend.assinaturas.model.Assinatura;
import backend.assinaturas.model.StatusAssinatura;
import backend.assinaturas.repository.AssinaturaRepository;
import backend.planos.model.Plano;
import backend.planos.repository.PlanoRepository;
import backend.usuarios.model.Usuario;
import backend.usuarios.repository.UsuarioRepository;

import backend.aop.SomenteAdmin;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
public class AssinaturaService {

    private final AssinaturaRepository repository;
    private final UsuarioRepository usuarioRepository;
    private final PlanoRepository planoRepository;

    public AssinaturaService(
            AssinaturaRepository repository,
            UsuarioRepository usuarioRepository,
            PlanoRepository planoRepository) {

        this.repository = repository;
        this.usuarioRepository = usuarioRepository;
        this.planoRepository = planoRepository;
    }

    public Assinatura cadastrar(Assinatura assinatura) {

        if (assinatura == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Os dados da assinatura são obrigatórios"
            );
        }

        Usuario usuario = buscarUsuario(assinatura);
        exigirProprietarioOuAdmin(usuario.getId());

        Plano plano = buscarPlano(assinatura);

        if (!Boolean.TRUE.equals(plano.getAtivo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Plano inativo");
        }

        repository.findByUsuarioIdAndStatus(
                usuario.getId(),
                StatusAssinatura.ATIVA
        ).ifPresent(this::verificarExpiracao);

        if (repository.existsByUsuarioIdAndStatus(
                usuario.getId(),
                StatusAssinatura.ATIVA)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O usuário já possui uma assinatura ativa"
            );
        }

        LocalDate hoje = LocalDate.now();

        assinatura.setId(null);
        assinatura.setUsuario(usuario);
        assinatura.setPlano(plano);
        assinatura.setStatus(StatusAssinatura.ATIVA);
        assinatura.setDataInicio(hoje);
        assinatura.setDataFim(hoje.plusDays(30));

        return repository.save(assinatura);
    }

    @SomenteAdmin("Operação permitida apenas para administradores")
    public List<Assinatura> listar(StatusAssinatura status) {

        return status == null
                ? repository.findAll()
                : repository.findByStatus(status);
    }

    @SomenteAdmin("Operação permitida apenas para administradores")
    public Page<Assinatura> listarAdmin(Long usuarioId, Long planoId, StatusAssinatura status,
            Pageable pageable) {
        LocalDate hoje = LocalDate.now();
        Specification<Assinatura> spec = (root, query, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();
            if (usuarioId != null) condicoes.add(cb.equal(root.get("usuario").get("id"), usuarioId));
            if (planoId != null) condicoes.add(cb.equal(root.get("plano").get("id"), planoId));
            if (status == StatusAssinatura.ATIVA) {
                condicoes.add(cb.equal(root.get("status"), StatusAssinatura.ATIVA));
                condicoes.add(cb.or(cb.isNull(root.get("dataFim")),
                        cb.greaterThan(root.<LocalDate>get("dataFim"), hoje)));
            } else if (status == StatusAssinatura.EXPIRADA) {
                condicoes.add(cb.or(
                        cb.equal(root.get("status"), StatusAssinatura.EXPIRADA),
                        cb.and(cb.equal(root.get("status"), StatusAssinatura.ATIVA),
                                cb.lessThanOrEqualTo(root.<LocalDate>get("dataFim"), hoje))));
            } else if (status != null) {
                condicoes.add(cb.equal(root.get("status"), status));
            }
            return cb.and(condicoes.toArray(Predicate[]::new));
        };
        return repository.findAll(spec, Paginas.ordenado(pageable,
                Sort.by(Sort.Direction.DESC, "dataInicio").and(Sort.by(Sort.Direction.DESC, "id"))));
    }

    public Assinatura buscarPorId(Long id) {

        Assinatura assinatura = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Assinatura não encontrada"
                ));

        exigirProprietarioOuAdmin(assinatura.getUsuario().getId());

        verificarExpiracao(assinatura);

        return assinatura;
    }

    @SomenteAdmin("Operação permitida apenas para administradores")
    public Assinatura atualizar(Long id, Assinatura dados) {

        Assinatura assinatura = buscarPorId(id);

        if (dados.getPlano() != null) {
            assinatura.setPlano(buscarPlano(dados));
        }

        if (dados.getStatus() != null
                && dados.getStatus() != assinatura.getStatus()) {

            if (dados.getStatus() == StatusAssinatura.ATIVA
                    && repository.existsByUsuarioIdAndStatusAndIdNot(
                    assinatura.getUsuario().getId(),
                    StatusAssinatura.ATIVA,
                    assinatura.getId())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "O usuário já possui outra assinatura ativa"
                );
            }

            assinatura.setStatus(dados.getStatus());
        }

        return repository.save(assinatura);
    }

    public Assinatura cancelar(Long id) {

        Assinatura assinatura = buscarPorId(id);

        if (assinatura.getStatus() == StatusAssinatura.CANCELADA) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Esta assinatura já está cancelada"
            );
        }

        assinatura.setStatus(StatusAssinatura.CANCELADA);

        return repository.save(assinatura);
    }

    private boolean verificarExpiracao(Assinatura assinatura) {

        if (assinatura.getStatus() != StatusAssinatura.ATIVA) {
            return false;
        }

        LocalDate dataFim = assinatura.getDataFim();

        if (dataFim == null) {
            return false;
        }

        if (!LocalDate.now().isBefore(dataFim)) {
            assinatura.setStatus(StatusAssinatura.EXPIRADA);
            repository.save(assinatura);
            return true;
        }

        return false;
    }

    @SomenteAdmin("Operação permitida apenas para administradores")
    public Assinatura renovar(Long id) {

        Assinatura assinatura = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Assinatura não encontrada"
                ));

        if (assinatura.getStatus() == StatusAssinatura.CANCELADA) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Não é possível renovar uma assinatura cancelada"
            );
        }

        repository.findByUsuarioIdAndStatus(
                assinatura.getUsuario().getId(),
                StatusAssinatura.ATIVA
        ).ifPresent(this::verificarExpiracao);

        if (repository.existsByUsuarioIdAndStatusAndIdNot(
                assinatura.getUsuario().getId(),
                StatusAssinatura.ATIVA,
                assinatura.getId()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O usuário já possui outra assinatura ativa"
            );
        }

        LocalDate hoje = LocalDate.now();

        LocalDate base = assinatura.getDataFim() != null
                && assinatura.getDataFim().isAfter(hoje)
                ? assinatura.getDataFim()
                : hoje;

        assinatura.setDataFim(base.plusDays(30));
        assinatura.setStatus(StatusAssinatura.ATIVA);

        return repository.save(assinatura);
    }

    private Usuario buscarUsuario(Assinatura assinatura) {

        if (assinatura.getUsuario() == null
                || assinatura.getUsuario().getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O usuário é obrigatório"
            );
        }

        return usuarioRepository.findById(
                assinatura.getUsuario().getId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Usuário não encontrado"
        ));
    }

    private Plano buscarPlano(Assinatura assinatura) {

        if (assinatura.getPlano() == null
                || assinatura.getPlano().getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O plano é obrigatório"
            );
        }

        Plano plano = planoRepository.findById(
                assinatura.getPlano().getId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Plano não encontrado"
        ));

        if (!Boolean.TRUE.equals(plano.getAtivo())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O plano selecionado está inativo"
            );
        }

        return plano;
    }

    private Jwt obterJwt() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autenticação necessária"
            );
        }

        return jwt;
    }

    private boolean ehAdmin() {
        return "ADMIN".equals(obterJwt().getClaimAsString("perfil"));
    }

    private void exigirProprietarioOuAdmin(Long usuarioId) {

        Jwt jwt = obterJwt();

        boolean proprietario =
                jwt.getSubject().equals(usuarioId.toString());

        if (!ehAdmin() && !proprietario) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Você não tem permissão para acessar esta assinatura"
            );
        }
    }

    @Transactional
    public List<MinhaAssinaturaResponse> listarMinhas() {
        Long usuarioId = Long.valueOf(obterJwt().getSubject());
        return repository.findByUsuarioIdOrderByDataInicioDesc(usuarioId)
                .stream()
                .map(assinatura -> {
                    verificarExpiracao(assinatura);
                    Plano plano = assinatura.getPlano();
                    return new MinhaAssinaturaResponse(
                            assinatura.getId(),
                            plano.getId(),
                            plano.getNome(),
                            assinatura.getStatus().name(),
                            assinatura.getDataInicio(),
                            assinatura.getDataFim()
                    );
                }).toList();
    }

}
