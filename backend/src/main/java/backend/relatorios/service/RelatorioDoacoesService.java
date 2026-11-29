package backend.relatorios.service;

import backend.reservas.model.Reserva;
import backend.reservas.model.Reserva.StatusReserva;
import backend.reservas.repository.ReservaRepository;
import backend.reservas.service.ReservaService;
import backend.residuos.dto.ResiduoDisponibilidadeResponse;
import backend.residuos.model.Residuo;
import backend.residuos.repository.ResiduoRepository;
import backend.residuos.service.ResiduoService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class RelatorioDoacoesService {

    public enum Tipo { CADASTRADAS, COLETADAS }

    public enum Agrupamento { MES, ANO }

    public record ArquivoCsv(String nome, byte[] conteudo) {}

    private static final String[] MESES = {
            "jan", "fev", "mar", "abr", "mai", "jun",
            "jul", "ago", "set", "out", "nov", "dez"};
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String SITUACAO_COLETADA = "COLETADO";

    private final ResiduoRepository residuos;
    private final ReservaRepository reservas;
    private final ResiduoService residuoService;
    private final ReservaService reservaService;

    public RelatorioDoacoesService(ResiduoRepository residuos, ReservaRepository reservas,
            ResiduoService residuoService, ReservaService reservaService) {
        this.residuos = residuos;
        this.reservas = reservas;
        this.residuoService = residuoService;
        this.reservaService = reservaService;
    }

    private record Item(LocalDateTime data, Residuo residuo, String situacao,
            LocalDateTime dataColeta, String pessoa, String telefone) {}

    @Transactional
    public ArquivoCsv gerar(Tipo tipo, Agrupamento agrupamento, Integer ano) {
        Long usuarioId = usuarioAutenticadoId();
        int anoAtual = LocalDateTime.now().getYear();
        int anoEscolhido = ano != null ? ano : anoAtual;
        if (anoEscolhido < 2000 || anoEscolhido > anoAtual + 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ano inválido");
        }

        reservaService.expirarVencidas();
        List<Item> itens = tipo == Tipo.CADASTRADAS ? cadastradas(usuarioId) : coletadas(usuarioId);
        if (agrupamento == Agrupamento.MES) {
            itens = itens.stream().filter(i -> i.data().getYear() == anoEscolhido).toList();
        }
        itens = itens.stream().sorted(Comparator.comparing(Item::data).reversed()).toList();

        String titulo = tipo == Tipo.CADASTRADAS ? "Doações que cadastrei" : "Doações que coletei";
        String recorte = agrupamento == Agrupamento.MES ? "Por mês de " + anoEscolhido : "Por ano";

        StringBuilder csv = new StringBuilder("﻿");
        linha(csv, "Relatório EcoConecta", titulo);
        linha(csv, "Agrupamento", recorte);
        linha(csv, "Gerado em", LocalDateTime.now().format(DATA_HORA));
        csv.append("\r\n");

        linha(csv, "Período", tipo == Tipo.CADASTRADAS ? "Cadastradas" : "Coletadas");
        Map<String, Long> contagem = contar(itens, agrupamento, anoEscolhido, anoAtual);
        contagem.forEach((periodo, total) -> linha(csv, periodo, String.valueOf(total)));
        linha(csv, "Total", String.valueOf(itens.size()));
        csv.append("\r\n");

        if (tipo == Tipo.CADASTRADAS) {
            linha(csv, "Data do cadastro", "Resíduo", "Categoria", "Quantidade", "Unidade", "Região",
                    "Situação", "Data da coleta", "Coletado por", "Telefone de quem coletou");
            for (Item item : itens) {
                Residuo r = item.residuo();
                linha(csv, item.data().format(DATA), r.getNome(), r.getCategoria(),
                        quantidade(r.getQuantidade()), r.getUnidadeMedida(), r.getRegiao(), item.situacao(),
                        item.dataColeta() == null ? "" : item.dataColeta().format(DATA),
                        item.pessoa(), telefone(item.telefone()));
            }
        } else {
            linha(csv, "Data da coleta", "Resíduo", "Categoria", "Quantidade", "Unidade", "Região",
                    "Situação", "Doado por");
            for (Item item : itens) {
                Residuo r = item.residuo();
                linha(csv, item.data().format(DATA), r.getNome(), r.getCategoria(),
                        quantidade(r.getQuantidade()), r.getUnidadeMedida(), r.getRegiao(), item.situacao(),
                        item.pessoa());
            }
        }

        String nome = "doacoes-" + tipo.name().toLowerCase() + "-"
                + (agrupamento == Agrupamento.MES ? String.valueOf(anoEscolhido) : "por-ano") + ".csv";
        return new ArquivoCsv(nome, csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private List<Item> cadastradas(Long usuarioId) {
        List<Residuo> meus = residuos.findByUsuarioId(usuarioId).stream()
                .filter(r -> r.getDataCadastro() != null)
                .toList();
        Map<Long, Reserva> coletaPorResiduo = new HashMap<>();
        if (!meus.isEmpty()) {
            reservas.findByResiduoIdInAndStatusIn(
                            meus.stream().map(Residuo::getId).toList(),
                            List.of(StatusReserva.COLETADA))
                    .forEach(c -> coletaPorResiduo.put(c.getResiduo().getId(), c));
        }

        List<Item> itens = new ArrayList<>();
        for (ResiduoDisponibilidadeResponse d : residuoService.comDisponibilidade(meus)) {
            Reserva coleta = coletaPorResiduo.get(d.residuo().getId());
            itens.add(new Item(d.residuo().getDataCadastro(), d.residuo(), situacao(d.status()),
                    coleta == null ? null : dataColeta(coleta),
                    coleta == null ? "" : coleta.getUsuario().getNome(),
                    coleta == null ? null : coleta.getUsuario().getTelefone()));
        }
        return itens;
    }

    private List<Item> coletadas(Long usuarioId) {
        return reservas.findByUsuarioIdAndStatus(usuarioId, StatusReserva.COLETADA).stream()
                .map(r -> new Item(dataColeta(r), r.getResiduo(), situacao(SITUACAO_COLETADA),
                        dataColeta(r), r.getResiduo().getUsuario().getNome(), null))
                .toList();
    }

    private static LocalDateTime dataColeta(Reserva r) {
        return r.getDataColeta() != null ? r.getDataColeta() : r.getDataReserva();
    }

    private static Map<String, Long> contar(List<Item> itens, Agrupamento agrupamento,
            int ano, int anoAtual) {
        Map<String, Long> contagem = new LinkedHashMap<>();
        if (agrupamento == Agrupamento.MES) {
            long[] porMes = new long[12];
            itens.forEach(i -> porMes[i.data().getMonthValue() - 1]++);
            for (int m = 0; m < 12; m++) {
                contagem.put(MESES[m] + "/" + ano, porMes[m]);
            }
            return contagem;
        }
        Map<Integer, Long> porAno = new TreeMap<>();
        int primeiro = itens.stream().mapToInt(i -> i.data().getYear()).min().orElse(anoAtual);
        for (int a = Math.min(primeiro, anoAtual); a <= anoAtual; a++) {
            porAno.put(a, 0L);
        }
        itens.forEach(i -> porAno.merge(i.data().getYear(), 1L, Long::sum));
        porAno.forEach((a, total) -> contagem.put(String.valueOf(a), total));
        return contagem;
    }

    private static String situacao(String status) {
        return switch (status) {
            case "COLETADO" -> "Coletado";
            case "RESERVADO" -> "Reservado";
            default -> "Disponível";
        };
    }

    static String telefone(String digitos) {
        if (digitos == null || digitos.isBlank()) return "";
        if (digitos.length() == 11) {
            return "(" + digitos.substring(0, 2) + ") " + digitos.substring(2, 7) + "-" + digitos.substring(7);
        }
        if (digitos.length() == 10) {
            return "(" + digitos.substring(0, 2) + ") " + digitos.substring(2, 6) + "-" + digitos.substring(6);
        }
        return digitos;
    }

    private static String quantidade(BigDecimal valor) {
        return valor == null ? "" : valor.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static void linha(StringBuilder csv, String... campos) {
        for (int i = 0; i < campos.length; i++) {
            if (i > 0) csv.append(';');
            csv.append(escapar(campos[i]));
        }
        csv.append("\r\n");
    }

    static String escapar(String valor) {
        if (valor == null) return "";
        String v = valor;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private static Long usuarioAutenticadoId() {
        if (SecurityContextHolder.getContext().getAuthentication() != null
                && SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof Jwt jwt) {
            return Long.valueOf(jwt.getSubject());
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Autenticação necessária");
    }
}
