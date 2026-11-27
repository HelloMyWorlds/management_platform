-- 仅 local 内存库启用演示密码。保留已单独修改的密码。
UPDATE mp_user
SET password_hash = '$2y$10$oyZNFRPqVajf9vEvFfhzsuGihNKOD9OnDNeb6rrR/JuooZSJigiZi'
WHERE account IN ('ld', 'lingdao', 'gly', 'ptyh')
  AND password_hash = '$2a$10$qQM2OKOTX2yB/u.6JyB9m.MOovY9tnLX0bCY9Mrq16aKznu4MwnL6';
