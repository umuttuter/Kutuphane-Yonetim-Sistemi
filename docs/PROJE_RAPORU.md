# KİTAPLIK — Proje dokümantasyonu
Kırklareli Üniversitesi, Mühendislik Fakültesi, Yazılım Mühendisliği
Yazılım Mimarisi ve Tasarımı | PRJ-1

## 1. Amaç ve kapsam
Kütüphane kataloğu ve fiziksel envanteri birbirinden ayırarak üye, ödünç, iade ve rezervasyon süreçlerini kalıcı veritabanı ile yönetmek. Masaüstü arayüzünde personel ve üye için farklı işlemler sunulur.

## 2. Roller ve yetkiler
| İşlem | Personel (STAFF) | Üye (MEMBER) |
|---|---|---|
| Giriş, katalog arama | Evet | Evet |
| Kitap ekleme, güncelleme, silme; kopya ekleme | Evet | Hayır |
| Üye oluşturma, düzenleme, rol/aktiflik yönetimi | Evet | Hayır |
| Ödünç verme ve iade | Evet | Hayır |
| Ödünç geçmişi, rezervasyon, bildirim | Tüm ilgili kayıtlar | Kendi kayıtları |
| Rezervasyon oluşturma/iptal | Evet | Kendi adına |
| Rezervasyon onaylama | Evet | Hayır |

Girişte kullanıcı adı, e-posta veya ID ve şifre kullanılır. `Main` rol nesnesini Factory ile oluşturur. Gateway personel işlemlerinde yetki kontrolü uygular. Kendi kendine üye kaydı giriş ekranında bulunur. Açık oturumda rol değişikliğinin anında yansıması garanti edilmez.

## 3. Mimari
Swing ekranları → LibraryGateway sözleşmesi → JdbcLibraryGateway → LoanFacade (ödünç/iade) veya SQL yardımcıları → DB.INSTANCE → MySQL. Main giriş ve ortak transaction/hash yardımcılarını içerir. Gateway ile arayüzün veri erişimi ayrılmıştır; tüm katmanlar tamamen bağımsız değildir. `Main.tx` settings satırını FOR UPDATE ile kilitler, başarılı işlemde commit, hatada rollback yapar. Bu mekanizma tüm olası eşzamanlı senaryoların test edildiği anlamına gelmez. Şifreler rastgele salt ve PBKDF2WithHmacSHA256 (120000 iterasyon) ile saklanır.

## 4. Veri modeli
`users`: kimlik, iletişim, rol, aktiflik ve parola özeti. `books`: katalog başlığı ve ISBN. `copies`: fiziksel kopya, raf ve durum. `loans`: üye, kopya, tarihler, ceza ve ödünç anındaki günlük oran. `reservations`: üye, kitap, isteğe bağlı kopya ve durum. `notifications`: kullanıcıya bağlı mesaj. `settings`: varsayılan 5 kitap, 15 gün, günlük 5 birim ceza. Ayarlar şemada bulunur; güncel GUI'de ayar düzenleme ekranı doğrulanmamıştır. FK ilişkileri geçmiş ödünç kayıtları olan kitapların silinmesini engeller.

## 5. Tasarım desenleri
| Desen | Sınıflar ve gerçek kullanım | Sağladığı fayda |
|---|---|---|
| Singleton | `DB.INSTANCE`, özel kurucu, `open()` | Bağlantı üretimini merkezileştirir; tek fiziksel bağlantı anlamına gelmez. |
| Factory | `UserFactory.create` → `Staff` veya `Member` | Rol nesnesi oluşturmayı giriş ekranından ayırır. |
| Observer | `Events.publish`, `Observer.update`, `Main` içindeki bildirim abonesi | Ödünç, iade ve rezervasyon olaylarını bildirim kaydına dönüştürür. |
| State | `CopyState`, `Available`, `Loaned`, `Reserved`, `Unavailable` | Duruma göre izin verilen geçişleri belirler; geçersiz işlem hata üretir. |
| Strategy | `FineStrategy`, `DailyFine`, `LoanFacade.fine` | Ceza algoritmasını ödünç/iade akışından ayırır; mevcut strateji sabittir. |
| Facade | `LoanFacade.lend/back` | Yetki, uygunluk, SQL, durum ve bildirim adımlarını tek servis çağrısında toplar. |

`User` ortak ID ve soyut `staff()` davranışını tanımlar. `CopyState` ortak durum sözleşmesi ve geçersiz işlem davranışını tanımlar. Alt sınıflar yalnızca izin verilen geçişleri özelleştirir. Bu desenler olmadan rol oluşturma, durum kontrolleri, ceza hesabı ve bildirim işlemleri ekranlara dağılabilir.

## 6. İş akışları
Ödünç: aktif üye, limit, gecikme ve kopya uygunluğu kontrol edilir; kopya LOANED olur, ödünç kaydı oluşturulur, ilgili READY rezervasyon DONE olur ve bildirim yazılır. İade: aktif ödünç bulunur, kopya AVAILABLE olur, iade tarihi ve max(0, gecikme günü) × günlük oran kaydedilir. Rezervasyon: WAITING talep oluşturulur, personel müsait kopya ile READY yapar; iptal READY kopyayı AVAILABLE yapar. Otomatik ayırma metodu en küçük rezervasyon ID'sini seçer; arayüzün kullandığı doğrudan onay metodu sıra başını zorunlu kılmaz. Bu fark test belgesinde belirtilmiştir.

## 7. Diyagramlar
[Dört diyagram ve alanlar](diagrams.md): Use-Case, ER, Class ve Sequence.

## 8. Teknoloji ve kurulum
## Kurulum ve çalıştırma
Gereksinimler: JDK 21 veya uyumlu daha yeni JDK, Maven, MySQL 8, Git; IntelliJ IDEA isteğe bağlıdır. MySQL Connector/J 9.2.0 Maven tarafından indirilir.

1. Özel depoya erişim yetkisiyle `git clone https://github.com/umuttuter/Kutuphane-Yonetim-Sistemi.git` çalıştırın ve proje klasörüne girin.
2. MySQL sunucusunu başlatın. Workbench ile `database/schema.sql` dosyasının tamamını çalıştırın veya MySQL CLI içinde `SOURCE /tam/yol/database/schema.sql;` kullanın. Windows yollarında `/` kullanabilirsiniz. Şema `kutuphane_db` veritabanını oluşturur.
3. IntelliJ kullanıyorsanız `pom.xml` içeren klasörü açın, JDK 21 seçin. `mvn` PATH üzerinde değilse IDE'nin Maven aracını veya kurulu Maven'in tam yolunu kullanın.

Windows PowerShell:
```powershell
$env:LIB_DB_USER='root'
$env:LIB_DB_PASSWORD='MYSQL_SIFRENIZ'
$env:LIB_ADMIN_PASSWORD='EN_AZ_8_KARAKTER'
mvn compile exec:java '-Dexec.args=init'
mvn compile exec:java
```
macOS terminal:
```bash
export LIB_DB_USER=root
export LIB_DB_PASSWORD='MYSQL_SIFRENIZ'
export LIB_ADMIN_PASSWORD='EN_AZ_8_KARAKTER'
mvn compile exec:java -Dexec.args=init
mvn compile exec:java
```
İlk kurulumda `init` çalıştırılır; mevcut personel varsa yeni admin oluşturmaz ve şifreyi sıfırlamaz. İlk personel kullanıcı adı `admin`, e-posta `admin@example.test`. Bağlantı `jdbc:mysql://localhost:3306/kutuphane_db`. Şifreleri depoya eklemeyin. Ortam değişkenleri oturuma özeldir. Windows EXE isteğe bağlı yerel pakettir; kaynak tesliminin parçası değildir. `target` içindeki paket `mvn clean` ile silinir. Mac paketlemesi doğrulanmamıştır.

## 9. Görev dağılımı
| Ekip üyesi | Öğrenci no | GitHub | Sorumluluk |
|---|---|---|---|
| Umut Tüter | 1240505901 | [umuttuter](https://github.com/umuttuter) | Java çekirdeği, mimari, desenler, Git entegrasyonu, EXE; amaç, kapsam ve Class Diagram |
| Azad Biçen | 1240505065 | [Fonwz](https://github.com/Fonwz) | Swing arayüzü, Gateway, kitap silme ve rezervasyon; roller, Use-Case ve Sequence Diagram |
| Feyza Nur Özlük | 1240505008 | [ozlukfeyza](https://github.com/ozlukfeyza) | Veritabanı çalışmaları; tablo ilişkileri, kurulum açıklaması ve ER Diagram |

Ortak sorumluluklar: README, rapor, sistem testleri ve sunum. Bu tablo ekipçe belirlenen görev dağılımıdır; bireysel commit veya çalışma süresi ölçümü değildir.

## 10. Doğrulama ve sınırlar
[Testler ve uygunluk](TESTLER.md). Java 21 derleme kontrolü başarılıdır. Canlı MySQL ve tüm GUI senaryoları bu dokümantasyon çalışmasında yürütülmemiştir. Yönergenin 3–6. sayfaları esas alınmıştır; tam uyumluluk iddiası yapılmamaktadır.
