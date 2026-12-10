CREATE TABLE sys_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  nickname VARCHAR(64) NOT NULL,
  mobile VARCHAR(256) NULL,
  email VARCHAR(512) NULL,
  status TINYINT NOT NULL DEFAULT 1,
  super_admin TINYINT NOT NULL DEFAULT 0,
  created_time DATETIME NOT NULL,
  updated_time DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  role_code VARCHAR(64) NOT NULL UNIQUE,
  role_name VARCHAR(64) NOT NULL,
  remark VARCHAR(255) NULL,
  created_time DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_permission (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  perm_code VARCHAR(64) NOT NULL UNIQUE,
  perm_name VARCHAR(64) NOT NULL,
  remark VARCHAR(255) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_user_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  UNIQUE KEY uk_user_role (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_role_permission (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  role_id BIGINT NOT NULL,
  permission_id BIGINT NOT NULL,
  UNIQUE KEY uk_role_perm (role_id, permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_audit_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NULL,
  username VARCHAR(64) NULL,
  action VARCHAR(64) NOT NULL,
  detail VARCHAR(1000) NULL,
  ip VARCHAR(64) NULL,
  trace_id VARCHAR(64) NULL,
  created_time DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_vertical_field (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  biz_type VARCHAR(64) NOT NULL,
  biz_id VARCHAR(64) NOT NULL,
  field_name VARCHAR(64) NOT NULL,
  segment_no INT NOT NULL,
  content VARCHAR(1000) NOT NULL,
  KEY idx_vertical_biz (biz_type, biz_id, field_name, segment_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO sys_permission(perm_code, perm_name, remark) VALUES
('user:list', '用户列表', NULL),
('user:create', '创建用户', NULL),
('user:update', '更新用户', NULL),
('user:view', '查看用户', NULL),
('role:list', '角色列表', NULL),
('role:assign', '分配角色权限', NULL),
('export:employee', '员工导出', NULL),
('employee:list', '员工列表', NULL);

INSERT INTO sys_role(role_code, role_name, remark, created_time) VALUES
('ADMIN', '管理员', '全部权限', NOW()),
('USER', '普通用户', '仅本人资料', NOW());

INSERT INTO sys_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM sys_role r CROSS JOIN sys_permission p WHERE r.role_code = 'ADMIN';

INSERT INTO sys_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.perm_code IN ('user:view') WHERE r.role_code = 'USER';

-- 手机号/邮箱由应用层写入时加密；种子里先放明文占位，启动后脚本可覆盖。为演示 TypeHandler，这里写入已加密值较复杂，先写占位，由 DataInitializer 更新。
INSERT INTO sys_user(username, password_hash, nickname, mobile, email, status, super_admin, created_time, updated_time) VALUES
('admin', '$2a$10$oCuHAMnRtxP1pvo/hf1n/uDOxLTZV62BdTFjVp/v8NKVgkHVp4qXW', '超级管理员', NULL, NULL, 1, 1, NOW(), NOW()),
('zhangsan', '$2a$10$b.vVIIMLQ1STXJipdeLwuupT/ITElvOHRKDE/jx42wPESwP9Tym6u', '张三', NULL, NULL, 1, 0, NOW(), NOW());

INSERT INTO sys_user_role(user_id, role_id)
SELECT u.id, r.id FROM sys_user u JOIN sys_role r ON r.role_code = 'ADMIN' WHERE u.username = 'admin';

INSERT INTO sys_user_role(user_id, role_id)
SELECT u.id, r.id FROM sys_user u JOIN sys_role r ON r.role_code = 'USER' WHERE u.username = 'zhangsan';
