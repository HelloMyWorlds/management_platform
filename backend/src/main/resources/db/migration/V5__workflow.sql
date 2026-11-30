-- 支付权限、作废口径、发票号码、两级审批、站内通知和费用政策。

-- 管理员默认可支付。领导只审核，不能支付。
INSERT INTO mp_role_permission (role_id, perm_code)
SELECT 3, 'pay'
WHERE NOT EXISTS (
  SELECT 1 FROM mp_role_permission WHERE role_id = 3 AND perm_code = 'pay'
);

ALTER TABLE mp_bill ADD COLUMN approval_level INT NOT NULL DEFAULT 0;
ALTER TABLE mp_bill ADD COLUMN overage_note VARCHAR(200) NULL;

ALTER TABLE mp_bill_attachment ADD COLUMN invoice_no VARCHAR(40) NULL;

-- 未配置规则时按一级审批。部门为空表示不限部门。
CREATE TABLE mp_approval_rule (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, -- 主键
  department VARCHAR(20) NULL, -- 适用部门，空表示全部部门
  min_amount DECIMAL(12, 2) NOT NULL DEFAULT 0, -- 金额达到该值才适用
  levels INT NOT NULL, -- 1 或 2
  created_at DATETIME NOT NULL
);

-- 每一级通过留痕。未完成全部级次前账单仍是待审核。
CREATE TABLE mp_bill_approval (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  bill_id BIGINT NOT NULL,
  level_no INT NOT NULL, -- 第几级，从 1 开始
  reviewer_id BIGINT NOT NULL,
  reviewer_name VARCHAR(20) NOT NULL,
  created_at DATETIME NOT NULL,
  CONSTRAINT fk_bill_approval_bill FOREIGN KEY (bill_id) REFERENCES mp_bill (id)
);

-- 站内待办。done_at 有值表示对应动作已完成。
CREATE TABLE mp_notice (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL, -- 接收人
  bill_id BIGINT NOT NULL,
  kind VARCHAR(20) NOT NULL, -- SUBMIT、REJECT、APPROVE、PAY_READY、PAID
  title VARCHAR(80) NOT NULL,
  read_at DATETIME NULL,
  done_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  KEY idx_notice_user (user_id, done_at)
);

-- 未配置的费用类型沿用原提交规则。
CREATE TABLE mp_expense_policy (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  expense_type VARCHAR(20) NOT NULL,
  single_limit DECIMAL(12, 2) NULL, -- 单笔上限，空表示不限
  monthly_limit DECIMAL(12, 2) NULL, -- 本人该类型当月上限，空表示不限
  require_attachment TINYINT NOT NULL DEFAULT 0, -- 1 表示提交必须有附件
  created_at DATETIME NOT NULL,
  UNIQUE KEY uk_policy_type (expense_type)
);
