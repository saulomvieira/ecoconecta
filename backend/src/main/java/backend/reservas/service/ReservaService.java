package backend.reservas.service;

import backend.comum.PaginaResponse;
import backend.comum.Paginas;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import backend.assinaturas.model.Assinatura;
import backend.assinaturas.model.StatusAssinatura;
import backend.assinaturas.repository.AssinaturaRepository;
import backend.planos.model.Plano;
import backend.reservas.dto.ReservaRecebidaResponse;
import backend.reservas.model.Reserva;
import backend.reservas.model.Reserva.StatusReserva;
import backend.reservas.repository.ReservaRepository;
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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservaService {

    private final ReservaRepository reservaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ResiduoRepository residuoRepository;
    private final AssinaturaRepository assinaturaRepository;

    public ReservaService(
            ReservaRepository reservaRepository,
            UsuarioRepository usuarioRepository,
            ResiduoRepository residuoRepository,
            AssinaturaRepository assinaturaRepository) {

        this.reservaRepository = reservaRepository;
        this.usuarioRepository = usuarioRepository;
        this.residuoRepository = residuoRepository;
        this.assinaturaRepository = assinaturaRepository;
    }

    @Transactional
    public Reserva cadastrar(Long usuarioId, Long residuoId) {

        if (!ehAdmin() && !usuarioAutenticadoId().equals(usuarioId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Você não pode criar reservas em nome de outro usuário"
            );
        }

        expirarVencidas();

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        if (usuario.getTelefone() == null || usuario.getTelefone().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cadastre seu telefone no perfil antes de reservar"
            );
        }

        Residuo residuo = residuoRepository.buscarPorIdComBloqueio(residuoId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resíduo não encontrado"
                ));

        if (!Boolean.TRUE.equals(residuo.getUsuario().getAtivo())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Este resíduo não está mais disponível"
            );
        }

        if (residuo.getUsuario().getId().equals(usuarioId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O usuário não pode reservar o próprio resíduo"
            );
        }

        boolean reservaExistente =
                reservaRepository.existsByUsuarioIdAndResiduoIdAndStatus(
                        usuarioId,
                        residuoId,
                        StatusReserva.RESERVADA
                );

        if (reservaExistente) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Este usuário já possui uma reserva ativa para este resíduo"
            );
        }

        boolean residuoIndisponivel =
                reservaRepository.existsByResiduoIdAndStatusIn(
                        residuoId,
                        List.of(
                                StatusReserva.RESERVADA,
                                StatusReserva.COLETADA
                        )
                );

        if (residuoIndisponivel) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Este resíduo já está reservado ou foi coletado"
            );
        }

        verificarLimitesColeta(usuarioId);

        LocalDateTime agora = LocalDateTime.now();

        Reserva reserva = new Reserva();
        reserva.setUsuario(usuario);
        reserva.setResiduo(residuo);
        reserva.setStatus(StatusReserva.RESERVADA);
        reserva.setDataReserva(agora);
        reserva.setDataExpiracao(agora.plusDays(Reserva.DIAS_VALIDADE));

        return reservaRepository.save(reserva);
    }

    @Transactional
    public int expirarVencidas() {

        return reservaRepository.expirarVencidas(
                StatusReserva.RESERVADA,
                StatusReserva.EXPIRADA,
                LocalDateTime.now()
        );
    }

    @Transactional
    public ReservaRecebidaResponse estender(Long id) {

        expirarVencidas();

        Reserva reserva = reservaRepository.buscarPorIdComBloqueio(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reserva não encontrada"
                ));

        Long donoResiduoId = reserva.getResiduo().getUsuario().getId();

        if (!ehAdmin() && !donoResiduoId.equals(usuarioAutenticadoId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Somente o dono do resíduo ou um administrador pode estender a reserva"
            );
        }

        if (reserva.getStatus() != StatusReserva.RESERVADA) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Só é possível estender uma reserva ativa"
            );
        }

        reserva.setDataExpiracao(
                reserva.getDataExpiracao().plusDays(Reserva.DIAS_VALIDADE)
        );

        return ReservaRecebidaResponse.de(reservaRepository.save(reserva));
    }

    @SomenteAdmin
    public List<Reserva> listar() {

        return reservaRepository.findAll();
    }

    @Transactional
    public PaginaResponse<Reserva> listarMinhasReservas(StatusReserva status, Pageable pageable) {

        Long usuarioId = usuarioAutenticadoId();

        expirarVencidas();

        Pageable pagina = Paginas.ordenado(pageable,
                Sort.by(Sort.Direction.DESC, "dataReserva").and(Sort.by(Sort.Direction.DESC, "id")));
        return PaginaResponse.de(status == null
                ? reservaRepository.findByUsuarioId(usuarioId, pagina)
                : reservaRepository.findByUsuarioIdAndStatus(usuarioId, status, pagina));
    }

    @Transactional
    public Map<String, Long> resumoMinhasReservas() {
        Long usuarioId = usuarioAutenticadoId();
        expirarVencidas();
        Map<String, Long> resumo = new LinkedHashMap<>();
        resumo.put("TODAS", 0L);
        for (StatusReserva s : StatusReserva.values()) {
            resumo.put(s.name(), 0L);
        }
        for (Object[] linha : reservaRepository.contarPorStatusDoUsuario(usuarioId)) {
            long total = ((Number) linha[1]).longValue();
            resumo.put(((StatusReserva) linha[0]).name(), total);
            resumo.merge("TODAS", total, Long::sum);
        }
        return resumo;
    }

    @Transactional
    public List<ReservaRecebidaResponse> listarRecebidas(Collection<Long> residuoIds) {

        expirarVencidas();

        List<StatusReserva> status = List.of(StatusReserva.RESERVADA, StatusReserva.COLETADA);
        Long usuarioId = usuarioAutenticadoId();
        List<Reserva> reservas = residuoIds == null
                ? reservaRepository.findByResiduoUsuarioIdAndStatusInOrderByDataReservaDesc(usuarioId, status)
                : residuoIds.isEmpty() ? List.of()
                : reservaRepository.findByResiduoUsuarioIdAndResiduoIdInAndStatusIn(usuarioId, residuoIds, status);
        return reservas
                .stream()
                .map(ReservaRecebidaResponse::de)
                .toList();
    }

    public Reserva buscarPorId(Long id) {

        Reserva reserva = reservaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reserva não encontrada"
                ));

        exigirProprietarioOuAdmin(reserva);

        return reserva;
    }

    @Transactional
    public Reserva atualizar(Long id, StatusReserva novoStatus) {

        if (novoStatus == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O novo status é obrigatório"
            );
        }

        expirarVencidas();

        Reserva reserva = reservaRepository.buscarPorIdComBloqueio(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reserva não encontrada"
                ));

        if (reserva.getStatus() != StatusReserva.RESERVADA) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Não é possível alterar uma reserva cancelada, coletada ou expirada"
            );
        }

        Long usuarioId = usuarioAutenticadoId();
        boolean admin = ehAdmin();

        if (novoStatus == StatusReserva.CANCELADA) {

            Long donoReservaId = reserva.getUsuario().getId();

            if (!admin && !donoReservaId.equals(usuarioId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Somente quem fez a reserva ou um administrador pode cancelá-la"
                );
            }

        } else if (novoStatus == StatusReserva.COLETADA) {

            Long donoResiduoId = reserva.getResiduo()
                    .getUsuario()
                    .getId();

            if (!admin && !donoResiduoId.equals(usuarioId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Somente o dono do resíduo ou um administrador pode confirmar a coleta"
                );
            }

        } else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Status inválido. Use CANCELADA ou COLETADA"
            );
        }

        reserva.setStatus(novoStatus);
        if (novoStatus == StatusReserva.COLETADA) {
            reserva.setDataColeta(LocalDateTime.now());
        }

        return reservaRepository.save(reserva);
    }


    @Transactional
    public void excluir(Long id) {

        expirarVencidas();

        Reserva reserva = buscarPorId(id);

        if (reserva.getStatus() == StatusReserva.COLETADA) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Não é possível cancelar uma reserva já coletada"
            );
        }

        if (reserva.getStatus() == StatusReserva.EXPIRADA) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Esta reserva já expirou"
            );
        }

        if (reserva.getStatus() == StatusReserva.CANCELADA) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Esta reserva já está cancelada"
            );
        }

        reserva.setStatus(StatusReserva.CANCELADA);
        reservaRepository.save(reserva);
    }

    private void verificarLimitesColeta(Long usuarioId) {

        Assinatura assinatura = assinaturaRepository
                .findByUsuarioIdAndStatus(
                        usuarioId,
                        StatusAssinatura.ATIVA
                )
                .orElse(null);

        if (assinatura != null
                && assinatura.getDataFim() != null
                && !LocalDate.now().isBefore(assinatura.getDataFim())) {

            assinatura.setStatus(StatusAssinatura.EXPIRADA);
            assinaturaRepository.save(assinatura);
        }

        Integer limiteMensal = 4;
        Integer limiteSemanal = 1;

        if (assinatura != null
                && assinatura.getDataFim() != null
                && LocalDate.now().isBefore(assinatura.getDataFim())) {

            Plano plano = assinatura.getPlano();

            if (!Boolean.TRUE.equals(plano.getAtivo())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "O plano da assinatura está inativo"
                );
            }

            limiteMensal = plano.getLimiteColetasMes();
            limiteSemanal = plano.getLimiteColetasSemana();
        }

        List<StatusReserva> statusValidos = List.of(
                StatusReserva.RESERVADA,
                StatusReserva.COLETADA
        );

        LocalDate hoje = LocalDate.now();

        LocalDateTime inicioMes =
                hoje.withDayOfMonth(1).atStartOfDay();

        LocalDateTime fimMes =
                hoje.withDayOfMonth(1)
                        .plusMonths(1)
                        .atStartOfDay();

        LocalDate inicioSemana = hoje.with(
                TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
        );

        LocalDateTime inicioSemanaData =
                inicioSemana.atStartOfDay();

        LocalDateTime fimSemanaData =
                inicioSemana.plusWeeks(1).atStartOfDay();

        if (limiteMensal != null) {

            long coletasMes = reservaRepository
                    .countByUsuarioIdAndStatusInAndDataReservaGreaterThanEqualAndDataReservaLessThan(
                            usuarioId,
                            statusValidos,
                            inicioMes,
                            fimMes
                    );

            if (coletasMes >= limiteMensal) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Limite mensal de coletas atingido"
                );
            }
        }

        if (limiteSemanal != null) {

            long coletasSemana = reservaRepository
                    .countByUsuarioIdAndStatusInAndDataReservaGreaterThanEqualAndDataReservaLessThan(
                            usuarioId,
                            statusValidos,
                            inicioSemanaData,
                            fimSemanaData
                    );

            if (coletasSemana >= limiteSemanal) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Limite semanal de coletas atingido"
                );
            }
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

    private Long usuarioAutenticadoId() {
        return Long.valueOf(obterJwt().getSubject());
    }

    private boolean ehAdmin() {
        return "ADMIN".equals(
                obterJwt().getClaimAsString("perfil")
        );
    }

    private void exigirProprietarioOuAdmin(Reserva reserva) {

        if (!ehAdmin() &&
                !reserva.getUsuario().getId()
                        .equals(usuarioAutenticadoId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Você não tem permissão para acessar esta reserva"
            );
        }
    }
}
