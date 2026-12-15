package com.aed.aircraft.controller;

import com.aed.aircraft.entity.SysDictEntity;
import com.aed.aircraft.service.SysDictDomainService;
import com.aed.common.web.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class SysDictController {

    private final SysDictDomainService dictDomainService;

    public SysDictController(SysDictDomainService dictDomainService) {
        this.dictDomainService = dictDomainService;
    }

    /**
     * 查询字典列表。
     */
    @PreAuthorize("hasAuthority('dict:query')")
    @GetMapping("/dicts")
    public ApiResponse<List<SysDictEntity>> listDicts() {
        return ApiResponse.ok(dictDomainService.listDicts());
    }

    /**
     * 按 ID 查询字典项。
     */
    @PreAuthorize("hasAuthority('dict:query')")
    @GetMapping("/dicts/{id}")
    public ApiResponse<SysDictEntity> getDict(@PathVariable("id") String id) {
        return ApiResponse.ok(dictDomainService.getDict(id));
    }

    /**
     * 新建字典项。
     */
    @PreAuthorize("hasAuthority('dict:add')")
    @PostMapping("/dicts")
    public ApiResponse<SysDictEntity> createDict(@RequestBody SysDictEntity dict) {
        try {
            return ApiResponse.ok(dictDomainService.createDict(dict));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 更新字典项。
     */
    @PreAuthorize("hasAuthority('dict:update')")
    @PutMapping("/dicts/{id}")
    public ApiResponse<SysDictEntity> updateDict(@PathVariable("id") String id,
                                                 @RequestBody SysDictEntity dict) {
        try {
            return ApiResponse.ok(dictDomainService.updateDict(id, dict));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删除字典项；被结构部件引用时拒绝删除并在 message 中返回原因。
     */
    @PreAuthorize("hasAuthority('dict:delete')")
    @DeleteMapping("/dicts/{id}")
    public ApiResponse<Void> deleteDict(@PathVariable("id") String id) {
        try {
            dictDomainService.deleteDict(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
