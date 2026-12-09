-- 账单主发票号，以及可选的替票费用。实际费用仍用 amount。

ALTER TABLE mp_bill ADD COLUMN invoice_no VARCHAR(40) NULL;
ALTER TABLE mp_bill ADD COLUMN substitute_amount DECIMAL(12, 2) NULL;
