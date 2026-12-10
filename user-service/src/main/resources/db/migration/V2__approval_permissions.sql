-- 第二版：审批流权限码（用户库）

INSERT INTO sys_permission(perm_code, perm_name, remark) VALUES
('approval:submit', '审批提交', '发起/重新提交审批'),
('approval:operate', '审批处理', '审批通过、退回、拒绝、提交下一手、撤回'),
('approval:todo', '审批待办', '查询本人待办与流程详情')
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name);

INSERT INTO sys_role_permission(role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
CROSS JOIN sys_permission p
WHERE r.role_code = 'ADMIN'
  AND p.perm_code IN ('approval:submit', 'approval:operate', 'approval:todo')
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_permission rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
