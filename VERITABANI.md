# KİTAPLIK – Veritabanı Teknik Dokümantasyonu

## 1. Mimari ve bağlantı

Kütüphane Yönetim Sistemi, ilişkisel veri tabanı olarak MySQL 8 kullanır. Java uygulaması JDBC üzerinden `kutuphane_db` veri tabanına bağlanır. `DB.INSTANCE` bağlantı oluşturmayı merkezileştirir; `JdbcLibraryGateway` arayüz ile veri erişimi arasında görev yapar. Ödünç ve iade işlemleri `LoanFacade` üzerinden yürütülür.

- JDBC adresi: `jdbc:mysql://localhost:3306/kutuphane_db`
- Karakter seti: `utf8mb4`
- Şema: [database/schema.sql](../database/schema.sql)
- ER diyagramı: [diagrams.md](diagrams.md)

## 2. Tablolar ve anahtarlar

| Tablo | Görevi | Birincil anahtar | Yabancı anahtarlar |
|---|---|---|---|
| `users` | Üye ve personel hesapları | `id` | — |
| `books` | Kitap katalog bilgileri | `id` | — |
| `copies` | Fiziksel kitap kopyaları ve raf bilgileri | `id` | `book_id → books.id` |
| `loans` | Ödünç, iade ve ceza kayıtları | `id` | `user_id → users.id`, `copy_id → copies.id` |
| `reservations` | Rezervasyon ve kopya tahsis kayıtları | `id` | `user_id → users.id`, `book_id → books.id`, `copy_id → copies.id` |
| `notifications` | Kullanıcı bildirimleri | `id` | `user_id → users.id` |
| `settings` | Ödünç limitleri, süre ve ceza tarifesi | `id` | — |

Kitap bilgileri fiziksel kopyalardan ayrı tutulur. Böylece bir ISBN için birden fazla kopya tanımlanabilir. Rezervasyonun `copy_id` alanı tahsis yapılana kadar boş kalabilir. Ödünç kaydında `returned` alanının NULL olması aktif ödüncü ifade eder.

## 3. Veri bütünlüğü ve güvenlik

- `username`, `email` ve `isbn` alanları kendi tablolarında UNIQUE kısıtına sahiptir.
- Yabancı anahtarlar ilişkili kayıtların varlığını denetler; bağlı kayıtlar varken kitap silme işlemi engellenebilir.
- Kullanıcı rolleri `STAFF` ve `MEMBER` olarak tanımlıdır.
- Kopya durumları `AVAILABLE`, `LOANED`, `RESERVED`, `LOST`, `DAMAGED`; rezervasyon durumları `WAITING`, `READY`, `DONE`, `CANCELLED` değerleridir.
- Ödünç verme ve iade sırasında uygulama yetki ve durum kontrolleri gerçekleştirir. İş kuralları yalnızca SQL kısıtlarına bırakılmaz.
- Veritabanı bağlantı bilgileri ortam değişkenlerinden alınır. Gerçek şifreler ve kişisel veri içeren yedekler depoya eklenmemelidir.

## 4. Ödünç verme ve iade

Ödünç verme sırasında aktif üyelik, ödünç limiti, gecikmiş kitaplar ve rezervasyon uygunluğu kontrol edilir. Kopyanın durumu güncellenir, `loans` kaydı oluşturulur ve ilgili rezervasyon varsa tamamlanır. İadede aktif ödünç kaydı kapatılır, kopya durumu güncellenir ve gecikme cezası hesaplanır. Bildirimler `notifications` tablosuna yazılır.

Başlangıç ayarları `settings` tablosunda `max_books=5`, `loan_days=15`, `daily_rate=5` şeklindedir. Günlük ceza tarifesi ödünç kaydına da yazılır; iade hesabı bu kayıtlı tarife üzerinden yapılır.

## 5. Kurulum ve bağlantı kontrolü

MySQL sunucusunu başlattıktan sonra proje ana dizininde terminal açılır:

```sh
mysql -u root -p
```

MySQL istemcisinde (yolu kendi bilgisayarınıza göre düzenleyin):

```sql
SOURCE /proje/yolu/database/schema.sql;
USE kutuphane_db;
SHOW TABLES;
SELECT * FROM settings;
```

Windows PowerShell:

```powershell
$env:LIB_DB_USER='root'
$env:LIB_DB_PASSWORD='MYSQL_SIFRENIZ'
```

macOS terminal:

```bash
export LIB_DB_USER=root
export LIB_DB_PASSWORD='MYSQL_SIFRENIZ'
```

Uygulamanın ilk yönetici kurulumu ve Maven ile çalıştırılması için [README](../README.md) dosyasındaki adımlar izlenir.

## 6. Kontrol sorguları

Aşağıdaki salt okunur sorgular geliştirme/test ortamında veri tutarlılığını incelemek için kullanılabilir. Bunlar test sonucu değil, doğrulama önerileridir.

```sql
-- Kitap başına fiziksel kopya ve müsait kopya sayısı
SELECT b.id, b.title, COUNT(c.id) AS toplam,
       SUM(CASE WHEN c.status='AVAILABLE' THEN 1 ELSE 0 END) AS musait
FROM books b LEFT JOIN copies c ON c.book_id=b.id
GROUP BY b.id, b.title;

-- Aynı kopyaya ait birden fazla aktif ödünç kaydı var mı?
SELECT copy_id, COUNT(*) AS aktif_odunc
FROM loans WHERE returned IS NULL
GROUP BY copy_id HAVING COUNT(*) > 1;

-- Aktif ödünç ile kopya durumu arasında uyumsuzluk var mı?
SELECT l.id, l.copy_id, c.status
FROM loans l JOIN copies c ON c.id=l.copy_id
WHERE l.returned IS NULL AND c.status <> 'LOANED';

-- Tahsis edilmiş rezervasyon ile kopya durumu uyumlu mu?
SELECT r.id, r.copy_id, c.status
FROM reservations r LEFT JOIN copies c ON c.id=r.copy_id
WHERE r.status='READY'
  AND (c.id IS NULL OR c.status <> 'RESERVED' OR c.book_id <> r.book_id);
```

Son üç sorgunun tutarlı bir test veri kümesinde satır döndürmemesi beklenir. Gerçek sonuçlar uygulama testlerinden sonra değerlendirilmelidir.

## 7. İlgili belgeler

- [Proje raporu](PROJE_RAPORU.md)
- [Test senaryoları](TESTLER.md)
- [Diyagramlar](diagrams.md)
