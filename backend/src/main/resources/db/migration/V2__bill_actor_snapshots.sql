-- 新流转保存操作时的姓名。历史单据的姓名由服务按操作人 ID 查询。
ALTER TABLE mp_bill ADD COLUMN reviewer_name VARCHAR(20) NULL COMMENT '审核时的操作人姓名快照';
ALTER TABLE mp_bill ADD COLUMN payer_name VARCHAR(20) NULL COMMENT '标记支付时的操作人姓名快照';
