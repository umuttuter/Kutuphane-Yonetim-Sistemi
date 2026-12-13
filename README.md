# PRJ-1 Kütüphane Yönetim Sistemi
Java 21, Swing, JDBC, MySQL 8, Maven. Amaç: katalog, fiziksel kopya, üye, ödünç/iade ve rezervasyon yönetimi. Üye yalnızca kendi işlemlerini görür; personel yönetim işlemlerini yapar. Swing taşınabilir ve ek GUI bağımlılığı gerektirmez. Tek kaynak dosyasında iç sınıflarla model, servis, veri erişimi ve GUI ayrılmıştır; tam MVC değildir.

## Kurulum
MySQL Workbench'te database/schema.sql dosyasını açıp tamamını çalıştırın. IntelliJ IDEA ile pom.xml dosyasını proje olarak açın, JDK 21 seçin. Maven kurulu terminalde aşağıdaki komutları çalıştırın. Şifreleri GitHub'a koymayın.

Windows PowerShell:
```powershell
$env:LIB_DB_USER='root'
$env:LIB_DB_PASSWORD='MYSQL_SIFRENIZ'
$env:LIB_ADMIN_PASSWORD='KENDI_GUCLU_SIFRENIZ'
mvn compile exec:java '-Dexec.args=init'
mvn exec:java
```
macOS terminal:
```bash
export LIB_DB_USER=root
export LIB_DB_PASSWORD='MYSQL_SIFRENIZ'
export LIB_ADMIN_PASSWORD='KENDI_GUCLU_SIFRENIZ'
mvn compile exec:java -Dexec.args=init
mvn exec:java
```
İlk giriş: admin ve belirlediğiniz LIB_ADMIN_PASSWORD. init mevcut personelin şifresini değiştirmez. Personel üye ve kitap oluşturur, kitap ID ile kopya ekler. Üye giriş yapıp rezervasyon oluşturur. Personel kopya ayırır, ödünç verir, iade alır. Aramada % tüm kayıtları gösterir. ID değerleri tablolardan okunur.

## Tasarım desenleri
Singleton: DB.INSTANCE bağlantı üretimini merkezileştirir. Factory: UserFactory role göre Member/Staff oluşturur. Observer: Events, Observer abonelerine olay bildirir; bildirim veritabanına yazılır. State: CopyState ve alt sınıfları ödünç/iade/ayırma/iptal geçişlerini yönetir. Strategy: FineStrategy ve DailyFine ceza hesabını servis akışından ayırır. Facade: LoanFacade ödünç ve iade işlemlerinde kontrolleri, durum geçişini ve bildirimi koordine eder. Abstract sınıflar User ve CopyState. İşlemler transaction içinde settings satırı kilitlenerek seri hale getirilir. Şifreler salt ve PBKDF2 ile saklanır.

## Doğrulama
Java kaynak kodu javac 21 ile derlendi. Maven, MySQL ve grafik arayüz uçtan uca test edilmedi. Test edin: aynı kopyayı iki kez ödünç verme; limit aşımı; gecikme; başka üyenin rezervasyonunu iptal; rezervasyon sırası; iade ve yeniden girişte kalıcılık. Kitap silme bağlı kopyalar varsa FK ile engellenir. Arayüz temel form ve tablo şeklindedir. UML kaynakları docs klasöründedir.

## Ekip
Teslimden önce gerçek ekip üyelerinin adlarını ve GitHub profil bağlantılarını ekleyin. GitHub deposunu oluşturup ekip katkılarını gerçek commitlerle kaydedin.
