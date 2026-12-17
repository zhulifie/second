-- V3：强制改密标志 + 禁用仍使用 V1 种子默认口令的账号
--
-- 背景：V1 种子的 admin / zhangsan 使用公开的默认口令，任何人都能登录。
-- 本迁移按 V1 种子口令的 BCrypt 哈希精确匹配，只禁用仍在使用种子口令的账号；
-- 已经改过密码的账号哈希不同，不受影响（不会被误伤禁用）。
-- 若某账号是复制了种子哈希创建的，同样会被禁用——它用的就是公开默认口令。
--
-- 已有库影响与恢复方式：
--   1. 仍用种子口令的种子账号（含超级管理员 admin）升级后将被禁用，无法再用默认口令登录，
--      已签发的旧 token 也会在下一次请求时因账号停用被拒绝。
--   2. 管理员恢复：给 user-service 注入环境变量 BOOTSTRAP_ADMIN_USERNAME /
--      BOOTSTRAP_ADMIN_PASSWORD 后重启。当不存在启用的 superAdmin 时，应用会创建/恢复
--      该引导管理员并置 must_change_password=1，首次登录必须改密，改密后请移除环境变量。
--      注意：若 BOOTSTRAP_ADMIN_USERNAME 填的是已有普通账号，该账号会被提升为 superAdmin。
--   3. 普通种子用户（如 zhangsan）被禁用后需由管理员处理（重置密码/重新启用），无自助恢复。
--   4. 已改密的账号仅新增 must_change_password=0，不受其他影响。

ALTER TABLE sys_user
  ADD COLUMN must_change_password TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改初始密码' AFTER super_admin;

UPDATE sys_user
SET status = 0,
    must_change_password = 1,
    updated_time = NOW()
WHERE password_hash IN (
  '$2a$10$oCuHAMnRtxP1pvo/hf1n/uDOxLTZV62BdTFjVp/v8NKVgkHVp4qXW',
  '$2a$10$b.vVIIMLQ1STXJipdeLwuupT/ITElvOHRKDE/jx42wPESwP9Tym6u'
);
