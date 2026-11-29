package backend.residuos.controller;

import backend.comum.PaginaResponse;
import org.springframework.data.domain.Pageable;

import backend.residuos.model.Residuo;
import backend.residuos.service.ResiduoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import backend.residuos.dto.ResiduoDisponibilidadeResponse;

import java.util.List;

@RestController
@RequestMapping("/residuos")
public class ResiduoController {

    private final ResiduoService service;

    public ResiduoController(ResiduoService service) {
        this.service = service;
    }

    @PostMapping
    public Residuo cadastrar(@Valid @RequestBody Residuo residuo) {
        return service.cadastrar(residuo);
    }

    @GetMapping
    public List<Residuo> listar() {
        return service.listar();
    }

    @GetMapping("/{id}/disponibilidade")
    public ResiduoDisponibilidadeResponse consultarDisponibilidade(
            @PathVariable Long id) {

        return service.consultarDisponibilidadePublica(id);
    }

    @GetMapping("/meus")
    public PaginaResponse<ResiduoDisponibilidadeResponse> listarMeusResiduos(Pageable pageable) {
        return service.listarMeus(pageable);
    }

    @GetMapping("/filtros")
    public ResiduoService.FiltrosFeed filtrosDoFeed() {
        return service.filtrosDoFeed();
    }

    @GetMapping("/regiao")
    public List<Residuo> listarPorRegiao(
            @RequestParam String nome) {

        return service.listarPorRegiao(nome);
    }

    @GetMapping("/recentes")
    public List<Residuo> listarRecentes() {
        return service.listarRecentes();
    }


    @GetMapping("/{id}")
    public Residuo buscarPorId(@PathVariable Long id) {
        return service.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public Residuo atualizar(
            @PathVariable Long id,
            @Valid @RequestBody Residuo residuo) {
        return service.atualizar(id, residuo);
    }

    @DeleteMapping("/{id}")
    public void excluir(@PathVariable Long id) {
        service.excluir(id);
    }

    @GetMapping("/feed")
    public PaginaResponse<ResiduoDisponibilidadeResponse> listarFeed(
            @RequestParam(required = false) String regiao,
            @RequestParam(defaultValue = "false") boolean priorizarRegiao,
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) String categoria,
            @RequestParam(defaultValue = "false") boolean somenteDisponiveis,
            Pageable pageable) {

        return service.listarFeed(regiao, priorizarRegiao, busca, categoria,
                somenteDisponiveis, pageable);
    }
}
