# UML ve veritabanı diyagramları
## Use case (PlantUML)
```plantuml
@startuml
left to right direction
actor Üye as M
actor Personel as P
rectangle Sistem {
usecase "Giriş / profil" as A
usecase "Kitap ara" as B
usecase "Kendi ödünç ve rezervasyonları" as C
usecase "Rezervasyon oluştur / iptal" as D
usecase "Kitap ve kopya yönetimi" as E
usecase "Üye yönetimi" as F
usecase "Ödünç ver / iade al" as G
usecase "Rezervasyon ayır / iptal" as H
usecase "Ayarlar" as I
}
M -- A
M -- B
M -- C
M -- D
P -- A
P -- B
P -- E
P -- F
P -- G
P -- H
P -- I
@enduml
```
## Class diagram
```mermaid
classDiagram
User <|-- Member
User <|-- Staff
CopyState <|-- Available
CopyState <|-- Loaned
CopyState <|-- Reserved
CopyState <|-- Unavailable
UserFactory ..> User
LoanFacade --> User
LoanFacade ..> CopyState
LoanFacade --> FineStrategy
FineStrategy <|.. DailyFine
LoanFacade ..> Events
Events --> Observer
class User { 
<<abstract>>
int id
staff()
}
class CopyState {
<<abstract>>
lend()
giveBack()
reserve()
cancel()
}
```
## ER diagram (alanların tamamı schema.sql içinde)
```mermaid
erDiagram
users ||--o{ loans : borrows
books ||--o{ copies : contains
copies ||--o{ loans : records
users ||--o{ reservations : requests
books ||--o{ reservations : concerns
copies o|--o{ reservations : assigned
users ||--o{ notifications : receives
users { int id PK }
books { int id PK }
copies { int id PK
int book_id FK }
loans { int id PK
int user_id FK
int copy_id FK }
reservations { int id PK
int user_id FK
int book_id FK
int copy_id FK }
notifications { int id PK
int user_id FK }
settings { int id PK }
```
## Sequence diagram
```mermaid
sequenceDiagram
actor P as Personel
participant UI as Main
participant F as LoanFacade
participant D as DB
participant S as CopyState
participant E as Events
P->>UI: Üye ve kopya ID
UI->>F: lend
F->>D: Transaction ve uygunluk kontrolleri
F->>S: lend()
S-->>F: LOANED
F->>D: Kopya ve ödünç kaydı
F->>E: publish
E->>D: Bildirim ekle
F->>D: Commit
F-->>UI: Başarılı
```
