package com.campus.learning.space.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.learning.space.common.JwtTokenProvider;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.dto.LoginRequest;
import com.campus.learning.space.entity.SysRole;
import com.campus.learning.space.entity.SysUser;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.SysPermissionMapper;
import com.campus.learning.space.mapper.SysRoleMapper;
import com.campus.learning.space.mapper.SysUserMapper;
import com.campus.learning.space.service.AuthService;
import com.campus.learning.space.vo.LoginUserVo;
import com.campus.learning.space.vo.LoginVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 登录实现。
 *
 * 涉及表：sys_user（账号）、sys_role（角色）、sys_permission + sys_role_permission（权限）。
 * 登录失败不区分“账号不存在”和“密码错误”，避免暴露账号是否存在。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    /** sys_user.status 允许登录的取值 */
    private static final String STATUS_ENABLED = "ENABLED";

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysPermissionMapper sysPermissionMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public LoginVo login(LoginRequest request) {
        SysUser user = sysUserMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, request.getUsername()));

        // 账号不存在与密码错误返回同一提示，防止被用来枚举账号
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("登录失败：账号或密码错误, username={}", request.getUsername());
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }

        if (!STATUS_ENABLED.equals(user.getStatus())) {
            log.warn("登录失败：账号已停用, userId={}, username={}", user.getId(), user.getUsername());
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已停用，请联系管理员");
        }

        SysRole role = sysRoleMapper.selectById(user.getRoleId());
        if (role == null) {
            log.error("登录失败：角色数据缺失, userId={}, roleId={}", user.getId(), user.getRoleId());
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "账号角色数据异常，请联系管理员");
        }

        List<String> permissions = sysPermissionMapper.selectPermCodesByRoleId(role.getId());
        String token = jwtTokenProvider.createToken(user.getId(), user.getUsername(), role.getRoleCode());

        LoginUserVo userVo = toLoginUserVo(user, role, permissions);

        LoginVo vo = new LoginVo();
        vo.setToken(token);
        vo.setTokenType("Bearer");
        vo.setExpiresIn(jwtTokenProvider.getExpiresInSeconds());
        vo.setUser(userVo);

        log.info("登录成功: userId={}, username={}, role={}", user.getId(), user.getUsername(), role.getRoleCode());
        return vo;
    }

    @Override
    public LoginUserVo getCurrentUser(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            log.warn("查询当前用户失败：账号不存在, userId={}", userId);
            throw new BusinessException(ResultCode.UNAUTHORIZED, "账号不存在，请重新登录");
        }
        if (!STATUS_ENABLED.equals(user.getStatus())) {
            log.warn("查询当前用户失败：账号已停用, userId={}", userId);
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已停用，请联系管理员");
        }

        SysRole role = sysRoleMapper.selectById(user.getRoleId());
        if (role == null) {
            log.error("查询当前用户失败：角色数据缺失, userId={}, roleId={}", user.getId(), user.getRoleId());
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "账号角色数据异常，请联系管理员");
        }

        List<String> permissions = sysPermissionMapper.selectPermCodesByRoleId(role.getId());
        return toLoginUserVo(user, role, permissions);
    }

    /**
     * 组装对外展示的用户信息，passwordHash 不进入返回对象。
     */
    private LoginUserVo toLoginUserVo(SysUser user, SysRole role, List<String> permissions) {
        LoginUserVo userVo = new LoginUserVo();
        userVo.setId(user.getId());
        userVo.setUsername(user.getUsername());
        userVo.setRealName(user.getRealName());
        userVo.setUserNo(user.getUserNo());
        userVo.setPhone(user.getPhone());
        userVo.setRoleCode(role.getRoleCode());
        userVo.setRoleName(role.getRoleName());
        userVo.setPermissions(permissions);
        return userVo;
    }
}
