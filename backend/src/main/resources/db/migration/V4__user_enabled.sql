-- 既有账号默认启用。FALSE 表示停用，保留账号和关联账单。
ALTER TABLE mp_user ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE COMMENT '账号状态：TRUE 启用，FALSE 停用';
