-- نگهدار سلامت — V3: رمز عبور کاربران (هش SHA-256 با نمک جداگانه برای هر کاربر)
-- هش = SHA-256 hex از (salt || ':' || password) ؛ رمز فقط به‌صورت هش ذخیره می‌شود، هرگز متن ساده.
-- رمز پیش‌فرض همه کاربران سید (09120000001 تا 09120000004) برابر «123456» است؛
-- پس از اولین ورود باید عوض شود. این رمز نمایشی است، نه رمز واقعی.

ALTER TABLE users ADD COLUMN password_hash VARCHAR(128);
ALTER TABLE users ADD COLUMN password_salt VARCHAR(64);

UPDATE users SET password_salt = 'a48c51142bb360ec12094f7d670c4ef4',
                 password_hash = '392f436c44ddf1e096b1f969dccbf6904fafb4fadc295d0c8a087f24c840efff'
WHERE id = 1;

UPDATE users SET password_salt = '09f35113a03e4888556cb8ae037b459e',
                 password_hash = 'b6e648bc362a926486709af036ee0b7016e9b72b10386f4b712858e5c8bd8d68'
WHERE id = 2;

UPDATE users SET password_salt = '57bbe46c4fd395bee1b03cb5adeccfc6',
                 password_hash = '564e679d42c00303e90fbc4bd9a3e78e8e7557c4cd17d31ec68b1e95a9060c34'
WHERE id = 3;

UPDATE users SET password_salt = '6f91901aecce909b00f829aed316a71f',
                 password_hash = '19a98d1c6c323848eb76f8cf7f2b23515d908cc1e7473e3b7d90fd6fe627d622'
WHERE id = 4;
