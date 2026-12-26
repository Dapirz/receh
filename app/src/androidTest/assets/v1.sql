CREATE TABLE akun(id INTEGER PRIMARY KEY AUTOINCREMENT, nama TEXT NOT NULL, warna INTEGER NOT NULL);;
CREATE TABLE dompet(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), nama TEXT NOT NULL COLLATE NOCASE, UNIQUE(akun, nama));;
CREATE TABLE kategori(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), jenis TEXT NOT NULL, nama TEXT NOT NULL, ikon TEXT NOT NULL);;
CREATE TABLE catatan(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id),
                jenis TEXT NOT NULL CHECK(jenis IN ('out','in','tf','adj')), tgl TEXT NOT NULL,
                sen INTEGER NOT NULL CHECK(sen > 0 OR jenis = 'adj'),
                kategori INTEGER REFERENCES kategori(id), dompet INTEGER NOT NULL REFERENCES dompet(id), ke INTEGER REFERENCES dompet(id),
                nama TEXT NOT NULL, ket TEXT NOT NULL, dibuat INTEGER NOT NULL, sumber_uid TEXT,
                CHECK((jenis = 'tf') = (ke IS NOT NULL)), CHECK(ke IS NULL OR ke <> dompet), UNIQUE(akun, sumber_uid));;
CREATE INDEX catatan_tgl ON catatan(akun, tgl);;
CREATE TABLE libur(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), mulai TEXT NOT NULL, selesai TEXT);;
CREATE TABLE tempel(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), teks TEXT NOT NULL);;
INSERT INTO akun(nama,warna) VALUES('Akun 1',1),('Akun 2',2);;
INSERT INTO dompet(akun,nama) VALUES(1,'Cash'),(2,'Cash');;
INSERT INTO kategori(akun,jenis,nama,ikon) VALUES(1, 'out', 'Food', 'makan'),(1, 'out', 'Social Life', 'sosial'),(1, 'out', 'Pets', 'hewan'),(1, 'out', 'Transport', 'transport'),(1, 'out', 'Tak terduga', 'terduga'),(1, 'out', 'Belanja bulanan', 'belanja'),(1, 'out', 'Bayar bulanan', 'bayar'),(1, 'out', 'Jajan', 'jajan'),(1, 'out', 'Health', 'sehat'),(1, 'out', 'Education', 'belajar'),(1, 'out', 'Gift', 'hadiah'),(1, 'out', 'Other', 'lain'),(1, 'out', 'Biaya admin', 'admin'),(1, 'out', 'Beli barang', 'barang'),(1, 'in', 'Kiriman', 'kiriman'),(1, 'in', 'Gaji', 'gaji'),(1, 'in', 'Bonus', 'bonus'),(1, 'in', 'Lainnya', 'lain'),(2, 'out', 'Food', 'makan'),(2, 'out', 'Social Life', 'sosial'),(2, 'out', 'Pets', 'hewan'),(2, 'out', 'Transport', 'transport'),(2, 'out', 'Tak terduga', 'terduga'),(2, 'out', 'Belanja bulanan', 'belanja'),(2, 'out', 'Bayar bulanan', 'bayar'),(2, 'out', 'Jajan', 'jajan'),(2, 'out', 'Health', 'sehat'),(2, 'out', 'Education', 'belajar'),(2, 'out', 'Gift', 'hadiah'),(2, 'out', 'Other', 'lain'),(2, 'out', 'Biaya admin', 'admin'),(2, 'out', 'Beli barang', 'barang'),(2, 'in', 'Kiriman', 'kiriman'),(2, 'in', 'Gaji', 'gaji'),(2, 'in', 'Bonus', 'bonus'),(2, 'in', 'Lainnya', 'lain');;
INSERT INTO catatan(akun,jenis,tgl,sen,kategori,dompet,nama,ket,dibuat) VALUES(1,'out','2026-12-26',1500000,1,1,'Sarapan','',0)