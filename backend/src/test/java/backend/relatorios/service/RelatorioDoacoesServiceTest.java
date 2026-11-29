package backend.relatorios.service;

import backend.relatorios.service.RelatorioDoacoesService.Agrupamento;
import backend.relatorios.service.RelatorioDoacoesService.ArquivoCsv;
import backend.relatorios.service.RelatorioDoacoesService.Tipo;
import backend.reservas.model.Reserva;
import backend.reservas.model.Reserva.StatusReserva;
import backend.reservas.repository.ReservaRepository;
import backend.reservas.service.ReservaService;
import backend.residuos.dto.ResiduoDisponibilidadeResponse;
import backend.residuos.model.Residuo;
import backend.residuos.repository.ResiduoRepository;
import backend.residuos.service.ResiduoService;
import backend.usuarios.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RelatorioDoacoesServiceTest {

    private static final long USUARIO_ID = 5L;

    private ResiduoRepository residuos;
    private ReservaRepository reservas;
    private ResiduoService residuoService;
    private ReservaService reservaService;
    private RelatorioDoacoesService service;

    @BeforeEach
    void preparar() {
        residuos = mock(ResiduoRepository.class);
        reservas = mock(ReservaRepository.class);
        residuoService = mock(ResiduoService.class);
        reservaService = mock(ReservaService.class);
        service = new RelatorioDoacoesService(residuos, reservas, residuoService, reservaService);

        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none")
                .subject(String.valueOf(USUARIO_ID)).claim("perfil", "USUARIO").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void contaAsCadastradasPorMesDoAnoEscolhido() {
        Residuo jan = residuo(1, "Garrafas PET", LocalDateTime.of(2025, 1, 10, 9, 0));
        Residuo mar1 = residuo(2, "Papelão", LocalDateTime.of(2025, 3, 2, 9, 0));
        Residuo mar2 = residuo(3, "Latas", LocalDateTime.of(2025, 3, 20, 9, 0));
        Residuo outroAno = residuo(4, "Vidro", LocalDateTime.of(2024, 3, 5, 9, 0));
        when(residuos.findByUsuarioId(USUARIO_ID)).thenReturn(List.of(jan, mar1, mar2, outroAno));
        when(residuoService.comDisponibilidade(anyList())).thenReturn(List.of(
                new ResiduoDisponibilidadeResponse(jan, "COLETADO"),
                new ResiduoDisponibilidadeResponse(mar1, "DISPONIVEL"),
                new ResiduoDisponibilidadeResponse(mar2, "RESERVADO"),
                new ResiduoDisponibilidadeResponse(outroAno, "DISPONIVEL")));
        Reserva coletaJan = coleta(jan, LocalDateTime.of(2025, 1, 12, 15, 0));
        coletaJan.setUsuario(pessoa("Beto Coletor", "85999990000"));
        when(reservas.findByResiduoIdInAndStatusIn(anyList(), anyList())).thenReturn(List.of(coletaJan));

        ArquivoCsv csv = service.gerar(Tipo.CADASTRADAS, Agrupamento.MES, 2025);
        String texto = texto(csv);

        assertThat(csv.nome()).isEqualTo("doacoes-cadastradas-2025.csv");
        assertThat(texto).startsWith("﻿");
        assertThat(texto).contains("Período;Cadastradas\r\n");
        assertThat(texto).contains("jan/2025;1\r\n", "fev/2025;0\r\n", "mar/2025;2\r\n", "dez/2025;0\r\n");
        assertThat(texto).contains("Total;3\r\n");
        assertThat(texto).contains("Situação;Data da coleta;Coletado por;Telefone de quem coletou\r\n");
        assertThat(texto).contains(
                "10/01/2025;Garrafas PET;Plástico;2,5;kg;Centro;Coletado;12/01/2025;Beto Coletor;(85) 99999-0000\r\n");
        assertThat(texto).contains("20/03/2025;Latas;Plástico;2,5;kg;Centro;Reservado;;;\r\n");
        assertThat(texto).doesNotContain("Vidro");
        verify(reservaService).expirarVencidas();
    }

    @Test
    void contaAsColetadasPorAnoComAnosZerados() {
        int anoAtual = LocalDateTime.now().getYear();
        Reserva antiga = coleta(residuo(1, "Papelão", null), LocalDateTime.of(anoAtual - 2, 6, 1, 8, 0));
        Reserva recente = coleta(residuo(2, "Latas", null), LocalDateTime.of(anoAtual, 2, 1, 8, 0));
        when(reservas.findByUsuarioIdAndStatus(USUARIO_ID, StatusReserva.COLETADA))
                .thenReturn(List.of(antiga, recente));

        ArquivoCsv csv = service.gerar(Tipo.COLETADAS, Agrupamento.ANO, null);
        String texto = texto(csv);

        assertThat(csv.nome()).isEqualTo("doacoes-coletadas-por-ano.csv");
        assertThat(texto).contains("Período;Coletadas\r\n");
        assertThat(texto).contains((anoAtual - 2) + ";1\r\n", (anoAtual - 1) + ";0\r\n", anoAtual + ";1\r\n");
        assertThat(texto).contains("Total;2\r\n");
        assertThat(texto).contains("Data da coleta;Resíduo;Categoria;Quantidade;Unidade;Região;Situação;Doado por\r\n");
        assertThat(texto).contains(";Coletado;Maria Doadora\r\n");
        assertThat(texto).doesNotContain("85988887777");
    }

    @Test
    void formataOTelefone() {
        assertThat(RelatorioDoacoesService.telefone("85999990000")).isEqualTo("(85) 99999-0000");
        assertThat(RelatorioDoacoesService.telefone("8532221111")).isEqualTo("(85) 3222-1111");
        assertThat(RelatorioDoacoesService.telefone(null)).isEmpty();
    }

    @Test
    void coletaAntigaSemDataDeColetaUsaADataDaReserva() {
        Reserva semData = coleta(residuo(1, "Papelão", null), null);
        semData.setDataReserva(LocalDateTime.of(2025, 8, 15, 10, 0));
        when(reservas.findByUsuarioIdAndStatus(USUARIO_ID, StatusReserva.COLETADA))
                .thenReturn(List.of(semData));

        String texto = texto(service.gerar(Tipo.COLETADAS, Agrupamento.MES, 2025));

        assertThat(texto).contains("ago/2025;1\r\n", "15/08/2025;Papelão");
    }

    @Test
    void protegeCamposComSeparadorAspasOuFormula() {
        assertThat(RelatorioDoacoesService.escapar("Caixas; papel")).isEqualTo("\"Caixas; papel\"");
        assertThat(RelatorioDoacoesService.escapar("Lata \"grande\"")).isEqualTo("\"Lata \"\"grande\"\"\"");
        assertThat(RelatorioDoacoesService.escapar("=HYPERLINK(1)")).isEqualTo("'=HYPERLINK(1)");
        assertThat(RelatorioDoacoesService.escapar(null)).isEmpty();
    }

    @Test
    void anoForaDoIntervaloRetorna400() {
        assertThatThrownBy(() -> service.gerar(Tipo.CADASTRADAS, Agrupamento.MES, 1500))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private static String texto(ArquivoCsv csv) {
        return new String(csv.conteudo(), StandardCharsets.UTF_8);
    }

    private static Residuo residuo(long id, String nome, LocalDateTime cadastro) {
        Residuo r = new Residuo();
        r.setId(id);
        r.setNome(nome);
        r.setCategoria("Plástico");
        r.setQuantidade(new BigDecimal("2.50"));
        r.setUnidadeMedida("kg");
        r.setRegiao("Centro");
        r.setDataCadastro(cadastro);
        r.setUsuario(pessoa("Maria Doadora", "85988887777"));
        return r;
    }

    private static Usuario pessoa(String nome, String telefone) {
        Usuario u = new Usuario();
        u.setNome(nome);
        u.setTelefone(telefone);
        return u;
    }

    private static Reserva coleta(Residuo residuo, LocalDateTime dataColeta) {
        Reserva r = new Reserva();
        r.setResiduo(residuo);
        r.setStatus(StatusReserva.COLETADA);
        r.setDataReserva(dataColeta != null ? dataColeta.minusDays(2) : null);
        r.setDataColeta(dataColeta);
        return r;
    }
}
