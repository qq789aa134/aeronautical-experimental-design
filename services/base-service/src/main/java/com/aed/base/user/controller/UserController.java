package com.aed.base.user.controller;

import com.aed.base.user.entity.UserEntity;
import com.aed.base.user.service.UserDomainService;
import com.aed.common.web.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/base/user")
public class UserController {

    private final UserDomainService userDomainService;

    public UserController(UserDomainService userDomainService) {
        this.userDomainService = userDomainService;
    }

    /**
     * 查询用户列表（user:query）。响应已脱敏 passwordHash。
     *
     * @return 用户列表
     */
    @PreAuthorize("hasAuthority('user:query')")
    @GetMapping
    public ApiResponse<List<UserEntity>> listUsers() {
        return ApiResponse.ok(userDomainService.listUsers());
    }

    /**
     * 按 ID 查询用户详情（user:query）。响应已脱敏 passwordHash。
     *
     * @param id 用户 ID
     * @return 用户实体
     */
    @PreAuthorize("hasAuthority('user:query')")
    @GetMapping("/{id}")
    public ApiResponse<UserEntity> getUser(@PathVariable("id") String id) {
        UserEntity user = userDomainService.getUser(id);
        if (user == null) {
            return ApiResponse.fail("用户不存在: " + id);
        }
        return ApiResponse.ok(user);
    }

    /**
     * 新增用户（user:add）。passwordHash 携带明文密码，服务端 BCrypt 哈希后入库。
     *
     * @param user 用户实体（passwordHash 存放明文密码）
     * @return 入库后的用户实体
     */
    @PreAuthorize("hasAuthority('user:add')")
    @PostMapping
    public ApiResponse<UserEntity> createUser(@RequestBody UserEntity user) {
        return ApiResponse.ok(userDomainService.createUser(user));
    }

    /**
     * 修改用户（user:update）。passwordHash 携带新明文密码时重新哈希。
     *
     * @param id   用户 ID
     * @param user 用户实体（可只含需更新的字段）
     * @return 更新后的用户实体
     */
    @PreAuthorize("hasAuthority('user:update')")
    @PutMapping("/{id}")
    public ApiResponse<UserEntity> updateUser(@PathVariable("id") String id,
                                              @RequestBody UserEntity user) {
        UserEntity updated = userDomainService.updateUser(id, user);
        if (updated == null) {
            return ApiResponse.fail("用户不存在: " + id);
        }
        return ApiResponse.ok(updated);
    }

    /**
     * 删除用户（user:delete）。
     *
     * @param id 用户 ID
     * @return 无数据
     */
    @PreAuthorize("hasAuthority('user:delete')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteUser(@PathVariable("id") String id) {
        boolean deleted = userDomainService.deleteUser(id);
        if (!deleted) {
            return ApiResponse.fail("用户不存在: " + id);
        }
        return ApiResponse.ok(null);
    }
}
