package backend.relatorios.controller;

import backend.relatorios.service.RelatorioDoacoesService;
import backend.relatorios.service.RelatorioDoacoesService.Agrupamento;
import backend.relatorios.service.RelatorioDoacoesService.ArquivoCsv;
import backend.relatorios.service.RelatorioDoacoesService.Tipo;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/usuarios/me/relatorio")
public class RelatorioDoacoesController {

    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final RelatorioDoacoesService service;

    public RelatorioDoacoesController(RelatorioDoacoesService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<byte[]> exportar(
            @RequestParam Tipo tipo,
            @RequestParam(defaultValue = "MES") Agrupamento agrupamento,
            @RequestParam(required = false) Integer ano) {

        ArquivoCsv arquivo = service.gerar(tipo, agrupamento, ano);
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(arquivo.nome()).build().toString())
                .body(arquivo.conteudo());
    }
}
