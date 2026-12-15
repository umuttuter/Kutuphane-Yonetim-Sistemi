# KİTAPLIK — Kütüphane Yönetim Sistemi (PRJ-1)
Kırklareli Üniversitesi • Yazılım Mühendisliği • Yazılım Mimarisi ve Tasarımı

Java 21 hedefli Swing masaüstü uygulaması. Kitap kataloğu, fiziksel kopyalar, üyeler, ödünç/iade, rezervasyon ve bildirim süreçlerini MySQL üzerinde yönetir. Personel yönetim işlemlerini yapar; üyeler kendi ödünç, rezervasyon ve bildirim kayıtlarını takip eder.

## Mimari ve teknolojiler
Java, Swing, JDBC, MySQL 8, Maven, Git/GitHub. `Main` giriş/kayıt ve ortak yardımcıları; `ui/LibraryDashboard` ekranları; `ui/LibraryGateway` arayüz sözleşmesini; `JdbcLibraryGateway` veri erişimi ve servis bağlantısını; `LoanFacade` ödünç/iade iş akışını sağlar. Tam MVC değildir. 19 Java kaynak dosyası ve 7 tablo vardır.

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

## Tasarım desenleri
| Desen | Sınıflar ve gerçek kullanım | Sağladığı fayda |
|---|---|---|
| Singleton | `DB.INSTANCE`, özel kurucu, `open()` | Bağlantı üretimini merkezileştirir; tek fiziksel bağlantı anlamına gelmez. |
| Factory | `UserFactory.create` → `Staff` veya `Member` | Rol nesnesi oluşturmayı giriş ekranından ayırır. |
| Observer | `Events.publish`, `Observer.update`, `Main` içindeki bildirim abonesi | Ödünç, iade ve rezervasyon olaylarını bildirim kaydına dönüştürür. |
| State | `CopyState`, `Available`, `Loaned`, `Reserved`, `Unavailable` | Duruma göre izin verilen geçişleri belirler; geçersiz işlem hata üretir. |
| Strategy | `FineStrategy`, `DailyFine`, `LoanFacade.fine` | Ceza algoritmasını ödünç/iade akışından ayırır; mevcut strateji sabittir. |
| Facade | `LoanFacade.lend/back` | Yetki, uygunluk, SQL, durum ve bildirim adımlarını tek servis çağrısında toplar. |

Abstract sınıflar: `User` (Member, Staff) ve `CopyState` (Available, Loaned, Reserved, Unavailable).

## Dokümantasyon
- [Proje raporu](docs/PROJE_RAPORU.md)
- [UML ve ER diyagramları](docs/diagrams.md)
- [Test ve yönerge uygunluğu](docs/TESTLER.md)

## Ekip
| Ekip üyesi | Öğrenci no | GitHub | Sorumluluk |
|---|---|---|---|
| Umut Tüter | 1240505901 | [umuttuter](https://github.com/umuttuter) | Java çekirdeği, mimari, desenler, Git entegrasyonu, EXE; amaç, kapsam ve Class Diagram |
| Azad Biçen | 1240505065 | [Fonwz](https://github.com/Fonwz) | Swing arayüzü, Gateway, kitap silme ve rezervasyon; roller, Use-Case ve Sequence Diagram |
| Feyza Nur Özlük | 1240505008 | [ozlukfeyza](https://github.com/ozlukfeyza) | Veritabanı çalışmaları; tablo ilişkileri, kurulum açıklaması ve ER Diagram |

Ortak sorumluluklar: README, rapor, sistem testleri ve sunum. Bu tablo ekipçe belirlenen görev dağılımıdır; bireysel commit veya çalışma süresi ölçümü değildir.

## Doğrulama
Birleştirilmiş ZIP kaynakları Java 21 ile derlendi. Son sürümün tüm MySQL/GUI testleri yeniden yürütülmedi. Bilinen kapsam eksikleri ve test senaryoları test belgesindedir.
