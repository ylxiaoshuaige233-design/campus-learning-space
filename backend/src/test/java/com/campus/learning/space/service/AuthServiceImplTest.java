package com.campus.learning.space.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.campus.learning.space.common.JwtTokenProvider;
import com.campus.learning.space.common.ResultCode;
import com.campus.learning.space.dto.LoginRequest;
import com.campus.learning.space.entity.SysRole;
import com.campus.learning.space.entity.SysUser;
import com.campus.learning.space.exception.BusinessException;
import com.campus.learning.space.mapper.SysPermissionMapper;
import com.campus.learning.space.mapper.SysRoleMapper;
import com.campus.learning.space.mapper.SysUserMapper;
import com.campus.learning.space.service.impl.AuthServiceImpl;
import com.campus.learning.space.vo.LoginVo;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 登录逻辑单元测试。不连数据库，用 Mock 覆盖 5 种场景。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String RAW_PASSWORD = "123456";
    private static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private SysRoleMapper sysRoleMapper;
    @Mock
    private SysPermissionMapper sysPermissionMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AuthServiceImpl authService;

    private SysUser user(String status) {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("student1");
        user.setPasswordHash(HASH);
        user.setRealName("李同学");
        user.setUserNo("S20260001");
        user.setPhone("13800000002");
        user.setRoleId(2L);
        user.setStatus(status);
        return user;
    }

    private SysRole role() {
        SysRole role = new SysRole();
        role.setId(2L);
        role.setRoleCode("STUDENT");
        role.setRoleName("学生");
        return role;
    }

    private LoginRequest request(String username, String password) {
        LoginRequest request = new LoginRequest();
        request.setUsername(username);
        request.setPassword(password);
        return request;
    }

    @Test
    @DisplayName("正确账号 + 正确密码：返回用户信息、角色和权限")
    void loginSuccess() {
        when(sysUserMapper.selectOne(ArgumentMatchers.<Wrapper<SysUser>>any())).thenReturn(user("ENABLED"));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(sysRoleMapper.selectById(2L)).thenReturn(role());
        when(sysPermissionMapper.selectPermCodesByRoleId(2L)).thenReturn(List.of("seat:reserve", "seat:checkin"));
        when(jwtTokenProvider.createToken(1L, "student1", "STUDENT")).thenReturn("jwt-token");
        when(jwtTokenProvider.getExpiresInSeconds()).thenReturn(7200L);

        LoginVo vo = authService.login(request("student1", RAW_PASSWORD));

        assertNotNull(vo.getToken());
        assertEquals("Bearer", vo.getTokenType());
        assertEquals(7200L, vo.getExpiresIn());
        assertEquals("student1", vo.getUser().getUsername());
        assertEquals("李同学", vo.getUser().getRealName());
        assertEquals("STUDENT", vo.getUser().getRoleCode());
        assertEquals("学生", vo.getUser().getRoleName());
        assertEquals(2, vo.getUser().getPermissions().size());
    }

    @Test
    @DisplayName("密码错误：返回 401，不区分账号是否存在")
    void loginWrongPassword() {
        when(sysUserMapper.selectOne(ArgumentMatchers.<Wrapper<SysUser>>any())).thenReturn(user("ENABLED"));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login(request("student1", "wrong-password")));

        assertEquals(ResultCode.UNAUTHORIZED.getCode(), ex.getCode());
        assertEquals("用户名或密码错误", ex.getMessage());
    }

    @Test
    @DisplayName("账号不存在：返回 401，提示与密码错误一致")
    void loginUserNotFound() {
        when(sysUserMapper.selectOne(ArgumentMatchers.<Wrapper<SysUser>>any())).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login(request("nobody", RAW_PASSWORD)));

        assertEquals(ResultCode.UNAUTHORIZED.getCode(), ex.getCode());
        assertEquals("用户名或密码错误", ex.getMessage());
    }

    @Test
    @DisplayName("账号已停用：密码正确也拒绝，返回 403")
    void loginDisabledUser() {
        when(sysUserMapper.selectOne(ArgumentMatchers.<Wrapper<SysUser>>any())).thenReturn(user("DISABLED"));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login(request("student1", RAW_PASSWORD)));

        assertEquals(ResultCode.FORBIDDEN.getCode(), ex.getCode());
        assertEquals("账号已停用，请联系管理员", ex.getMessage());
    }

    @Test
    @DisplayName("角色数据缺失：返回 500，不签发令牌")
    void loginRoleMissing() {
        when(sysUserMapper.selectOne(ArgumentMatchers.<Wrapper<SysUser>>any())).thenReturn(user("ENABLED"));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
        when(sysRoleMapper.selectById(anyLong())).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login(request("student1", RAW_PASSWORD)));

        assertEquals(ResultCode.INTERNAL_ERROR.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("返回值序列化后不含任何密码字段")
    void responseContainsNoPassword() throws Exception {
        when(sysUserMapper.selectOne(ArgumentMatchers.<Wrapper<SysUser>>any())).thenReturn(user("ENABLED"));
        when(passwordEncoder.matches(RAW_PASSWORD, HASH)).thenReturn(true);
        when(sysRoleMapper.selectById(2L)).thenReturn(role());
        when(sysPermissionMapper.selectPermCodesByRoleId(2L)).thenReturn(List.of());
        when(jwtTokenProvider.createToken(anyLong(), anyString(), anyString())).thenReturn("jwt-token");
        when(jwtTokenProvider.getExpiresInSeconds()).thenReturn(7200L);

        LoginVo vo = authService.login(request("student1", RAW_PASSWORD));
        String json = new ObjectMapper().writeValueAsString(vo).toLowerCase();

        assertFalse(json.contains("password"));
        assertFalse(json.contains(HASH.toLowerCase()));
    }
}
