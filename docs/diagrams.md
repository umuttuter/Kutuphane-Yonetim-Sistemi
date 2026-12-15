# UML ve ER diyagramları
Güncel kaynak kodlarına göre hazırlanmıştır. GitHub Mermaid bloklarını doğrudan gösterir.

## Use-Case Diagram
Mermaid ile UML kullanım senaryosu gösterimi; ortak işlemler iki aktöre bağlanmıştır.
```mermaid
flowchart LR
 M[Üye]:::actor
 P[Personel]:::actor
 subgraph SYS[KİTAPLIK]
 A([Giriş])
 B([Katalog ara])
 C([Ödünç geçmişi ve bildirimler])
 D([Rezervasyon oluştur / iptal])
 E([Kitap CRUD ve kopya ekleme])
 F([Üye ve yetki yönetimi])
 G([Ödünç ver / iade al])
 H([Rezervasyon onayla])
 I([Yeni üye kaydı])
 end
 M --- A & B & C & D & I
 P --- A & B & C & D & E & F & G & H
 classDef actor fill:#e4edff,stroke:#345b91,color:#152842
```
Üye C ve D işlemlerinde kendi kayıtlarıyla sınırlıdır.

## ER Diagram
```mermaid
erDiagram
 users ||--o{ loans : borrows
 books ||--o{ copies : contains
 copies ||--o{ loans : records
 users ||--o{ reservations : requests
 books ||--o{ reservations : concerns
 copies o|--o{ reservations : assigned
 users ||--o{ notifications : receives
 users {
  int id PK
  varchar username UK
  varchar email UK
  varchar name
  varchar phone
  varchar password
  enum role
  boolean active
 }
 books {
  int id PK
  varchar title
  varchar author
  varchar isbn UK
  varchar category
  varchar publisher
  int year
  text description
 }
 copies {
  int id PK
  int book_id FK
  varchar shelf
  enum status
 }
 loans {
  int id PK
  int user_id FK
  int copy_id FK
  date borrowed
  date due
  date returned
  decimal fine
  decimal daily_rate
 }
 reservations {
  int id PK
  int user_id FK
  int book_id FK
  int copy_id FK
  enum status
 }
 notifications {
  int id PK
  int user_id FK
  varchar message
 }
 settings {
  int id PK
  int max_books
  int loan_days
  decimal daily_rate
 }
```
`settings` bağımsız yapılandırma tablosudur. `reservations.copy_id` boş olabilir. Alan uzunlukları, enum değerleri ve varsayılanlar `database/schema.sql` içindedir.

## Class Diagram
```mermaid
classDiagram
 User <|-- Member
 User <|-- Staff
 CopyState <|-- Available
 CopyState <|-- Loaned
 CopyState <|-- Reserved
 CopyState <|-- Unavailable
 UserFactory ..> User : creates
 Main ..> UserFactory
 Main ..> LibraryDashboard
 Main ..> JdbcLibraryGateway
 LibraryDashboard --> LibraryGateway
 LibraryGateway <|.. JdbcLibraryGateway
 JdbcLibraryGateway ..> Main
 JdbcLibraryGateway ..> DB
 JdbcLibraryGateway ..> LoanFacade
 LoanFacade --> User
 LoanFacade ..> Main
 Main ..> CopyState
 Main --> Events
 Main ..> DB
 LoanFacade --> FineStrategy
 FineStrategy <|.. DailyFine
 Events --> Observer
 class User {
 <<abstract>>
 int id
 staff() boolean
 }
 class CopyState {
 <<abstract>>
 name() String
 lend() String
 giveBack() String
 reserve() String
 cancel() String
 }
 class LibraryGateway {
 <<interface>>
 lendBook(memberId, copyId)
 returnBook(loanId)
 approveReservation(reservationId, copyId)
 }
 class FineStrategy {
 <<interface>>
 calculate(days, rate)
 }
 class Observer {
 <<interface>>
 update(connection, userId, message)
 }
 class DB {
 +INSTANCE$
 -DB()
 open() Connection
 }
 class LoanFacade {
 lend(userId, copyId)
 back(loanId)
 }
```

## Sequence Diagram — Personelin ödünç verme işlemi
```mermaid
sequenceDiagram
 actor P as Personel
 participant UI as LibraryDashboard
 participant G as JdbcLibraryGateway
 participant F as LoanFacade
 participant M as Main.tx
 participant D as DB / MySQL
 participant S as CopyState
 participant E as Events / Observer
 P->>UI: Üye ve kopya seç
 UI->>G: lendBook(memberId, copyId)
 G->>G: requireStaff()
 G->>F: lend(memberId, copyId)
 F->>M: tx(work)
 M->>D: Bağlantı, transaction, settings kilidi
 M->>D: Üye, limit, gecikme ve rezervasyon kontrolü
 alt Kontroller başarılı
 M->>S: lend()
 S-->>M: LOANED
 M->>D: Kopya güncelle, ödünç ekle, rezervasyonu DONE yap
 M->>E: publish(connection, userId, message)
 E->>D: Bildirim ekle
 M->>D: Commit
 M-->>F: Başarılı
 F-->>G: Tamamlandı
 G-->>UI: Tamamlandı
 UI-->>P: Sonuç ve ekran yenileme
 else Transaction içinde hata
 M->>D: Rollback
 M-->>F: Exception
 F-->>G: Exception
 G-->>UI: Hata
 UI-->>P: Hata mesajı
 end
```
Yetki kontrolü transaction öncesinde başarısız olursa işlem başlamaz.
