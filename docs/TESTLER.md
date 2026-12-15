# Test planı ve yönerge uygunluğu
Kaynak: Kutuphane_Final.zip; yönerge s. 2–6. Derleme: `javac --release 21 -encoding UTF-8` ile 19 Java dosyası başarılı. Canlı veritabanı testleri bu çalışmada yapılmadı. Aşağıdaki senaryolar teslim öncesi ayrı test veritabanında yürütülmelidir.

| Test | Beklenen sonuç | Durum |
|---|---|---|
| Personel ve üye girişleri | Rolüne uygun ekran | Önceki sürümde kullanıcı tarafından doğrulandı; son sürüm tekrar test |
| Kitap CRUD | Ekle, ara, güncelle, bağımsız kitabı sil | Bekliyor |
| Aktif ödünç veya geçmişi olan kitabı sil | Hata, kayıtlar korunur | Bekliyor |
| Aynı kopyayı iki kez ödünç ver | İkinci işlem reddedilir | Bekliyor |
| Limit veya gecikme bulunan üye | Ödünç reddedilir | Bekliyor |
| 3 gün gecikme, günlük 5 | Ceza 15 | Bekliyor |
| İki üye aynı kitap için rezervasyon | İlk talep öncelikli | Arkadaşın testinde sorun görülmedi; doğrudan onay kodunda sıra kontrolü yok |
| READY rezervasyonu iptal et | Kopya AVAILABLE | Bekliyor |
| Başka üyenin rezervasyonunu iptal | Yetki hatası | Bekliyor |
| Üye geçmişi ve bildirimleri | Yalnızca kendi kayıtları | Bekliyor |
| Uygulamayı kapat/aç | Kayıtlar korunur | Bekliyor |

## Yönergeye göre açık noktalar
| Madde | Kaynak kodu incelemesi |
|---|---|
| Java, GUI, ilişkisel DB, CRUD | Mevcut; uçtan uca test gerekli |
| Altı desen, iki abstract sınıf | Kaynakta mevcut |
| Üyenin kendi iletişim bilgilerini güncellemesi | Gateway updateMember personel yetkisi istiyor; üye profil düzenleme ekranı doğrulanmadı |
| Aramada toplam, ödünçte, uygun kopya ve raf | Sorgu sayıları hesaplıyor; mapBooks yalnızca birleşik durum metni döndürüyor, raf ve ayrı ödünç sayısı gösterimi eksik |
| Kopya durumunu personelin güncellemesi | LOST/DAMAGED şemada ve Unavailable sınıfında mevcut; GUI durum güncelleme işlemi doğrulanmadı |
| Sistem ayarlarının yapılandırılması | settings tablosu mevcut; GUI üzerinden düzenleme doğrulanmadı |
| Personel üye detayında geçmiş ve cezalar | Ödünç listesi mevcut; ayrı üye detay ekranı doğrulanmalı |
| Rezervasyon sırası | allocateCopyToReservation FIFO seçer; GUI approveReservation çağırır ve bu metot FIFO zorlamaz |
| Açık oturumda rol değişikliği | Ekip kararıyla şimdilik değiştirilmedi |
| Eşzamanlı işlemler | Main.tx settings kilidi kullanıyor; çok oturumlu test yapılmadı |
| GitHub katkıları | Umut ve Azad geçmişi görülmüş; Feyza'nın bireysel commitleri ayrıca kontrol edilmeli |

Bu belge tamamlanmış test raporu değil, kaynak incelemesi ve teslim öncesi test planıdır.
