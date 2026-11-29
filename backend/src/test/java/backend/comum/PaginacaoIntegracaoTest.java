package backend.comum;

import backend.admin.dto.ResiduoAdminResponse;
import backend.reservas.model.Reserva;
import backend.reservas.model.Reserva.StatusReserva;
import backend.reservas.repository.ReservaRepository;
import backend.reservas.service.ReservaService;
import backend.residuos.dto.ResiduoDisponibilidadeResponse;
import backend.residuos.model.Residuo;
import backend.residuos.repository.ResiduoRepository;
import backend.residuos.service.ResiduoService;
import backend.usuarios.model.Perfil;
import backend.usuarios.model.Usuario;
import backend.usuarios.repository.UsuarioRepository;
import backend.usuarios.service.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class PaginacaoIntegracaoTest {

    @Autowired ResiduoService residuoService;
    @Autowired UsuarioService usuarioService;
    @Autowired ReservaService reservaService;
    @Autowired UsuarioRepository usuarios;
    @Autowired ResiduoRepository residuos;
    @Autowired ReservaRepository reservas;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private Usuario dono;
    private Usuario inativo;
    private Usuario coletor;

    @BeforeEach
    void preparar() {
        dono = usuario("Dono Teste Paginação", "dono-pag@teste.com", true);
        inativo = usuario("Conta Desativada", "inativo-pag@teste.com", false);
        coletor = usuario("Coletor Teste", "coletor-pag@teste.com", true);
    }

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void feedPaginaETotalizaSoOsResiduosFiltrados() {
        for (int i = 1; i <= 7; i++) residuo(dono, "ZZTeste item " + i, "Centro", LocalDateTime.now().minusDays(10 - i));
        residuo(inativo, "ZZTeste de conta inativa", "Centro");

        var p0 = residuoService.listarFeed(null, false, "zzteste", null, false, PageRequest.of(0, 3));
        var p2 = residuoService.listarFeed(null, false, "zzteste", null, false, PageRequest.of(2, 3));

        assertThat(p0.totalItens()).isEqualTo(7);
        assertThat(p0.totalPaginas()).isEqualTo(3);
        assertThat(p0.itens()).hasSize(3);
        assertThat(p0.itens().getFirst().residuo().getNome()).isEqualTo("ZZTeste item 7");
        assertThat(p2.itens()).extracting(i -> i.residuo().getNome()).containsExactly("ZZTeste item 1");
    }

    @Test
    void buscaIgnoraAcentosEMaiusculas() {
        residuo(dono, "ZZPapelão Grosso", "Centro");

        var pagina = residuoService.listarFeed(null, false, "zzpapelao", null, false, PageRequest.of(0, 10));

        assertThat(pagina.itens()).extracting(i -> i.residuo().getNome()).containsExactly("ZZPapelão Grosso");
    }

    @Test
    void somenteDisponiveisDeixaDeForaReservadosEColetados() {
        Residuo livre = residuo(dono, "ZZSit livre", "Centro");
        Residuo reservado = residuo(dono, "ZZSit reservado", "Centro");
        Residuo coletado = residuo(dono, "ZZSit coletado", "Centro");
        Residuo expirado = residuo(dono, "ZZSit expirado", "Centro");
        reserva(reservado, StatusReserva.RESERVADA);
        reserva(coletado, StatusReserva.COLETADA);
        reserva(expirado, StatusReserva.EXPIRADA);

        var pagina = residuoService.listarFeed(null, false, "zzsit", null, true, PageRequest.of(0, 10));

        assertThat(pagina.itens()).extracting(i -> i.residuo().getId())
                .containsExactlyInAnyOrder(livre.getId(), expirado.getId());
    }

    @Test
    void priorizaARegiaoEscolhidaEContaCertoComOrdenacao() {
        residuo(dono, "ZZReg aldeota 2", "aldeota", LocalDateTime.now().minusDays(1));
        residuo(dono, "ZZReg outra 1", "Benfica", LocalDateTime.now().minusDays(9));
        residuo(dono, "ZZReg aldeota 1", "Aldeota", LocalDateTime.now().minusDays(5));
        residuo(dono, "ZZReg outra 2", "Centro", LocalDateTime.now().minusDays(2));

        var pagina = residuoService.listarFeed("Aldeota", true, "zzreg", null, false, PageRequest.of(0, 10));

        assertThat(pagina.totalItens()).isEqualTo(4);
        assertThat(pagina.itens()).extracting(i -> i.residuo().getNome())
                .containsExactly("ZZReg aldeota 2", "ZZReg aldeota 1", "ZZReg outra 2", "ZZReg outra 1");
    }

    @Test
    void adminFiltraPorSituacaoEVeContasInativas() {
        autenticarComoAdmin();
        Residuo coletado = residuo(inativo, "ZZAdm coletado", "Centro");
        residuo(dono, "ZZAdm livre", "Centro");
        reserva(coletado, StatusReserva.COLETADA);

        var pagina = residuoService.buscarResiduosAdmin("zzadm", null, "COLETADO", PageRequest.of(0, 10));

        assertThat(pagina.itens()).extracting(ResiduoAdminResponse::nome).containsExactly("ZZAdm coletado");
        assertThat(pagina.itens().getFirst().usuarioNome()).isEqualTo("Conta Desativada");
        assertThat(pagina.itens().getFirst().status()).isEqualTo("COLETADO");
    }

    @Test
    void adminBuscaUsuariosSemAcentoEFiltraPorAtivo() {
        autenticarComoAdmin();

        var ativos = usuarioService.buscarUsuariosAdmin("paginacao", null, true, PageRequest.of(0, 10));
        var inativos = usuarioService.buscarUsuariosAdmin("conta desativada", null, false, PageRequest.of(0, 10));

        assertThat(ativos.getContent()).extracting(Usuario::getEmail).containsExactly("dono-pag@teste.com");
        assertThat(inativos.getContent()).extracting(Usuario::getEmail).containsExactly("inativo-pag@teste.com");
    }

    @Test
    void minhasReservasPaginaEContaPorStatus() {
        autenticarComo(coletor, "USUARIO");
        for (int i = 0; i < 3; i++) reserva(residuo(dono, "ZZRes " + i, "Centro"), StatusReserva.COLETADA);
        reserva(residuo(dono, "ZZRes cancelada", "Centro"), StatusReserva.CANCELADA);

        var coletadas = reservaService.listarMinhasReservas(StatusReserva.COLETADA, PageRequest.of(0, 2));
        var resumo = reservaService.resumoMinhasReservas();

        assertThat(coletadas.totalItens()).isEqualTo(3);
        assertThat(coletadas.itens()).hasSize(2).allMatch(r -> r.getStatus() == StatusReserva.COLETADA);
        assertThat(resumo).containsEntry("TODAS", 4L).containsEntry("COLETADA", 3L)
                .containsEntry("CANCELADA", 1L).containsEntry("RESERVADA", 0L);
    }

    @Test
    void meusResiduosTrazSoOsDoUsuario() {
        autenticarComo(dono, "USUARIO");
        residuo(dono, "ZZMeu 1", "Centro");
        residuo(coletor, "ZZDe outro", "Centro");

        var pagina = residuoService.listarMeus(PageRequest.of(0, 50));

        assertThat(pagina.itens()).extracting(ResiduoDisponibilidadeResponse::residuo)
                .allMatch(r -> r.getUsuario().getId().equals(dono.getId()));
        assertThat(pagina.itens()).extracting(i -> i.residuo().getNome()).contains("ZZMeu 1");
    }

    private Usuario usuario(String nome, String email, boolean ativo) {
        Usuario u = new Usuario();
        u.setNome(nome);
        u.setEmail(email);
        u.setSenha("x");
        u.setPerfil(Perfil.USUARIO);
        u.setAtivo(ativo);
        return usuarios.save(u);
    }

    private Residuo residuo(Usuario de, String nome, String regiao) {
        return residuo(de, nome, regiao, null);
    }

    private Residuo residuo(Usuario de, String nome, String regiao, LocalDateTime cadastro) {
        Residuo r = new Residuo();
        r.setNome(nome);
        r.setDescricao("teste");
        r.setCategoria("Reciclável");
        r.setQuantidade(BigDecimal.ONE);
        r.setUnidadeMedida("kg");
        r.setRegiao(regiao);
        r.setEnderecoColeta("Rua Teste");
        r.setUsuario(de);
        Residuo salvo = residuos.saveAndFlush(r);
        if (cadastro != null) {
            jdbc.update("UPDATE residuos SET data_cadastro = ? WHERE id = ?", cadastro, salvo.getId());
        }
        return salvo;
    }

    private void reserva(Residuo residuo, StatusReserva status) {
        Reserva r = new Reserva();
        r.setResiduo(residuo);
        r.setUsuario(coletor);
        r.setStatus(status);
        r.setDataReserva(LocalDateTime.now().minusDays(1));
        r.setDataExpiracao(LocalDateTime.now().plusDays(6));
        reservas.saveAndFlush(r);
    }

    private void autenticarComoAdmin() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("0").claim("perfil", "ADMIN").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    private void autenticarComo(Usuario u, String perfil) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none")
                .subject(String.valueOf(u.getId())).claim("perfil", perfil).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
