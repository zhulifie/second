package com.enterprise.scaffold.user.application;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.audit.AuditLog;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.UserContext;
import com.enterprise.scaffold.common.trace.TraceContext;
import com.enterprise.scaffold.user.domain.audit.AuditLogRepository;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.user.SysUser;
import com.enterprise.scaffold.user.domain.user.UserRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class UserApplicationService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuditLogRepository auditLogRepository;
    private final StringRedisTemplate redisTemplate;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UserApplicationService(UserRepository userRepository,
                                  RoleRepository roleRepository,
                                  AuditLogRepository auditLogRepository,
                                  StringRedisTemplate redisTemplate) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.auditLogRepository = auditLogRepository;
        this.redisTemplate = redisTemplate;
    }

    public PageResponse<UserView> page(String usernameLike, int pageNo, int pageSize) {
        long total = userRepository.count(usernameLike);
        List<SysUser> users = userRepository.page(usernameLike, pageNo, pageSize);
        List<UserView> records = new ArrayList<UserView>();
        for (SysUser user : users) {
            records.add(toView(user));
        }
        return PageResponse.of(total, pageNo, pageSize, records);
    }

    public UserView getById(Long id) {
        LoginUser current = UserContext.require();
        // 水平越权：普通用户只能看自己
        if (!current.isSuperAdmin() && !current.getUserId().equals(id)) {
            throw new BizException(ErrorCode.HORIZONTAL_FORBIDDEN);
        }
        String cacheKey = cacheKey(id);
        // 缓存示例
        String cached = redisTemplate.opsForValue().get(cacheKey);
        SysUser user = userRepository.findById(id).orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "用户不存在"));
        if (cached == null) {
            redisTemplate.opsForValue().set(cacheKey, String.valueOf(user.getId()), 10, TimeUnit.MINUTES);
        }
        return toView(user);
    }

    public UserView create(String username, String password, String nickname, String mobile, String email, List<Long> roleIds) {
        if (userRepository.findByUsername(username).isPresent()) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setNickname(nickname);
        user.setMobile(mobile);
        user.setEmail(email);
        user.setStatus(1);
        user.setSuperAdmin(false);
        user.setCreatedTime(LocalDateTime.now());
        user.setUpdatedTime(LocalDateTime.now());
        userRepository.save(user);
        roleRepository.replaceUserRoles(user.getId(), roleIds);
        audit("USER_CREATE", "创建用户 " + username);
        return toView(user);
    }

    public UserView updateProfile(Long id, String nickname, String mobile, String email) {
        LoginUser current = UserContext.require();
        if (!current.isSuperAdmin() && !current.getUserId().equals(id)) {
            throw new BizException(ErrorCode.HORIZONTAL_FORBIDDEN);
        }
        SysUser user = userRepository.findById(id).orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "用户不存在"));
        user.setNickname(nickname);
        user.setMobile(mobile);
        user.setEmail(email);
        user.setUpdatedTime(LocalDateTime.now());
        userRepository.update(user);
        redisTemplate.delete(cacheKey(id));
        audit("USER_UPDATE", "更新用户 " + id);
        return toView(user);
    }

    public void assignRoles(Long userId, List<Long> roleIds) {
        if (!userRepository.findById(userId).isPresent()) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        roleRepository.replaceUserRoles(userId, roleIds);
        redisTemplate.delete(cacheKey(userId));
        audit("ROLE_ASSIGN", "给用户 " + userId + " 分配角色");
    }

    private UserView toView(SysUser user) {
        UserView view = new UserView();
        view.setId(user.getId());
        view.setUsername(user.getUsername());
        view.setNickname(user.getNickname());
        view.setMobile(user.getMobile());
        view.setEmail(user.getEmail());
        view.setStatus(user.getStatus());
        view.setSuperAdmin(user.isSuperAdmin());
        view.setRoles(new ArrayList<String>(roleRepository.findRoleCodesByUserId(user.getId())));
        return view;
    }

    private void audit(String action, String detail) {
        LoginUser current = UserContext.get();
        AuditLog log = new AuditLog();
        if (current != null) {
            log.setUserId(current.getUserId());
            log.setUsername(current.getUsername());
        }
        log.setAction(action);
        log.setDetail(detail);
        log.setTraceId(TraceContext.currentTraceId());
        log.setCreatedTime(LocalDateTime.now());
        auditLogRepository.save(log);
    }

    private static String cacheKey(Long id) {
        return "scaffold:cache:user:" + id;
    }

    public static class UserView {
        private Long id;
        private String username;
        private String nickname;
        private String mobile;
        private String email;
        private Integer status;
        private boolean superAdmin;
        private List<String> roles;
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }
        public String getMobile() { return mobile; }
        public void setMobile(String mobile) { this.mobile = mobile; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public Integer getStatus() { return status; }
        public void setStatus(Integer status) { this.status = status; }
        public boolean isSuperAdmin() { return superAdmin; }
        public void setSuperAdmin(boolean superAdmin) { this.superAdmin = superAdmin; }
        public List<String> getRoles() { return roles; }
        public void setRoles(List<String> roles) { this.roles = roles; }
    }
}
