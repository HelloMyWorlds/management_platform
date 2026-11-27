-- 账单报销初始库。
-- 由 Flyway 在空库上执行一次。local 配置使用内存库，每次重启都会重新执行。
-- 状态取值：DRAFT 待提交，PENDING 待审核，APPROVED 已通过，REJECTED 已驳回，PAID 已支付。
-- 栏目权限取值：stats 统计，bills 我的账单，review 审核，entry 录入，users 用户，roles 权限。

-- 角色。code 用来识别三个初始角色，自定义角色的 code 为空。
CREATE TABLE mp_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, -- 主键
  code VARCHAR(32) NULL, -- 稳定编码：user、leader、admin；自定义角色为空
  name VARCHAR(12) NOT NULL, -- 页面上显示的角色名称
  created_at DATETIME NOT NULL, -- 创建时间
  UNIQUE KEY uk_role_code (code),
  UNIQUE KEY uk_role_name (name)
);

-- 角色可见的侧栏栏目。一个角色可以有多条，每条一个栏目编码。
CREATE TABLE mp_role_permission (
  role_id BIGINT NOT NULL, -- 角色主键
  perm_code VARCHAR(32) NOT NULL, -- 栏目编码，见文件头的权限取值
  PRIMARY KEY (role_id, perm_code),
  CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES mp_role (id)
);

-- 登录用户。新注册用户默认挂到 code = user 的角色。
CREATE TABLE mp_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, -- 主键
  account VARCHAR(32) NOT NULL, -- 登录账号
  password_hash VARCHAR(100) NOT NULL, -- BCrypt 密码哈希，不存明文
  name VARCHAR(20) NOT NULL, -- 姓名
  department VARCHAR(20) NOT NULL, -- 部门：市场部、人力、行政、研发、财务
  role_id BIGINT NOT NULL, -- 当前角色
  created_at DATETIME NOT NULL, -- 注册时间
  UNIQUE KEY uk_user_account (account),
  CONSTRAINT fk_user_role FOREIGN KEY (role_id) REFERENCES mp_role (id)
);

-- 报销账单。姓名和部门是提交时的快照，之后改用户资料不影响旧账单。
CREATE TABLE mp_bill (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, -- 主键
  bill_no VARCHAR(32) NOT NULL, -- 单号，格式 BX-年份-序号，如 BX-2026-146
  title VARCHAR(40) NOT NULL, -- 标题，列表里的「事由」显示这一列
  user_id BIGINT NOT NULL, -- 报销人用户主键
  applicant_name VARCHAR(20) NOT NULL, -- 报销人姓名快照
  department VARCHAR(20) NOT NULL, -- 部门快照
  expense_type VARCHAR(20) NOT NULL, -- 费用类型：差旅、餐饮、办公、交通、其他
  occurred_on DATE NOT NULL, -- 费用发生日期，本月统计按这一列归月
  amount DECIMAL(12, 2) NOT NULL, -- 金额，单位元
  payment_method VARCHAR(20) NOT NULL, -- 支付方式：个人垫付、对公支付
  reason VARCHAR(200) NOT NULL, -- 事由说明
  status VARCHAR(20) NOT NULL, -- 状态，见文件头
  reject_reason VARCHAR(200) NULL, -- 驳回说明，仅已驳回时有值
  submitted_at DATETIME NULL, -- 提交审核时间；待提交为空。近六月趋势按这一列归月
  reviewed_at DATETIME NULL, -- 通过或驳回的时间
  reviewed_by BIGINT NULL, -- 审核人用户主键
  paid_at DATETIME NULL, -- 标记已支付的时间
  paid_by BIGINT NULL, -- 标记支付的人
  created_at DATETIME NOT NULL, -- 创建时间
  updated_at DATETIME NOT NULL, -- 最近一次状态或内容变更时间
  UNIQUE KEY uk_bill_no (bill_no),
  KEY idx_bill_user_occurred (user_id, occurred_on), -- 我的账单按人和发生月份查询
  KEY idx_bill_status (status), -- 审核列表按状态查询
  KEY idx_bill_submitted (submitted_at), -- 近六月趋势按提交时间汇总
  CONSTRAINT fk_bill_user FOREIGN KEY (user_id) REFERENCES mp_user (id)
);

-- 发票和收据附件。文件本身在上传目录，这里只存路径和原始文件名。
CREATE TABLE mp_bill_attachment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, -- 主键
  bill_id BIGINT NOT NULL, -- 所属账单
  original_name VARCHAR(180) NOT NULL, -- 用户上传时的文件名
  stored_name VARCHAR(255) NOT NULL, -- 上传目录下的相对路径，如 202611/uuid.pdf
  content_type VARCHAR(100) NOT NULL, -- 文件类型：application/pdf、image/jpeg、image/png、image/webp
  size_bytes BIGINT NOT NULL, -- 文件大小，单位字节
  created_at DATETIME NOT NULL, -- 上传时间
  KEY idx_attachment_bill (bill_id),
  CONSTRAINT fk_attachment_bill FOREIGN KEY (bill_id) REFERENCES mp_bill (id)
);

-- 每年的单号序号。next_no 是该年已经用过的最大序号，下一张新账单用 next_no + 1。
CREATE TABLE mp_bill_seq (
  year_num INT PRIMARY KEY, -- 年份
  next_no INT NOT NULL -- 该年已分配的最大序号
);

-- 三个初始角色。注册时按 code = user 分配「普通用户」。
INSERT INTO mp_role (id, code, name, created_at) VALUES
  (1, 'user', '普通用户', '2026-06-01 09:00:00'),
  (2, 'leader', '领导', '2026-06-01 09:00:00'),
  (3, 'admin', '管理员', '2026-06-01 09:00:00');

-- 栏目权限。普通用户：统计、我的账单、录入。领导再加审核。管理员再加用户和权限。
INSERT INTO mp_role_permission (role_id, perm_code) VALUES
  (1, 'stats'), (1, 'bills'), (1, 'entry'),
  (2, 'stats'), (2, 'bills'), (2, 'review'), (2, 'entry'),
  (3, 'stats'), (3, 'bills'), (3, 'review'), (3, 'entry'), (3, 'users'), (3, 'roles');

-- 初始账号只有三个，密码都是 123 的 BCrypt 哈希。
-- ld 领导（人力），gly 管理员（财务），ptyh 普通用户（市场部）。
INSERT INTO mp_user (id, account, password_hash, name, department, role_id, created_at) VALUES
  (1, 'ld', '$2a$10$qQM2OKOTX2yB/u.6JyB9m.MOovY9tnLX0bCY9Mrq16aKznu4MwnL6', '领导', '人力', 2, '2026-06-01 09:00:00'),
  (2, 'gly', '$2a$10$qQM2OKOTX2yB/u.6JyB9m.MOovY9tnLX0bCY9Mrq16aKznu4MwnL6', '管理员', '财务', 3, '2026-06-01 09:00:00'),
  (3, 'ptyh', '$2a$10$qQM2OKOTX2yB/u.6JyB9m.MOovY9tnLX0bCY9Mrq16aKznu4MwnL6', '普通用户', '市场部', 1, '2026-06-01 09:00:00');

-- 6 月到 10 月的已支付账单，用来撑起近六月趋势。只保留三个初始账号的账单。
-- 审核人和支付人都是管理员 gly（用户 2）。
INSERT INTO mp_bill (
  bill_no, title, user_id, applicant_name, department, expense_type, occurred_on, amount,
  payment_method, reason, status, reject_reason, submitted_at, reviewed_at, reviewed_by, paid_at, paid_by,
  created_at, updated_at
) VALUES
  ('BX-2026-001', '六月差旅', 3, '普通用户', '市场部', '差旅', '2026-06-15', 3200.00, '个人垫付', '六月差旅', 'PAID', NULL, '2026-06-15 09:00:00', '2026-06-16 09:00:00', 2, '2026-06-18 09:00:00', 2, '2026-06-15 09:00:00', '2026-06-18 09:00:00'),
  ('BX-2026-002', '七月差旅', 3, '普通用户', '市场部', '差旅', '2026-07-15', 860.00, '个人垫付', '七月差旅', 'PAID', NULL, '2026-07-15 09:00:00', '2026-07-16 09:00:00', 2, '2026-07-18 09:00:00', 2, '2026-07-15 09:00:00', '2026-07-18 09:00:00'),
  ('BX-2026-003', '八月差旅', 3, '普通用户', '市场部', '差旅', '2026-08-15', 540.00, '个人垫付', '八月差旅', 'PAID', NULL, '2026-08-15 09:00:00', '2026-08-16 09:00:00', 2, '2026-08-18 09:00:00', 2, '2026-08-15 09:00:00', '2026-08-18 09:00:00'),
  ('BX-2026-004', '九月差旅', 3, '普通用户', '市场部', '差旅', '2026-09-15', 2100.00, '个人垫付', '九月差旅', 'PAID', NULL, '2026-09-15 09:00:00', '2026-09-16 09:00:00', 2, '2026-09-18 09:00:00', 2, '2026-09-15 09:00:00', '2026-09-18 09:00:00'),
  ('BX-2026-005', '十月差旅', 3, '普通用户', '市场部', '差旅', '2026-10-15', 4680.00, '个人垫付', '十月差旅', 'PAID', NULL, '2026-10-15 09:00:00', '2026-10-16 09:00:00', 2, '2026-10-18 09:00:00', 2, '2026-10-15 09:00:00', '2026-10-18 09:00:00'),
  ('BX-2026-006', '六月餐饮', 1, '领导', '人力', '餐饮', '2026-06-15', 420.00, '个人垫付', '六月餐饮', 'PAID', NULL, '2026-06-15 09:00:00', '2026-06-16 09:00:00', 2, '2026-06-18 09:00:00', 2, '2026-06-15 09:00:00', '2026-06-18 09:00:00'),
  ('BX-2026-007', '七月餐饮', 1, '领导', '人力', '餐饮', '2026-07-15', 960.00, '个人垫付', '七月餐饮', 'PAID', NULL, '2026-07-15 09:00:00', '2026-07-16 09:00:00', 2, '2026-07-18 09:00:00', 2, '2026-07-15 09:00:00', '2026-07-18 09:00:00'),
  ('BX-2026-008', '九月餐饮', 1, '领导', '人力', '餐饮', '2026-09-15', 1280.00, '个人垫付', '九月餐饮', 'PAID', NULL, '2026-09-15 09:00:00', '2026-09-16 09:00:00', 2, '2026-09-18 09:00:00', 2, '2026-09-15 09:00:00', '2026-09-18 09:00:00'),
  ('BX-2026-009', '十月餐饮', 1, '领导', '人力', '餐饮', '2026-10-15', 640.00, '个人垫付', '十月餐饮', 'PAID', NULL, '2026-10-15 09:00:00', '2026-10-16 09:00:00', 2, '2026-10-18 09:00:00', 2, '2026-10-15 09:00:00', '2026-10-18 09:00:00'),
  ('BX-2026-010', '七月餐饮', 2, '管理员', '财务', '餐饮', '2026-07-15', 260.00, '个人垫付', '七月餐饮', 'PAID', NULL, '2026-07-15 09:00:00', '2026-07-16 09:00:00', 2, '2026-07-18 09:00:00', 2, '2026-07-15 09:00:00', '2026-07-18 09:00:00'),
  ('BX-2026-011', '八月餐饮', 2, '管理员', '财务', '餐饮', '2026-08-15', 180.00, '个人垫付', '八月餐饮', 'PAID', NULL, '2026-08-15 09:00:00', '2026-08-16 09:00:00', 2, '2026-08-18 09:00:00', 2, '2026-08-15 09:00:00', '2026-08-18 09:00:00'),
  ('BX-2026-012', '十月餐饮', 2, '管理员', '财务', '餐饮', '2026-10-15', 90.00, '个人垫付', '十月餐饮', 'PAID', NULL, '2026-10-15 09:00:00', '2026-10-16 09:00:00', 2, '2026-10-18 09:00:00', 2, '2026-10-15 09:00:00', '2026-10-18 09:00:00'),
  -- 11 月账单。待提交没有 submitted_at，因此不进入近六月趋势。
  ('BX-2026-145', '深圳驻场差旅', 3, '普通用户', '市场部', '差旅', '2026-11-25', 5340.00, '个人垫付', '深圳驻场差旅', 'PENDING', NULL, '2026-11-25 09:00:00', NULL, NULL, NULL, NULL, '2026-11-25 09:00:00', '2026-11-25 09:00:00'), -- 待审核
  ('BX-2026-142', '客户晚餐', 1, '领导', '人力', '餐饮', '2026-11-24', 880.00, '个人垫付', '客户晚餐', 'PAID', NULL, '2026-11-24 09:00:00', '2026-11-24 18:00:00', 2, '2026-11-25 09:00:00', 2, '2026-11-24 09:00:00', '2026-11-25 09:00:00'), -- 已支付
  ('BX-2026-133', '误报重复发票', 2, '管理员', '财务', '餐饮', '2026-11-18', 320.00, '个人垫付', '误报重复发票', 'REJECTED', '发票重复', '2026-11-18 09:00:00', '2026-11-18 18:00:00', 1, NULL, NULL, '2026-11-18 09:00:00', '2026-11-18 18:00:00'), -- 已驳回，审核人是领导
  ('BX-2026-130', '上海展会差旅', 3, '普通用户', '市场部', '差旅', '2026-11-15', 6120.00, '个人垫付', '上海展会差旅', 'PENDING', NULL, '2026-11-15 09:00:00', NULL, NULL, NULL, NULL, '2026-11-15 09:00:00', '2026-11-15 09:00:00'), -- 待审核
  ('BX-2026-121', '季度团建餐饮', 1, '领导', '人力', '餐饮', '2026-11-08', 1860.00, '个人垫付', '季度团建餐饮', 'PENDING', NULL, '2026-11-08 09:00:00', NULL, NULL, NULL, NULL, '2026-11-08 09:00:00', '2026-11-08 09:00:00'), -- 待审核
  ('BX-2026-118', '杭州客户拜访差旅', 3, '普通用户', '市场部', '差旅', '2026-11-04', 4280.00, '个人垫付', '11月4日赴杭州拜访客户，含高铁与一晚住宿。', 'PAID', NULL, '2026-11-04 09:00:00', '2026-11-05 09:00:00', 2, '2026-11-06 09:00:00', 2, '2026-11-04 09:00:00', '2026-11-06 09:00:00'); -- 已支付

-- 2026 年已经用到 145。下一张新账单从 146 开始。
INSERT INTO mp_bill_seq (year_num, next_no) VALUES (2026, 145);
