package com.aed.sortie.controller;

import com.aed.common.web.ApiResponse;
import com.aed.sortie.entity.FlightSortieEntity;
import com.aed.sortie.service.SortieDomainService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/sorties")
public class SortieController {
    private final SortieDomainService sortieDomainService;

    public SortieController(SortieDomainService sortieDomainService) {
        this.sortieDomainService = sortieDomainService;
    }

    /**
     * 查询架次列表（sortie:query）。
     */
    @PreAuthorize("hasAuthority('sortie:query')")
    @GetMapping
    public ApiResponse<List<FlightSortieEntity>> list() {
        return ApiResponse.ok(sortieDomainService.listSorties());
    }

    /**
     * 新建架次（sortie:add）。
     */
    @PreAuthorize("hasAuthority('sortie:add')")
    @PostMapping
    public ApiResponse<FlightSortieEntity> create(@RequestBody FlightSortieEntity sortie) {
        return ApiResponse.ok(sortieDomainService.createSortie(sortie));
    }

    /**
     * 更新架次状态（sortie:status）。
     */
    @PreAuthorize("hasAuthority('sortie:status')")
    @PostMapping("/{id}/status")
    public ApiResponse<FlightSortieEntity> updateStatus(@PathVariable String id, @RequestBody Map<String, String> request) {
        return ApiResponse.ok(sortieDomainService.updateStatus(id, request.get("status")));
    }
}
