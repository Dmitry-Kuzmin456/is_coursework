INSERT INTO s466402.c_user_credentials(user_id,login_email,password_hash)
SELECT u.id, demo.email, demo.hash FROM s466402.c_app_users u JOIN (VALUES
    ('admin@example.test','pbkdf2-sha256$pfUtFMP8gYZiFWAJbl1Z5g==$xaweMYqvLeX7KVIvNzLuF0nWtO54IgGMZ4mmf1Z8MpY='),
    ('expert@example.test','pbkdf2-sha256$MTUGhu4ZB74oehO3J3o7tA==$ZoZqYoiUU3IDDF7JROvkaQ62EYZBH39aZOQtK6DpPls='),
    ('contractor@example.test','pbkdf2-sha256$f1hMRe3EM9wQ9a2yHJuCtA==$kdvNNqc9LpujyktqfMwGTyThiGZbVn3K6tYRt/obakE=')
) AS demo(email,hash) ON demo.email=u.email;
