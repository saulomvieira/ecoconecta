package backend.residuos.service;

import backend.comum.PaginaResponse;
import backend.comum.Paginas;
import backend.residuos.repository.ResiduoFiltros;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import backend.residuos.model.Residuo;
import backend.residuos.repository.ResiduoRepository;
import backend.usuarios.model.Usuario;
import backend.usuarios.repository.UsuarioRepository;

import backend.aop.SomenteAdmin;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import backend.residuos.dto.ResiduoDisponibilidadeResponse;
import backend.reservas.model.Reserva.StatusReserva;
import backend.reservas.repository.ReservaRepository;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import java.util.stream.Collectors;
import backend.reservas.model.Reserva;
import backend.reservas.service.ReservaService;

import java.util.List;

@Service
public class ResiduoService {

    private static final Sort MAIS_RECENTES = Sort.by(
            Sort.Order.desc("dataCadastro").nullsLast(), Sort.Order.desc("id"));

    private final ReservaRepository reservaRepository;
    private final ReservaService reservaService;
    private final ResiduoRepository repository;
    private final UsuarioRepository usuarioRepository;


    public ResiduoService(
            ResiduoRepository repository,
            UsuarioRepository usuarioRepository,
            ReservaRepository reservaRepository,
            ReservaService reservaService) {

        this.repository = repository;
        this.usuarioRepository = usuarioRepository;
        this.reservaRepository = reservaRepository;
        this.reservaService = reservaService;
    }

    public Residuo cadastrar(Residuo residuo) {

        Jwt jwt = obterJwt();
        Long usuarioId = Long.valueOf(jwt.getSubject());

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        residuo.setId(null);

        residuo.setUsuario(usuario);

        return repository.save(residuo);
    }

    public List<Residuo> listar() {
        return repository.findAll();
    }

    public Residuo buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resíduo não encontrado"
                ));
    }
    public Residuo atualizar(Long id, Residuo dados) {

        Residuo residuo = buscarPorId(id);
        exigirProprietarioOuAdmin(residuo.getUsuario().getId());

        reservaService.expirarVencidas();

        boolean indisponivel = reservaRepository.existsByResiduoIdAndStatusIn(
                id,
                List.of(
                        StatusReserva.RESERVADA,
                        StatusReserva.COLETADA
                )
        );

        if (indisponivel) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Não é possível alterar um resíduo reservado ou coletado"
            );
        }

        residuo.setNome(dados.getNome());
        residuo.setDescricao(dados.getDescricao());
        residuo.setCategoria(dados.getCategoria());
        residuo.setQuantidade(dados.getQuantidade());
        residuo.setUnidadeMedida(dados.getUnidadeMedida());
        residuo.setRegiao(dados.getRegiao());
        residuo.setEnderecoColeta(dados.getEnderecoColeta());
        residuo.setImagemUrl(dados.getImagemUrl());

        return repository.save(residuo);
    }

    public void excluir(Long id) {

        Residuo residuo = buscarPorId(id);

        exigirProprietarioOuAdmin(residuo.getUsuario().getId());

        if (reservaRepository.existsByResiduoId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Não é possível excluir um resíduo que possui histórico de reservas"
            );
        }

        repository.delete(residuo);
    }

    public List<Residuo> listarPorRegiao(String regiao) {
        if (regiao == null || regiao.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A região é obrigatória"
            );
        }

        return repository.findByRegiaoIgnoreCaseAndUsuarioAtivoTrue(regiao.trim());
    }

    public List<Residuo> listarRecentes() {
        return repository.findByUsuarioAtivoTrueOrderByIdDesc();
    }

    public PaginaResponse<ResiduoDisponibilidadeResponse> listarFeed(
            String regiao, boolean priorizarRegiao, String busca, String categoria,
            boolean somenteDisponiveis, Pageable pageable) {

        reservaService.expirarVencidas();

        Specification<Residuo> spec = ResiduoFiltros.deDonosAtivos()
                .and(ResiduoFiltros.nomeContem(busca))
                .and(ResiduoFiltros.daCategoria(categoria));
        if (somenteDisponiveis) {
            spec = spec.and(ResiduoFiltros.comSituacao("DISPONIVEL"));
        }

        Pageable pagina;
        if (regiao != null && !regiao.isBlank() && priorizarRegiao) {
            spec = spec.and(ResiduoFiltros.priorizandoRegiao(regiao));
            pagina = Paginas.semOrdem(pageable);
        } else {
            spec = spec.and(ResiduoFiltros.daRegiao(regiao));
            pagina = Paginas.ordenado(pageable, MAIS_RECENTES);
        }
        return PaginaResponse.de(repository.findAll(spec, pagina), this::comDisponibilidade);
    }

    public PaginaResponse<ResiduoDisponibilidadeResponse> listarMeus(Pageable pageable) {
        Long usuarioId = Long.valueOf(obterJwt().getSubject());
        reservaService.expirarVencidas();
        return PaginaResponse.de(
                repository.findAll(ResiduoFiltros.doUsuario(usuarioId),
                        Paginas.ordenado(pageable, MAIS_RECENTES)),
                this::comDisponibilidade);
    }

    public FiltrosFeed filtrosDoFeed() {
        return new FiltrosFeed(repository.listarCategoriasDoFeed(), repository.listarRegioesDoFeed());
    }

    public record FiltrosFeed(List<String> categorias, List<String> regioes) {}

    public ResiduoDisponibilidadeResponse consultarDisponibilidadePublica(Long id) {
        ResiduoDisponibilidadeResponse resposta = consultarDisponibilidade(id);
        if (!Boolean.TRUE.equals(resposta.residuo().getUsuario().getAtivo())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resíduo não encontrado");
        }
        return resposta;
    }

    public List<ResiduoDisponibilidadeResponse> comDisponibilidade(
            List<Residuo> residuos) {

        if (residuos.isEmpty()) {
            return List.of();
        }

        Set<Long> ids = residuos.stream()
                .map(Residuo::getId)
                .collect(Collectors.toSet());

        List<Reserva> reservas = reservaRepository
                .findByResiduoIdInAndStatusIn(
                        ids,
                        List.of(
                                StatusReserva.RESERVADA,
                                StatusReserva.COLETADA
                        )
                );

        Map<Long, String> statusPorResiduo = new HashMap<>();

        for (Reserva reserva : reservas) {
            Long residuoId = reserva.getResiduo().getId();

            if (reserva.getStatus() == StatusReserva.COLETADA) {
                statusPorResiduo.put(residuoId, "COLETADO");
            } else {
                statusPorResiduo.putIfAbsent(residuoId, "RESERVADO");
            }
        }

        return residuos.stream()
                .map(residuo -> new ResiduoDisponibilidadeResponse(
                        residuo,
                        statusPorResiduo.getOrDefault(
                                residuo.getId(),
                                "DISPONIVEL"
                        )
                ))
                .toList();
    }

    private void exigirProprietarioOuAdmin(Long usuarioId) {

        Jwt jwt = obterJwt();

        boolean admin = "ADMIN".equals(jwt.getClaimAsString("perfil"));
        boolean proprietario = jwt.getSubject().equals(usuarioId.toString());

        if (!admin && !proprietario) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Você não tem permissão para modificar este resíduo"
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

    public ResiduoDisponibilidadeResponse consultarDisponibilidade(Long id) {

        reservaService.expirarVencidas();

        Residuo residuo = buscarPorId(id);

        String status;

        if (reservaRepository.existsByResiduoIdAndStatus(
                id, StatusReserva.COLETADA)) {

            status = "COLETADO";

        } else if (reservaRepository.existsByResiduoIdAndStatus(
                id, StatusReserva.RESERVADA)) {

            status = "RESERVADO";

        } else {
            status = "DISPONIVEL";
        }

        return new ResiduoDisponibilidadeResponse(residuo, status);
    }



    @SomenteAdmin
    public PaginaResponse<backend.admin.dto.ResiduoAdminResponse> buscarResiduosAdmin(
            String busca, String categoria, String status, Pageable pageable) {
        String filtroStatus = validarSituacao(status);
        reservaService.expirarVencidas();
        Specification<Residuo> spec = ResiduoFiltros.nomeContem(busca)
                .and(ResiduoFiltros.daCategoria(categoria))
                .and(ResiduoFiltros.comSituacao(filtroStatus));
        return PaginaResponse.de(repository.findAll(spec, Paginas.ordenado(pageable, MAIS_RECENTES)),
                residuos -> comDisponibilidade(residuos).stream()
                        .map(item -> backend.admin.dto.ResiduoAdminResponse.from(item.residuo(), item.status()))
                        .toList());
    }

    @SomenteAdmin
    public ResumoResiduosAdmin resumoAdmin() {
        reservaService.expirarVencidas();
        return new ResumoResiduosAdmin(
                repository.count(),
                repository.count(ResiduoFiltros.comSituacao("DISPONIVEL")),
                repository.count(ResiduoFiltros.comSituacao("COLETADO")),
                repository.listarCategorias());
    }

    public record ResumoResiduosAdmin(long total, long disponiveis, long coletados, List<String> categorias) {}

    private static String validarSituacao(String status) {
        String valor = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!valor.isEmpty() && !List.of("DISPONIVEL", "RESERVADO", "COLETADO").contains(valor)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status inválido");
        }
        return valor;
    }

    @SomenteAdmin
    public backend.admin.dto.ResiduoAdminResponse detalharResiduoAdmin(Long id) {
        var disponibilidade = consultarDisponibilidade(id);
        return backend.admin.dto.ResiduoAdminResponse.from(
                disponibilidade.residuo(), disponibilidade.status());
    }
}
