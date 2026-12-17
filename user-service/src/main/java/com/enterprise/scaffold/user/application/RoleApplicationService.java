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
import com.enterprise.scaffold.user.domain.role.SysRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class RoleApplicationService {
    private final RoleRepository roleRepository;
    private final AuditLogRepository auditLogRepository;

    public RoleApplicationService(RoleRepository roleRepository, AuditLogRepository auditLogRepository) {
        this.roleRepository = roleRepository;
        this.auditLogRepository = auditLogRepository;
    }

    public PageResponse<SysRole> page(int pageNo, int pageSize) {
        List<SysRole> all = roleRepository.findAll();
        int from = Math.max(0, (pageNo - 1) * pageSize);
        int to = Math.min(all.size(), from + pageSize);
        List<SysRole> records = from >= all.size() ? new ArrayList<SysRole>() : all.subList(from, to);
        return PageResponse.of(all.size(), pageNo, pageSize, records);
    }

    public List<RoleRepository.PermissionItem> permissions() {
        return roleRepository.findAllPermissions();
    }

    @Transactional
    public void assignPermissions(Long roleId, List<Long> permissionIds) {
        LoginUser operator = UserContext.require();
        if (roleId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "roleId 不能为空");
        }
        SysRole targetRole = roleRepository.findById(roleId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "角色不存在"));
        if (!operator.isSuperAdmin() && "ADMIN".equals(targetRole.getRoleCode())) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能修改管理员角色的权限");
        }
        // 非 superAdmin 只能分配自身拥有的权限子集；permissionIds 缺失(null)报错、空数组表示清空权限。
        java.util.Set<Long> validated = PrivilegeGuard.validateAssignablePermissions(operator, permissionIds, roleRepository);
        if (!operator.isSuperAdmin()
                && roleRepository.findRoleIdsByUserId(operator.getUserId()).contains(roleId)) {
            // 禁止给自身所属角色加权：新集合只能是该角色当前权限的子集（允许减权/清空，不允许新增）。
            java.util.Set<Long> currentPermIds = roleRepository.findPermissionIdsByRoleId(roleId);
            if (!currentPermIds.containsAll(validated)) {
                throw new BizException(ErrorCode.FORBIDDEN, "不能给自身所属角色增加权限");
            }
        }
        roleRepository.replaceRolePermissions(roleId, new ArrayList<Long>(validated));
        LoginUser current = operator;
        AuditLog log = new AuditLog();
        if (current != null) {
            log.setUserId(current.getUserId());
            log.setUsername(current.getUsername());
        }
        log.setAction("PERM_ASSIGN");
        log.setDetail("给角色 " + roleId + " 分配权限");
        log.setTraceId(TraceContext.currentTraceId());
        log.setCreatedTime(LocalDateTime.now());
        auditLogRepository.save(log);
    }
}
