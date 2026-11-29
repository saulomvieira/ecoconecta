package backend.admin.controller;

import backend.admin.dto.AtividadeRecenteResponse;
import backend.admin.dto.DashboardResponse;
import backend.admin.dto.ResiduoMensalResponse;
import backend.admin.service.DashboardService;
import backend.aop.SomenteAdmin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin")
@SomenteAdmin
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    public DashboardResponse obterDashboard() {
        return dashboardService.obterEstatisticas();
    }

    @GetMapping("/dashboard/residuos-mensais")
    public List<ResiduoMensalResponse> listarResiduosMensais() {
        return dashboardService.listarResiduosPorMes();
    }

    @GetMapping("/dashboard/atividades-recentes")
    public List<AtividadeRecenteResponse> listarAtividadesRecentes() {
        return dashboardService.listarAtividadesRecentes();
    }
}
