package com.aed.base.user.service;

import com.aed.base.user.entity.UserEntity;
import com.aed.base.user.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class UserDomainService {

    /** BCrypt 哈希前缀（$2a/$2b/$2y + cost），用于区分已哈希与明文密码。 */
    private static final Pattern BCRYPT_PATTERN = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$");

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public UserDomainService(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 查询全部用户列表（响应脱敏 passwordHash）。
     *
     * @return 用户列表
     */
    public List<UserEntity> listUsers() {
        List<UserEntity> users = userMapper.selectList(new LambdaQueryWrapper<UserEntity>()
                .orderByAsc(UserEntity::getCreatedAt));
        users.forEach(user -> user.setPasswordHash(null));
        return users;
    }

    /**
     * 按 ID 查询用户（响应脱敏 passwordHash）。
     *
     * @param id 用户 ID
     * @return 用户实体，不存在返回 null
     */
    public UserEntity getUser(String id) {
        UserEntity user = userMapper.selectById(id);
        if (user != null) {
            user.setPasswordHash(null);
        }
        return user;
    }

    /**
     * 新增用户。passwordHash 携带明文密码，服务端 BCrypt 哈希后入库（已为 BCrypt 值时原样保存）。
     *
     * @param user 用户实体
     * @return 入库后的用户实体（含生成的 id）
     */
    public UserEntity createUser(UserEntity user) {
        String passwordHash = user.getPasswordHash();
        if (isNotBlank(passwordHash) && !BCRYPT_PATTERN.matcher(passwordHash).matches()) {
            user.setPasswordHash(passwordEncoder.encode(passwordHash));
        }
        userMapper.insert(user);
        return user;
    }

    /**
     * 修改用户。id 由路径指定，body 中非空字段覆盖更新；
     * passwordHash 携带新明文密码时重新哈希（已为 BCrypt 值时原样保存，避免双重哈希）。
     *
     * @param id   用户 ID
     * @param user 用户实体（可只含需更新的字段）
     * @return 更新后的用户实体，不存在返回 null
     */
    public UserEntity updateUser(String id, UserEntity user) {
        UserEntity existing = userMapper.selectById(id);
        if (existing == null) {
            return null;
        }
        user.setId(id);
        String passwordHash = user.getPasswordHash();
        if (isNotBlank(passwordHash) && !BCRYPT_PATTERN.matcher(passwordHash).matches()) {
            user.setPasswordHash(passwordEncoder.encode(passwordHash));
        }
        userMapper.updateById(user);
        return userMapper.selectById(id);
    }

    /**
     * 删除用户（物理删除）。
     *
     * @param id 用户 ID
     * @return 是否删除成功
     */
    public boolean deleteUser(String id) {
        return userMapper.deleteById(id) > 0;
    }

    private boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
